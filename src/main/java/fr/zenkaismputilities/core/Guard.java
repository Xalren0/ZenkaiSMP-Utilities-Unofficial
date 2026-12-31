package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A function of the mod called in a loop. Its error goes to latest.log instead of closing the game, sometimes in the middle of a fight;
 * if it comes back, that function alone stops until the next launch.
 */
public final class Guard {
    static final int MOST = 3;

    /** For "Report a bug": features stopped since the launch, and the last error. */
    private static final List<String> STOPPED = new CopyOnWriteArrayList<>();
    private static volatile String lastName;
    private static volatile Throwable lastError;

    public final String name;
    private final Runnable work, halt;
    private int failures;

    public Guard(String name, Runnable work) {
        this(name, work, null);
    }

    /**
     * halt: clean stop of what is in progress (sale, smelting...). The function then stays usable, and does nothing until it is started
     * again.
     */
    public Guard(String name, Runnable work, Runnable halt) {
        this.name = name;
        this.work = work;
        this.halt = halt;
    }

    static List<String> stopped() {
        return STOPPED;
    }

    static String lastName() {
        return lastName;
    }

    static Throwable lastError() {
        return lastError;
    }

    /** True only once: the function has just been stopped for good. */
    public boolean run() {
        if (failures >= MOST && halt == null) return false;
        try {
            work.run();
            return false;
        } catch (RuntimeException | LinkageError e) {
            lastName = name;
            lastError = e;
            if (++failures <= MOST) ZenkaiSMPUtilities.LOGGER.error("Error in {}", name, e);
            if (halt == null) {
                if (failures == MOST) STOPPED.add(name);
                return failures == MOST;
            }
        }
        try {
            halt.run();
        } catch (RuntimeException | LinkageError e) {
            if (failures <= MOST) ZenkaiSMPUtilities.LOGGER.error("{} did not stop cleanly", name, e);
        }
        return false;
    }
}
