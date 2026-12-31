package fr.zenkaismputilities;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.logging.log4j.LogManager;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Un lot de faces à écrire. Le fil du jeu réserve les places et copie les matrices ; un autre cœur fait le calcul, ou le
 * fil du jeu lui-même s'il en a besoin avant. L'ordre des faces ne change donc jamais. Tout, sauf run(), reste sur le fil du jeu.
 */
public final class CrowdWork implements Runnable {
    private static final int FULL = 384, OPEN = 0, FREE = 1, TAKEN = 2, DONE = 3, FAILED = 4;
    /** Un cœur reste au jeu et un autre au système ; au-delà de six, il n'y a plus rien à gagner. */
    private static final int HELPERS = Math.min(6, Runtime.getRuntime().availableProcessors() - 2);
    private static final LinkedBlockingQueue<Runnable> QUEUE = new LinkedBlockingQueue<>();
    private static final ExecutorService POOL = HELPERS < 1 ? null : new ThreadPoolExecutor(HELPERS, HELPERS, 0L, TimeUnit.MILLISECONDS, QUEUE, task -> {
        Thread thread = new Thread(task, "ZenkaiSMP Utilities (Unofficial) - foule");
        thread.setDaemon(true);
        // Calculs courts que le fil du jeu attend : sur un petit processeur, un autre programme les mettait en pause au milieu.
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
        /** Place du corps à agrandir, et ce qu'elle doit couvrir. */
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

    /** Le fil du jeu attend un calcul en cours : il en fait un autre de la file, au lieu de ne rien faire. Faux : rien à faire. */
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

    /** Après une erreur, plus rien n'est confié aux autres cœurs. */
    static void stop() {
        if (!broken) LogManager.getLogger("ZenkaiSMP Utilities (Unofficial)").warn("Rendu rapide : plusieurs coeurs desactives apres une erreur");
        broken = true;
    }

    /** Rendu du monde en cours : ailleurs, les faces sont écrites tout de suite. */
    public static void world(boolean on) {
        LateWork.flushAll();
        while (!LIVE.isEmpty()) LIVE.get(LIVE.size() - 1).finish();
        world = on;
    }

    /** À appeler avant de lire, déplacer ou vider un tampon. */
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
            // Même travail refait ici ; ensuite, plus rien n'est confié aux autres cœurs.
            stop();
            for (int i = 0; i < count; i++) jobs.get(i).write(MINE);
        }
        for (int i = 0; i < count; i++) jobs.get(i).written();
        for (List<CrowdWork> works : owners) works.remove(this);
        owners.clear();
        LIVE.remove(this);
        count = quads = 0;
        // Encore dans la file d'attente, peut-être : run() ne prend un lot que complet (FREE), jamais en cours de remplissage.
        SPARE.push(this);
    }

    private void work(CubeShape.Scratch s) {
        int end = FAILED;
        try {
            for (int i = 0; i < count; i++) jobs.get(i).write(s);
            end = DONE;
        } catch (Throwable ignored) {
            // Signalé par FAILED.
        } finally {
            state.set(end);
        }
    }

    @Override
    public void run() {
        if (state.compareAndSet(FREE, TAKEN)) work(THEIRS.get());
    }
}
