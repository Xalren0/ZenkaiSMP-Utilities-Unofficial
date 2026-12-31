package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Disk writes, done by another thread: on a small PC, a slow disk froze the frame. A single thread, in order, and the last request
 * replaces the pending one of the same name. Nothing is lost on closing.
 */
public final class Disk {
    private Disk() {}

    private static final Map<String, Runnable> WAITING = new LinkedHashMap<>();
    /** Held during a write: flush() therefore waits for the one in progress. */
    private static final Object WRITING = new Object();
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ZenkaiSMP Utilities (Unofficial) - disk");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(Disk::flush, "ZenkaiSMP Utilities (Unofficial) - exit"));
    }

    public static void later(String name, Runnable write) {
        synchronized (WAITING) {
            // Put back at the end: it goes after what was requested before it.
            WAITING.remove(name);
            WAITING.put(name, write);
        }
        POOL.execute(Disk::flush);
    }

    /** Everything pending is written on return. */
    public static void flush() {
        synchronized (WRITING) {
            while (true) {
                Runnable next;
                synchronized (WAITING) {
                    if (WAITING.isEmpty()) return;
                    String first = WAITING.keySet().iterator().next();
                    next = WAITING.remove(first);
                }
                try {
                    next.run();
                } catch (RuntimeException e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Not saved", e);
                }
            }
        }
    }
}
