package fr.zenkaismputilities.travel;

import com.google.common.hash.Hashing;
import com.google.common.io.Files;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * Keeps the ZenkaiSMP resource pack loaded between two connections, and loads it with the game at launch. The game reloads everything on
 * each connection and disconnection; here, only when the hash of the pack changes.
 */
public final class ServerPack {
    private ServerPack() {}

    /** Added to DownloadedPackSource by our mixin. */
    public interface Holder {
        /** Sets the pack without reloading the resources. False when it is unreadable. */
        boolean zenkaismp$attach(File file);

        boolean zenkaismp$filled();
    }

    private static final String ID = "server", FOLDER = "server-resource-packs";
    /** Seconds in game without a pack request before concluding that the server no longer has one. */
    private static final int QUIET = 60;

    /** True only when the pack with this hash is really loaded. Also read by the network thread. */
    private static volatile boolean loaded;
    private static volatile String hash = "";
    /** Changes with each new pack: a former download that ends late is ignored. */
    private static volatile int turn;
    /** The server has mentioned its pack since the connection. */
    private static volatile boolean asked;
    private static boolean started, starting;
    private static int ticks, quiet;
    /** Connection or single player world waiting for the pack to be removed. */
    private static Runnable later;

    static boolean zenkai(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("zenkaismp.net") || h.endsWith(".zenkaismp.net");
    }

    public static boolean zenkai(ServerData server) {
        return server != null && zenkai(ServerAddress.parseString(server.ip).getHost());
    }

    private static Holder holder() {
        return (Holder) Minecraft.getInstance().getDownloadedPackSource();
    }

    private static boolean present() {
        return holder().zenkaismp$filled() && Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(ID);
    }

    /** Right before the first resource load: the pack already downloaded is part of it. */
    public static void start(PackRepository repository) {
        if (started) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || repository != mc.getResourcePackRepository()) return;
        started = true;
        try {
            Settings s = Settings.get();
            if (!s.general.keepPack || s.general.packHash.isEmpty()) return;
            if (s.general.packLoading) {
                // The previous launch did not get to the end: as a precaution, normal loading this time.
                ZenkaiSMPUtilities.LOGGER.info("Last launch did not finish, server pack not preloaded");
                forget();
                s.save();
                return;
            }
            File file = new File(new File(mc.gameDirectory, FOLDER), s.general.packFile);
            if (!file.isFile() || !Files.asByteSource(file).hash(Hashing.sha1()).toString().equals(s.general.packHash)) return;
            if (!holder().zenkaismp$attach(file)) return;
            s.general.packLoading = true;
            s.save();
            hash = s.general.packHash;
            starting = true;
            // Same call as the game on connection: the order of the packs is the same.
            repository.reload();
            ZenkaiSMPUtilities.LOGGER.info("Server pack {} loaded with the game", hash);
        } catch (IOException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Server pack not preloaded", e);
        }
    }

    /** The server requests the pack already loaded: nothing to redo. */
    public static boolean same(String wanted) {
        return Settings.get().general.keepPack && loaded && !hash.isEmpty() && hash.equalsIgnoreCase(wanted) && present();
    }

    /** The game wants to remove the pack. True: we keep it. */
    public static boolean keep() {
        if (Settings.get().general.keepPack && loaded) return true;
        changing();
        return false;
    }

    public static void changing() {
        turn++;
        loaded = false;
    }

    /** Follows a normal load, to remember the pack once it is really in place. */
    public static void follow(URL url, String wanted, CompletableFuture<?> done) {
        // Without a valid hash, impossible to know whether it has changed: the game handles it alone.
        if (loaded || !wanted.matches("[a-fA-F0-9]{40}")) return;
        int mine = turn;
        // The name the game gives to the file.
        String file = Hashing.sha1().hashString(url.toString(), StandardCharsets.UTF_8).toString();
        done.thenRun(() -> Minecraft.getInstance().execute(() -> {
            if (mine != turn || !present() || !zenkai(Minecraft.getInstance().getCurrentServer())) return;
            hash = wanted.toLowerCase(Locale.ROOT);
            loaded = true;
            Settings s = Settings.get();
            s.general.packHash = hash;
            s.general.packFile = file;
        }));
    }

    public static void onRequest() {
        asked = true;
    }

    /** Refused by the player: it must not stay applied. */
    public static void onDecline() {
        forget();
        release();
    }

    /** Before any connection: the pack does not follow the player to another server. True: the connection will resume after its removal. */
    public static boolean onConnect(ServerAddress address, ServerData server, Runnable again) {
        asked = false;
        quiet = 0;
        boolean refused = server != null && server.getResourcePackStatus() == ServerData.ServerPackStatus.DISABLED;
        if (zenkai(address.getHost()) && !refused) return false;
        if (refused) forget();
        return leave(again);
    }

    /**
     * Removes the pack before going elsewhere. Connecting during this reload can crash the game: the server changes the block list while
     * the game is reading it. The action therefore waits for the end.
     */
    public static boolean leave(Runnable again) {
        if (!loaded) return false;
        release();
        later = again;
        return true;
    }

    private static void forget() {
        Settings s = Settings.get();
        s.general.packHash = "";
        s.general.packFile = "";
        s.general.packLoading = false;
    }

    /** Removes the kept pack, as the game does on disconnection. */
    private static void release() {
        if (!loaded) return;
        changing();
        Minecraft.getInstance().getDownloadedPackSource().clearServerPack();
    }

    public static void tick(Minecraft mc) {
        if (later != null && mc.getOverlay() == null) {
            Runnable next = later;
            later = null;
            next.run();
            return;
        }
        if (starting) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            starting = false;
            Settings.get().general.packLoading = false;
            loaded = present();
        }
        if (!loaded || ticks++ % 20 != 0) return;
        if (mc.level == null) {
            quiet = 0;
            if (!Settings.get().general.keepPack) release();
        } else if (!zenkai(mc.getCurrentServer())) {
            release();
        } else if (!asked && ++quiet >= QUIET) {
            onDecline();
        }
    }
}
