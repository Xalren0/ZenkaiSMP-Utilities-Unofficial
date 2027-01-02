package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.zenkaismputilities.render.ShaderView;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/**
 * Transparent faces of a finished buffer, put from the farthest to the closest by another core. The game thread has already reserved the
 * room for their order, and only waits when it is about to draw them. Same order as Embeddium, ties included.
 */
public final class QuadSort implements Runnable {
    /** In place of the centres of the faces, which are read straight from the buffer. */
    public static final Vector3f[] LATER = new Vector3f[0];
    /** Below this, sorting right away costs less. */
    private static final int WORTH = 256;
    /** Sorted by the original code, to compare the pictures. */
    private static boolean off;
    private static final int FREE = 1, TAKEN = 2, DONE = 3, FAILED = 4;
    private static final Class<?> BY_DISTANCE;
    private static final MethodHandle KEY;

    private final AtomicInteger state = new AtomicInteger(FREE);
    private final VertexSorting sorting;
    private final long from, to;
    private final int quads, size;
    private final boolean small;

    private QuadSort(VertexSorting sorting, long from, int quads, int size, long to, boolean small) {
        this.sorting = sorting;
        this.from = from;
        this.quads = quads;
        this.size = size;
        this.to = to;
        this.small = small;
    }

    /** True when this sort can be done by another core. */
    public static boolean takes(VertexSorting sorting, int quads) {
        return !off && quads >= WORTH && CrowdWork.shares() && RenderSystem.isOnRenderThread()
                && (sorting instanceof DepthSort.Flat || BY_DISTANCE != null && BY_DISTANCE.isInstance(sorting));
    }

    /** Hands over a sort: vertices to read, then where to write their order. */
    public static void start(List<QuadSort> pending, VertexSorting sorting, long from, int quads, int size, long to, boolean small) {
        QuadSort sort = new QuadSort(sorting, from, quads, size, to, small);
        pending.add(sort);
        // Without a shader, the game draws each buffer as soon as it is finished: handing it over would only make it wait.
        if (ShaderView.pack()) CrowdWork.share(sort);
        else sort.run();
    }

    @Override
    public void run() {
        if (!state.compareAndSet(FREE, TAKEN)) return;
        int end = FAILED;
        try {
            int[] order = order();
            if (order != null) {
                write(order);
                end = DONE;
            }
        } catch (Throwable ignored) {
            // Signalled by FAILED: the original sort takes over.
        } finally {
            state.set(end);
        }
    }

    /** On the game thread: every order is written on return. */
    public static void await(List<QuadSort> pending) {
        for (QuadSort sort : pending) {
            sort.run();
            for (int i = 0; sort.state.get() == TAKEN; i++) {
                if (CrowdWork.lend()) continue;
                if (i < 2000) Thread.onSpinWait();
                else Thread.yield();
            }
            if (sort.state.get() == FAILED) sort.write(sort.sorting.sort(sort.centres()));
        }
        pending.clear();
    }

    private int[] order() throws Throwable {
        Vector3f centre = new Vector3f();
        float[] keys = new float[quads];
        if (sorting instanceof DepthSort.Flat flat) {
            for (int i = 0; i < quads; i++) keys[i] = known(flat.distance().apply(centre(i, centre)));
            return DepthSort.any(keys);
        }
        for (int i = 0; i < quads; i++) keys[i] = known((float) KEY.invokeExact((Object) sorting, centre(i, centre)));
        return DepthSort.far(keys);
    }

    /** A face without a valid place is never drawn: it must not spoil the order of all the others. */
    private static float known(float key) {
        return key == key ? key : 0;
    }

    /** Same computation as Embeddium: the middle of two opposite corners. */
    private Vector3f centre(int quad, Vector3f into) {
        long a = from + (long) quad * 4 * size, b = a + 2L * size;
        return into.set((MemoryUtil.memGetFloat(a) + MemoryUtil.memGetFloat(b)) * 0.5F,
                (MemoryUtil.memGetFloat(a + 4) + MemoryUtil.memGetFloat(b + 4)) * 0.5F,
                (MemoryUtil.memGetFloat(a + 8) + MemoryUtil.memGetFloat(b + 8)) * 0.5F);
    }

    private Vector3f[] centres() {
        Vector3f[] centres = new Vector3f[quads];
        for (int i = 0; i < quads; i++) centres[i] = centre(i, new Vector3f());
        return centres;
    }

    private void write(int[] order) {
        long p = to;
        for (int quad : order) {
            int v = quad * 4;
            if (small) {
                MemoryUtil.memPutShort(p, (short) v);
                MemoryUtil.memPutShort(p + 2, (short) (v + 1));
                MemoryUtil.memPutShort(p + 4, (short) (v + 2));
                MemoryUtil.memPutShort(p + 6, (short) (v + 2));
                MemoryUtil.memPutShort(p + 8, (short) (v + 3));
                MemoryUtil.memPutShort(p + 10, (short) v);
                p += 12;
            } else {
                MemoryUtil.memPutInt(p, v);
                MemoryUtil.memPutInt(p + 4, v + 1);
                MemoryUtil.memPutInt(p + 8, v + 2);
                MemoryUtil.memPutInt(p + 12, v + 2);
                MemoryUtil.memPutInt(p + 16, v + 3);
                MemoryUtil.memPutInt(p + 20, v);
                p += 24;
            }
        }
    }

    static {
        Class<?> type = null;
        MethodHandle key = null;
        try {
            type = Class.forName("me.jellysquid.mods.sodium.client.util.sorting.VertexSorters$SortByDistance");
            Method method = type.getDeclaredMethod("getKey", Vector3f.class);
            method.setAccessible(true);
            key = MethodHandles.lookup().unreflect(method).asType(MethodType.methodType(float.class, Object.class, Vector3f.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            type = null;
        }
        BY_DISTANCE = type;
        KEY = key;
    }

    /** Only for the comparison of the pictures with and without it. */
    static void off(boolean value) {
        off = value;
    }
}
