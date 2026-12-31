package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.apache.logging.log4j.LogManager;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Faces dont le nombre n'est connu qu'après le calcul. Un autre cœur les écrit à part ; le fil du jeu les recopie dans le
 * tampon avant toute autre écriture et avant sa lecture, donc toujours à leur place.
 */
public abstract class LateWork implements Runnable {
    private static final int FREE = 1, TAKEN = 2, DONE = 3, FAILED = 4;
    /** Normale imposée par le masque de DragonMineZ : (0, 1, 0). */
    private static final int UP = 127 << 8;
    private static final List<LateWork> LIVE = new ArrayList<>();
    private static int found;
    private static boolean copying;

    protected final Sink sink = new Sink();
    private final AtomicInteger state = new AtomicInteger();
    private final CrowdBuffer[] buffers = new CrowdBuffer[CrowdTargets.MAX];
    private int left;
    /** Sur le fil du jeu : résultat déjà pris en compte, et calcul en train de se faire ici. */
    private boolean settled, here;

    /** Le calcul, sur n'importe quel fil. S'il échoue, il est refait une fois sur le fil du jeu. */
    protected abstract void compute() throws Throwable;

    /** Juste après le calcul, sur le fil du jeu. */
    protected abstract void computed();

    /** Tout est recopié : l'objet peut resservir. */
    protected abstract void done();

    static boolean on() {
        return CrowdWork.shares();
    }

    /** Vrai si tous les tampons derrière ce VertexConsumer sont connus et prêts. À suivre de submit(). */
    static boolean targets(VertexConsumer consumer) {
        found = CrowdTargets.find(consumer);
        for (int i = 0; i < found; i++) if (!CrowdTargets.BUFFERS[i].zenkaismp$ready()) return false;
        return found > 0;
    }

    /** À suivre de targets() : vrai si aucun n'est un masque et si leur format est celui attendu. */
    static boolean plain(boolean wide) {
        for (int i = 0; i < found; i++) if (CrowdTargets.MASKED[i] || CrowdTargets.BUFFERS[i].zenkaismp$extended() != wide) return false;
        return true;
    }

    /** À suivre de targets() : vrai si quelque chose attend déjà dans l'un d'eux. */
    static boolean waiting() {
        for (int i = 0; i < found; i++) if (!CrowdTargets.BUFFERS[i].zenkaismp$late().isEmpty()) return true;
        return false;
    }

    /** Recopie d'abord ce qui attend dans ces tampons : une écriture directe va suivre. */
    static void settle(VertexConsumer consumer) {
        int n = CrowdTargets.find(consumer);
        for (int i = 0; i < n; i++) flush(CrowdTargets.BUFFERS[i].zenkaismp$late());
    }

    final void submit() throws Throwable {
        sink.count = found;
        sink.vertices = 0;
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
            // Signalé par FAILED.
        } finally {
            state.set(end);
        }
    }

    /** Depuis un calcul qui dépend de celui-ci : il est fini au retour. */
    final void help() {
        if (RenderSystem.isOnRenderThread()) {
            await();
            return;
        }
        if (state.compareAndSet(FREE, TAKEN)) work();
        while (state.get() == TAKEN) Thread.onSpinWait();
        if (state.get() == FAILED) throw new IllegalStateException("calcul precedent impossible");
    }

    /** Fil du jeu : le calcul est fini au retour. */
    final void await() {
        if (settled || here) return;
        if (state.compareAndSet(FREE, TAKEN)) workHere();
        for (int i = 0; state.get() == TAKEN; i++) {
            if (CrowdWork.lend()) continue;
            if (i < 2000) Thread.onSpinWait();
            else Thread.yield();
        }
        // Un calcul fait pendant l'attente a pu avoir besoin de celui-ci.
        if (settled) return;
        settled = true;
        if (state.get() == FAILED) {
            CrowdWork.stop();
            sink.vertices = 0;
            sink.top = Float.NEGATIVE_INFINITY;
            try {
                compute();
                sink.measure();
            } catch (Throwable e) {
                sink.vertices = 0;
                LogManager.getLogger("ZenkaiSMP Utilities (Unofficial)").warn("Rendu rapide : calcul impossible", e);
            }
        }
        sink.widen();
        computed();
    }

    /** Recopie, dans l'ordre, tout ce qui attend dans ce tampon. */
    public static void flush(List<LateWork> works) {
        // La recopie agrandit le tampon, qui rappelle flush() : le reste attend son tour.
        if (copying) return;
        while (!works.isEmpty()) {
            LateWork work = works.remove(0);
            work.await();
            for (int i = 0; i < work.sink.count; i++) {
                CrowdBuffer buffer = work.buffers[i];
                if (buffer == null || buffer.zenkaismp$late() != works) continue;
                work.buffers[i] = null;
                if (work.sink.vertices > 0) {
                    int size = work.sink.extended[i] ? FastVertex.SIZE : 36;
                    copying = true;
                    long to = buffer.zenkaismp$append(work.sink.vertices / 4);
                    copying = false;
                    MemoryUtil.memCopy(work.sink.at[i], to, (long) work.sink.vertices * size);
                }
                work.left--;
            }
            if (work.left == 0) {
                LIVE.remove(work);
                work.done();
            }
        }
    }

    /** Fin du rendu du monde. */
    static void flushAll() {
        while (!LIVE.isEmpty()) {
            LateWork work = LIVE.get(LIVE.size() - 1);
            for (int i = 0; i < work.sink.count; i++) if (work.buffers[i] != null) flush(work.buffers[i].zenkaismp$late());
        }
    }

    /** Reçoit les sommets et les écrit au format de chaque tampon. */
    public static class Sink implements VertexConsumer {
        private final long[] at = new long[CrowdTargets.MAX];
        private final int[] room = new int[CrowdTargets.MAX], colors = new int[CrowdTargets.MAX], overlays = new int[CrowdTargets.MAX], lights = new int[CrowdTargets.MAX];
        private final boolean[] extended = new boolean[CrowdTargets.MAX], masked = new boolean[CrowdTargets.MAX], up = new boolean[CrowdTargets.MAX];
        /** Place du corps à agrandir (AngelMask), et ce qu'elle doit couvrir : les places sont les mêmes dans chaque tampon. */
        private final float[][] places = new float[CrowdTargets.MAX][];
        private final float[] seen = new float[6];
        private final Vector4f place = new Vector4f();
        private final Vector3f turned = new Vector3f();
        private int count, vertices, ids;
        private short item;
        float top;

        private void measure() {
            for (int i = 0; i < count; i++) if (places[i] != null) AngelMask.measure(seen, at[i], vertices, extended[i] ? FastVertex.SIZE : 36);
        }

        private void widen() {
            for (int i = 0; i < count; i++) {
                if (places[i] != null && vertices > 0) AngelMask.widen(places[i], seen);
                places[i] = null;
            }
        }

        /** Un sommet entier, avec les mêmes calculs que les sept appels du jeu. */
        public void put(Matrix4f pose, Matrix3f normal, Vector3f position, float u, float v, float[] rgb, float alpha, int overlay, int light, Vector3f facing) {
            if (position.y > top) top = position.y;
            pose.transform(place.set(position.x, position.y, position.z, 1f));
            int color = (int) (rgb[0] * 255) & 255 | ((int) (rgb[1] * 255) & 255) << 8 | ((int) (rgb[2] * 255) & 255) << 16 | (int) (alpha * 255) << 24;
            write(place.x, place.y, place.z, color, u, v, overlay, light, normal, facing.x, facing.y, facing.z);
        }

        void write(float x, float y, float z, int color, float u, float v, int overlay, int light, Matrix3f normal, float nx, float ny, float nz) {
            for (int i = 0; i < count; i++) {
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
            vertices++;
        }

        /** Une face d'objet. */
        final void quad(Matrix4f pose, Matrix3f normal, BakedQuad quad, int tint, int light, int overlay) throws Throwable {
            for (int i = 0; i < count; i++) {
                int size = extended[i] ? FastVertex.SIZE : 36;
                room(i, (vertices + 4) * size);
                ItemWork.write(at[i] + (long) vertices * size, extended[i], pose, normal, quad, tint, light, overlay, ids, item);
            }
            vertices += 4;
        }

        private void room(int i, int size) {
            if (room[i] >= size) return;
            room[i] = Math.max(Math.max(65536, size), room[i] * 2);
            at[i] = MemoryUtil.nmemReallocChecked(at[i], room[i]);
        }

        /** Appelé par putBulkData, le code du jeu pour les faces d'objets. */
        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            int color = (int) (r * 255F) & 255 | ((int) (g * 255F) & 255) << 8 | ((int) (b * 255F) & 255) << 16 | (int) (a * 255F) << 24;
            write(x, y, z, color, u, v, overlay, light, null, nx, ny, nz);
        }

        private static IllegalStateException never() {
            return new IllegalStateException("appel inattendu");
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
