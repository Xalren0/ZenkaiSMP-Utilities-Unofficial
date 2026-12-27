package fr.zenkaismputilities;

import com.google.common.hash.Hashing;
import com.google.common.io.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Garde le pack de textures de ZenkaiSMP chargé entre deux connexions, et le charge avec le jeu au lancement.
 * Le jeu recharge tout à chaque connexion et à chaque déconnexion ; ici, seulement quand l'empreinte du pack change.
 */
public final class ServerPack {
    private ServerPack() {}

    /** Ajouté à DownloadedPackSource par notre mixin. */
    public interface Holder {
        /** Pose le pack sans recharger les ressources. Faux s'il est illisible. */
        boolean zenkaismp$attach(File file);

        boolean zenkaismp$filled();
    }

    private static final String ID = "server", FOLDER = "server-resource-packs";
    /** Secondes en jeu sans demande de pack avant de conclure que le serveur n'en a plus. */
    private static final int QUIET = 60;

    /** Vrai seulement quand le pack de cette empreinte est réellement chargé. Lu aussi par le fil du réseau. */
    private static volatile boolean loaded;
    private static volatile String hash = "";
    /** Change à chaque nouveau pack : un ancien téléchargement qui finit tard est ignoré. */
    private static volatile int turn;
    /** Le serveur a parlé de son pack depuis la connexion. */
    private static volatile boolean asked;
    private static boolean started, starting;
    private static int ticks, quiet;
    /** Connexion ou monde solo en attente que le pack soit retiré. */
    private static Runnable later;

    static boolean zenkai(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("zenkaismp.net") || h.endsWith(".zenkaismp.net");
    }

    static boolean zenkai(ServerData server) {
        return server != null && zenkai(ServerAddress.parseString(server.ip).getHost());
    }

    private static Holder holder() {
        return (Holder) Minecraft.getInstance().getDownloadedPackSource();
    }

    private static boolean present() {
        return holder().zenkaismp$filled() && Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(ID);
    }

    /** Juste avant le premier chargement des ressources : le pack déjà téléchargé en fait partie. */
    public static void start(PackRepository repository) {
        if (started) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || repository != mc.getResourcePackRepository()) return;
        started = true;
        try {
            Settings s = Settings.get();
            if (!s.keepPack || s.packHash.isEmpty()) return;
            if (s.packLoading) {
                // Le lancement précédent n'est pas allé au bout : par prudence, chargement normal cette fois.
                ZenkaiSMPUtilities.LOGGER.info("Last launch did not finish, server pack not preloaded");
                forget();
                s.save();
                return;
            }
            File file = new File(new File(mc.gameDirectory, FOLDER), s.packFile);
            if (!file.isFile() || !Files.asByteSource(file).hash(Hashing.sha1()).toString().equals(s.packHash)) return;
            if (!holder().zenkaismp$attach(file)) return;
            s.packLoading = true;
            s.save();
            hash = s.packHash;
            starting = true;
            // Même appel que le jeu à la connexion : l'ordre des packs est le même.
            repository.reload();
            ZenkaiSMPUtilities.LOGGER.info("Server pack {} loaded with the game", hash);
        } catch (IOException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Server pack not preloaded", e);
        }
    }

    /** Le serveur demande le pack déjà chargé : rien à refaire. */
    public static boolean same(String wanted) {
        return Settings.get().keepPack && loaded && !hash.isEmpty() && hash.equalsIgnoreCase(wanted) && present();
    }

    /** Le jeu veut retirer le pack. Vrai : on le garde. */
    public static boolean keep() {
        if (Settings.get().keepPack && loaded) return true;
        changing();
        return false;
    }

    public static void changing() {
        turn++;
        loaded = false;
    }

    /** Suit un chargement normal, pour retenir le pack une fois qu'il est vraiment en place. */
    public static void follow(URL url, String wanted, CompletableFuture<?> done) {
        // Sans empreinte valide, impossible de savoir s'il a changé : le jeu s'en occupe seul.
        if (loaded || !wanted.matches("[a-fA-F0-9]{40}")) return;
        int mine = turn;
        // Le nom que le jeu donne au fichier.
        String file = Hashing.sha1().hashString(url.toString(), StandardCharsets.UTF_8).toString();
        done.thenRun(() -> Minecraft.getInstance().execute(() -> {
            if (mine != turn || !present() || !zenkai(Minecraft.getInstance().getCurrentServer())) return;
            hash = wanted.toLowerCase(Locale.ROOT);
            loaded = true;
            Settings s = Settings.get();
            s.packHash = hash;
            s.packFile = file;
        }));
    }

    public static void onRequest() {
        asked = true;
    }

    /** Refusé par le joueur : il ne doit pas rester appliqué. */
    public static void onDecline() {
        forget();
        release();
    }

    /** Avant toute connexion : le pack ne suit pas le joueur sur un autre serveur. Vrai : elle reprendra après son retrait. */
    public static boolean onConnect(ServerAddress address, ServerData server, Runnable again) {
        asked = false;
        quiet = 0;
        boolean refused = server != null && server.getResourcePackStatus() == ServerData.ServerPackStatus.DISABLED;
        if (zenkai(address.getHost()) && !refused) return false;
        if (refused) forget();
        return leave(again);
    }

    /**
     * Retire le pack avant d'aller ailleurs. Se connecter pendant ce rechargement peut faire planter le jeu :
     * le serveur change la liste des blocs au moment où le jeu la lit. L'action attend donc la fin.
     */
    public static boolean leave(Runnable again) {
        if (!loaded) return false;
        release();
        later = again;
        return true;
    }

    private static void forget() {
        Settings s = Settings.get();
        s.packHash = "";
        s.packFile = "";
        s.packLoading = false;
    }

    /** Retire le pack gardé, comme le jeu le fait à la déconnexion. */
    private static void release() {
        if (!loaded) return;
        changing();
        Minecraft.getInstance().getDownloadedPackSource().clearServerPack();
    }

    static void tick(Minecraft mc) {
        if (later != null && mc.getOverlay() == null) {
            Runnable next = later;
            later = null;
            next.run();
            return;
        }
        if (starting) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            starting = false;
            Settings.get().packLoading = false;
            loaded = present();
        }
        if (!loaded || ticks++ % 20 != 0) return;
        if (mc.level == null) {
            quiet = 0;
            if (!Settings.get().keepPack) release();
        } else if (!zenkai(mc.getCurrentServer())) {
            release();
        } else if (!asked && ++quiet >= QUIET) {
            onDecline();
        }
    }
}
