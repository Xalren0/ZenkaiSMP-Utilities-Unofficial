package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Faces whose number is only known after the computation. Another core writes them apart; the game thread copies them into the buffer
 * before any other write and before it is read, therefore always in their place.
 */
public abstract class LateWork implements Runnable {
    private static final int FREE = 1, TAKEN = 2, DONE = 3, FAILED = 4;
    /** Normal imposed by the DragonMineZ mask: (0, 1, 0). */
    private static final int UP = 127 << 8;
    private static final List<LateWork> LIVE = new ArrayList<>();
    private static int found;
    private static boolean copying;

    protected final Sink sink = new Sink();
    private final AtomicInteger state = new AtomicInteger();
    private final CrowdBuffer[] buffers = new CrowdBuffer[CrowdTargets.MAX];
    private int left;
    /** On the game thread: result already taken into account, and computation being done here. */
    private boolean settled, here;

    /** The computation, on any thread. When it fails, it is done once more on the game thread. */
    protected abstract void compute() throws Throwable;

    /** Right after the computation, on the game thread. */
    protected abstract void computed();

    /** Everything is copied: the object can be reused. */
    protected abstract void done();

    static boolean on() {
        return CrowdWork.shares();
    }

    /** True when all the buffers behind this VertexConsumer are known and ready. To be followed by submit(). */
    static boolean targets(VertexConsumer consumer) {
        found = CrowdTargets.find(consumer);
        for (int i = 0; i < found; i++) if (!CrowdTargets.BUFFERS[i].zenkaismp$ready()) return false;
        return found > 0;
    }

    /** To follow targets(): true when none is a mask and when their format is the expected one. */
    static boolean plain(boolean wide) {
        for (int i = 0; i < found; i++) if (CrowdTargets.MASKED[i] || CrowdTargets.BUFFERS[i].zenkaismp$extended() != wide) return false;
        return true;
    }

    /** To follow targets(): true when something is already pending in one of them. */
    static boolean waiting() {
        for (int i = 0; i < found; i++) if (!CrowdTargets.BUFFERS[i].zenkaismp$late().isEmpty()) return true;
        return false;
    }

    /** First copies what is pending into these buffers: a direct write will follow. */
    static void settle(VertexConsumer consumer) {
        int n = CrowdTargets.find(consumer);
        for (int i = 0; i < n; i++) flush(CrowdTargets.BUFFERS[i].zenkaismp$late());
    }

    /** Same as submit(), without the faces that the card would throw away (HiddenFaces). */
    final void submit(VertexConsumer writer) throws Throwable {
        sink.hidden.prepare(writer);
        start();
    }

    final void submit() throws Throwable {
        sink.hidden.side = 0;
        start();
    }

    private void start() throws Throwable {
        sink.count = found;
        sink.restart();
        sink.thinned = -1;
        // The last one is the item itself, after its enchantment glint; a mask keeps everything.
        if (sink.hidden.side != 0) for (int i = 0; i < found; i++) if (!CrowdTargets.MASKED[i]) sink.thinned = i;
        sink.top = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < found; i++) {
            CrowdBuffer buffer = buffers[i] = CrowdTargets.BUFFERS[i];
            sink.extended[i] = buffer.zenkaismp$extended();
            sink.masked[i] = CrowdTargets.MASKED[i];
            sink.colors[i] = CrowdTargets.COLORS[i];
            sink.overlays[i] = CrowdTargets.OVERLAYS[i];
            sink.lights[i] = CrowdTargets.LIGHTS[i];
            sink.up[i] = CrowdTargets.UP[i];
            sink.places[i] = CrowdTargets.PLACES[i];
            buffer.zenkaismp$late().add(this);
        }
        sink.ids = sink.extended[found - 1] || sink.extended[0] ? FastVertex.ids() : 0;
        sink.item = sink.extended[found - 1] || sink.extended[0] ? FastVertex.item() : 0;
        left = found;
        settled = false;
        LIVE.add(this);
        state.set(FREE);
        CrowdWork.share(this);
    }

    @Override
    public final void run() {
        if (!state.compareAndSet(FREE, TAKEN)) return;
        if (RenderSystem.isOnRenderThread()) workHere();
        else work();
    }

    private void workHere() {
        here = true;
        work();
        here = false;
    }

    private void work() {
        int end = FAILED;
        try {
            compute();
            sink.measure();
            end = DONE;
        } catch (Throwable ignored) {
            // Signalled by FAILED.
        } finally {
            state.set(end);
        }
    }

    /** From a computation that depends on this one: it is finished on return. */
    final void help() {
        if (RenderSystem.isOnRenderThread()) {
            await();
            return;
        }
        if (state.compareAndSet(FREE, TAKEN)) work();
        while (state.get() == TAKEN) Thread.onSpinWait();
        if (state.get() == FAILED) throw new IllegalStateException("previous computation failed");
    }

    /** Game thread: the computation is finished on return. */
    final void await() {
        if (settled || here) return;
        if (state.compareAndSet(FREE, TAKEN)) workHere();
        for (int i = 0; state.get() == TAKEN; i++) {
            if (CrowdWork.lend()) continue;
            if (i < 2000) Thread.onSpinWait();
            else Thread.yield();
        }
        // A computation done while waiting may have needed this one.
        if (settled) return;
        settled = true;
        if (state.get() == FAILED) {
            CrowdWork.stop();
            sink.restart();
            sink.top = Float.NEGATIVE_INFINITY;
            try {
                compute();
                sink.measure();
            } catch (Throwable e) {
                sink.restart();
                FastLog.LOG.warn("Fast rendering: computation failed", e);
            }
        }
        sink.widen();
        computed();
    }

    /** Copies, in order, everything pending into this buffer. */
    public static void flush(List<LateWork> works) {
        // The copy grows the buffer, which calls flush() again: the rest waits for its turn.
        if (copying) return;
        while (!works.isEmpty()) {
            LateWork work = works.remove(0);
            work.await();
            for (int i = 0; i < work.sink.count; i++) {
                CrowdBuffer buffer = work.buffers[i];
                if (buffer == null || buffer.zenkaismp$late() != works) continue;
                work.buffers[i] = null;
                if (work.sink.written[i] > 0) {
                    int size = work.sink.extended[i] ? FastVertex.SIZE : 36;
                    copying = true;
                    long to = buffer.zenkaismp$append(work.sink.written[i] / 4);
                    copying = false;
                    MemoryUtil.memCopy(work.sink.at[i], to, (long) work.sink.written[i] * size);
                }
                work.left--;
            }
            if (work.left == 0) {
                LIVE.remove(work);
                work.done();
            }
        }
    }

    /** End of the world rendering. */
    static void flushAll() {
        while (!LIVE.isEmpty()) {
            LateWork work = LIVE.get(LIVE.size() - 1);
            for (int i = 0; i < work.sink.count; i++) if (work.buffers[i] != null) flush(work.buffers[i].zenkaismp$late());
        }
    }

    /** Receives the vertices and writes them in the format of each buffer. */
    public static class Sink implements VertexConsumer {
        private final long[] at = new long[CrowdTargets.MAX];
        private final int[] room = new int[CrowdTargets.MAX], colors = new int[CrowdTargets.MAX], overlays = new int[CrowdTargets.MAX],
                lights = new int[CrowdTargets.MAX];
        private final boolean[] extended = new boolean[CrowdTargets.MAX], masked = new boolean[CrowdTargets.MAX],
                up = new boolean[CrowdTargets.MAX];
        /** Place of the body to grow (AngelMask), and what it must cover: the places are the same in each buffer. */
        private final float[][] places = new float[CrowdTargets.MAX][];
        private final float[] seen = new float[6], corners = new float[12];
        private final Vector4f place = new Vector4f();
        private final Vector3f turned = new Vector3f();
        /** Vertices of each buffer: the one that is thinned has fewer. */
        private final int[] written = new int[CrowdTargets.MAX];
        final HiddenFaces hidden = new HiddenFaces();
        private int count, ids, thinned;
        /** The current face is not written in the thinned buffer. */
        private boolean back;
        private short item;
        float top;

        private void restart() {
            Arrays.fill(written, 0);
            back = false;
        }

        private void measure() {
            for (int i = 0; i < count; i++) if (places[i] != null)
                AngelMask.measure(seen, at[i], written[i], extended[i] ? FastVertex.SIZE : 36);
        }

        private void widen() {
            for (int i = 0; i < count; i++) {
                if (places[i] != null && written[i] > 0) AngelMask.widen(places[i], seen);
                places[i] = null;
            }
        }

        /** A whole vertex, with the same computations as the seven calls of the game. */
        public void put(Matrix4f pose, Matrix3f normal, Vector3f position, float u, float v, float[] rgb, float alpha, int overlay,
                int light, Vector3f facing) {
            if (position.y > top) top = position.y;
            pose.transform(place.set(position.x, position.y, position.z, 1f));
            int color = (int) (rgb[0] * 255) & 255 | ((int) (rgb[1] * 255) & 255) << 8 | ((int) (rgb[2] * 255) & 255) << 16 | (int) (alpha * 255) << 24;
            write(place.x, place.y, place.z, color, u, v, overlay, light, normal, facing.x, facing.y, facing.z);
        }

        void write(float x, float y, float z, int color, float u, float v, int overlay, int light, Matrix3f normal, float nx, float ny,
                float nz) {
            for (int i = 0; i < count; i++) {
                if (back && i == thinned) continue;
                int vertices = written[i]++;
                boolean wide = extended[i], mask = masked[i];
                int size = wide ? FastVertex.SIZE : 36;
                room(i, (vertices + 1) * size);
                long p = at[i] + (long) vertices * size;
                MemoryUtil.memPutFloat(p, x);
                MemoryUtil.memPutFloat(p + 4, y);
                MemoryUtil.memPutFloat(p + 8, z);
                MemoryUtil.memPutInt(p + 12, mask ? colors[i] : color);
                MemoryUtil.memPutFloat(p + 16, u);
                MemoryUtil.memPutFloat(p + 20, v);
                MemoryUtil.memPutInt(p + 24, mask ? overlays[i] : overlay);
                MemoryUtil.memPutInt(p + 28, mask ? lights[i] : light);
                if (wide) {
                    MemoryUtil.memPutInt(p + 36, ids);
                    MemoryUtil.memPutShort(p + 40, item);
                    if ((vertices & 3) == 3) FastVertex.finish(p - 3L * size);
                } else if (up[i]) {
                    MemoryUtil.memPutInt(p + 32, UP);
                } else {
                    Vector3f n = normal == null ? turned.set(nx, ny, nz) : normal.transform(turned.set(nx, ny, nz));
                    MemoryUtil.memPutInt(p + 32, BufferVertexConsumer.normalIntValue(n.x) & 255 | (BufferVertexConsumer.normalIntValue(n.y) & 255) << 8
                            | (BufferVertexConsumer.normalIntValue(n.z) & 255) << 16);
                }
            }
        }

        /** An item face. */
        final void quad(Matrix4f pose, Matrix3f normal, BakedQuad quad, int tint, int light, int overlay) throws Throwable {
            face(pose, quad);
            for (int i = 0; i < count; i++) {
                if (back && i == thinned) continue;
                int size = extended[i] ? FastVertex.SIZE : 36, vertices = written[i];
                room(i, (vertices + 4) * size);
                written[i] += 4;
                ItemWork.write(at[i] + (long) vertices * size, extended[i], pose, normal, quad, tint, light, overlay, ids, item);
            }
        }

        /** Looks at the side of this face before it is written. */
        final void face(Matrix4f pose, BakedQuad quad) {
            if (thinned < 0) return;
            int[] v = quad.getVertices();
            for (int i = 0; i < 4; i++) {
                float x = Float.intBitsToFloat(v[i * 8]), y = Float.intBitsToFloat(v[i * 8 + 1]), z = Float.intBitsToFloat(v[i * 8 + 2]);
                corners[i * 3] = pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30();
                corners[i * 3 + 1] = pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31();
                corners[i * 3 + 2] = pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32();
            }
            float[] c = corners;
            back = hidden.back(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], c[9], c[10], c[11]);
        }

        private void room(int i, int size) {
            if (room[i] >= size) return;
            room[i] = Math.max(Math.max(65536, size), room[i] * 2);
            at[i] = MemoryUtil.nmemReallocChecked(at[i], room[i]);
        }

        /** Called by putBulkData, the game code for item faces. */
        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light,
                float nx, float ny, float nz) {
            int color = (int) (r * 255F) & 255 | ((int) (g * 255F) & 255) << 8 | ((int) (b * 255F) & 255) << 16 | (int) (a * 255F) << 24;
            write(x, y, z, color, u, v, overlay, light, null, nx, ny, nz);
        }

        private static IllegalStateException never() {
            return new IllegalStateException("unexpected call");
        }

        @Override public VertexConsumer vertex(double x, double y, double z) { throw never(); }
        @Override public VertexConsumer color(int r, int g, int b, int a) { throw never(); }
        @Override public VertexConsumer uv(float u, float v) { throw never(); }
        @Override public VertexConsumer overlayCoords(int u, int v) { throw never(); }
        @Override public VertexConsumer uv2(int u, int v) { throw never(); }
        @Override public VertexConsumer normal(float x, float y, float z) { throw never(); }
        @Override public void endVertex() { throw never(); }
        @Override public void defaultColor(int r, int g, int b, int a) { throw never(); }
        @Override public void unsetDefaultColor() { throw never(); }
    }
}
