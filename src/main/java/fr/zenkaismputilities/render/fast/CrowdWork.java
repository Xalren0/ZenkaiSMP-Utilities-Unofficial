package fr.zenkaismputilities.render.fast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A batch of faces to write. The game thread reserves the places and copies the matrices; another core does the computation, or the game
 * thread itself when it needs it sooner. The order of the faces therefore never changes. Everything, except run(), stays on the game
 * thread.
 */
public final class CrowdWork implements Runnable {
    private static final int FULL = 384, OPEN = 0, FREE = 1, TAKEN = 2, DONE = 3, FAILED = 4;
    /** One core stays with the game and another with the system; beyond six, there is nothing left to gain. */
    private static final int HELPERS = Math.min(6, Runtime.getRuntime().availableProcessors() - 2);
    private static final LinkedBlockingQueue<Runnable> QUEUE = new LinkedBlockingQueue<>();
    private static final ExecutorService POOL = HELPERS < 1 ? null
            : new ThreadPoolExecutor(HELPERS, HELPERS, 0L, TimeUnit.MILLISECONDS, QUEUE, task -> {
        Thread thread = new Thread(task, "ZenkaiSMP Utilities (Unofficial) - crowd");
        thread.setDaemon(true);
        // Short computations the game thread waits for: on a small processor, another program paused them halfway.
        thread.setPriority(8);
        return thread;
    });
    private static final ArrayDeque<CrowdWork> SPARE = new ArrayDeque<>();
    private static final List<CrowdWork> LIVE = new ArrayList<>();
    private static final CubeShape.Scratch MINE = new CubeShape.Scratch();
    private static final float[] SEEN = new float[6];
    private static final ThreadLocal<CubeShape.Scratch> THEIRS = ThreadLocal.withInitial(CubeShape.Scratch::new);
    private static CrowdWork open;
    private static boolean world, broken, lending;

    private static final class Job {
        final Matrix4f pose = new Matrix4f();
        final Matrix3f normal = new Matrix3f();
        CubeShape shape;
        long at;
        boolean extended, up;
        int color, overlay, light, ids;
        short item;
        /** Place of the body to grow, and what it must cover. */
        float[] place;
        final float[] seen = new float[6];

        void write(CubeShape.Scratch s) {
            shape.write(s, at, pose, normal, extended, up, color, overlay, light, ids, item);
            if (place != null) AngelMask.measure(seen, at, shape.quads * 4, extended ? FastVertex.SIZE : 36);
        }

        void written() {
            if (place != null) AngelMask.widen(place, seen);
            place = null;
        }
    }

    private final List<Job> jobs = new ArrayList<>();
    private final List<List<CrowdWork>> owners = new ArrayList<>();
    private final AtomicInteger state = new AtomicInteger();
    private int count, quads;

    private CrowdWork() {}

    static void add(CrowdBuffer buffer, CubeShape shape, long at, Matrix4f pose, Matrix3f normal, boolean extended, boolean up,
                    int color, int overlay, int light, int ids, short item, float[] place) {
        if (POOL == null || !world || broken) {
            shape.write(MINE, at, pose, normal, extended, up, color, overlay, light, ids, item);
            if (place != null) {
                AngelMask.measure(SEEN, at, shape.quads * 4, extended ? FastVertex.SIZE : 36);
                AngelMask.widen(place, SEEN);
            }
            return;
        }
        if (open == null) {
            open = SPARE.isEmpty() ? new CrowdWork() : SPARE.pop();
            open.state.set(OPEN);
            LIVE.add(open);
        }
        CrowdWork work = open;
        if (work.count == work.jobs.size()) work.jobs.add(new Job());
        Job job = work.jobs.get(work.count++);
        job.pose.set(pose);
        job.normal.set(normal);
        job.shape = shape;
        job.at = at;
        job.extended = extended;
        job.up = up;
        job.place = place;
        job.color = color;
        job.overlay = overlay;
        job.light = light;
        job.ids = ids;
        job.item = item;
        List<CrowdWork> works = buffer.zenkaismp$works();
        if (works.isEmpty() || works.get(works.size() - 1) != work) {
            works.add(work);
            work.owners.add(works);
        }
        work.quads += shape.quads;
        if (work.quads >= FULL) {
            open = null;
            work.state.set(FREE);
            POOL.execute(work);
        }
    }

    static boolean shares() {
        return POOL != null && world && !broken;
    }

    static void share(Runnable task) {
        POOL.execute(task);
    }

    /**
     * The game thread waits for a computation in progress: it does another one from the queue, instead of doing nothing. False: nothing
     * to do.
     */
    static boolean lend() {
        if (lending) return false;
        Runnable next = QUEUE.poll();
        if (next == null) return false;
        lending = true;
        try {
            next.run();
        } finally {
            lending = false;
        }
        return true;
    }

    /** After an error, nothing is handed to the other cores any more. */
    static void stop() {
        if (!broken) FastLog.LOG.warn("Fast rendering: several cores turned off after an error");
        broken = true;
    }

    /** World being rendered: elsewhere, faces are written right away. */
    public static void world(boolean on) {
        LateWork.flushAll();
        while (!LIVE.isEmpty()) LIVE.get(LIVE.size() - 1).finish();
        world = on;
    }

    /** To be called before reading, moving or emptying a buffer. */
    public static void await(List<CrowdWork> works) {
        while (!works.isEmpty()) works.get(works.size() - 1).finish();
    }

    private void finish() {
        if (open == this) open = null;
        if (state.compareAndSet(OPEN, TAKEN) || state.compareAndSet(FREE, TAKEN)) work(MINE);
        for (int i = 0; state.get() == TAKEN; i++) {
            if (lend()) continue;
            if (i < 2000) Thread.onSpinWait();
            else Thread.yield();
        }
        if (state.get() == FAILED) {
            // Same work done again here; afterwards, nothing is handed to the other cores any more.
            stop();
            for (int i = 0; i < count; i++) jobs.get(i).write(MINE);
        }
        for (int i = 0; i < count; i++) jobs.get(i).written();
        for (List<CrowdWork> works : owners) works.remove(this);
        owners.clear();
        LIVE.remove(this);
        count = quads = 0;
        // Perhaps still in the queue: run() only takes a complete batch (FREE), never one being filled.
        SPARE.push(this);
    }

    private void work(CubeShape.Scratch s) {
        int end = FAILED;
        try {
            for (int i = 0; i < count; i++) jobs.get(i).write(s);
            end = DONE;
        } catch (Throwable ignored) {
            // Signalled by FAILED.
        } finally {
            state.set(end);
        }
    }

    @Override
    public void run() {
        if (state.compareAndSet(FREE, TAKEN)) work(THEIRS.get());
    }
}
