package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import net.minecraftforge.fml.loading.FMLPaths;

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

    /** File shared by all the installations of the game: it survives a reinstallation of the modpack. */
    public static Path home(String name) {
        return Path.of(System.getProperty("user.home"), "ZenkaiSMPUtilities", name);
    }

    /** Its copy in the folder of the game: a player who changes computer copies that one, and knows nothing of the other. */
    private static Path copy(String name) {
        return FMLPaths.CONFIGDIR.get().resolve("ZenkaiSMPUtilities").resolve(name);
    }

    /** What the player made, in both folders: before reading it, the one that is missing is made from the other. */
    public static Path both(String name) {
        Path home = home(name);
        twin(home, copy(name));
        return home;
    }

    static void twin(Path home, Path copy) {
        boolean first = Files.exists(home);
        if (first == Files.exists(copy)) return;
        Path from = first ? home : copy, to = first ? copy : home;
        try {
            Files.createDirectories(to.getParent());
            Files.copy(from, to);
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("No copy of {}", from, e);
        }
    }

    public static void writeBoth(String name, String text) {
        write(home(name), text);
        write(copy(name), text);
    }

    public static void appendBoth(String name, String text) {
        append(home(name), text);
        append(copy(name), text);
    }

    /**
     * What the file says, null when it is missing, empty or damaged. A damaged file is copied next to itself first: the next save would
     * overwrite something the player may still repair.
     */
    public static <T> T read(Path path, Function<String, T> parse) {
        try {
            return parse.apply(Files.readString(path, StandardCharsets.UTF_8));
        } catch (NoSuchFileException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", path, e);
        }
        try {
            Files.copy(path, path.resolveSibling(path.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("No copy of {}", path, e);
        }
        return null;
    }

    public static void append(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot save {}", path, e);
        }
    }

    public static void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot delete {}", path, e);
        }
    }

    /** Written through a temporary file: a power cut does not leave a half-written file. */
    public static boolean write(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot save {}", path, e);
            return false;
        }
    }
}
