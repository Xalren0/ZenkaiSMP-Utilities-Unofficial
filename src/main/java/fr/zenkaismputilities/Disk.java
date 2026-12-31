package fr.zenkaismputilities;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Écritures sur le disque, faites par un autre fil : sur un petit PC, un disque lent arrêtait l'image.
 * Un seul fil, dans l'ordre, et la dernière demande remplace celle du même nom qui attend encore. Rien n'est perdu à la fermeture.
 */
final class Disk {
    private Disk() {}

    private static final Map<String, Runnable> WAITING = new LinkedHashMap<>();
    /** Tenu pendant une écriture : flush() attend donc celle en cours. */
    private static final Object WRITING = new Object();
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ZenkaiSMP Utilities (Unofficial) - disque");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(Disk::flush, "ZenkaiSMP Utilities (Unofficial) - fin"));
    }

    static void later(String name, Runnable write) {
        synchronized (WAITING) {
            // Remis à la fin : il passe après ce qui a été demandé avant lui.
            WAITING.remove(name);
            WAITING.put(name, write);
        }
        POOL.execute(Disk::flush);
    }

    /** Tout ce qui attend est écrit au retour. */
    static void flush() {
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
