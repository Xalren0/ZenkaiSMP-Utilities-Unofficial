package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trophées Legendary du joueur, lus là où ZenkaiExtra range ce que le serveur lui envoie, puis retenus par compte.
 * La liste est demandée une fois par lancement, avec la demande que fait la page /trophies, sans ouvrir d'écran.
 */
public final class Trophies {
    private Trophies() {}

    private static final String DATA = "com.nonopichy.yggdrasilremake.client.zenkai.social.SocialDados";

    /** Ce que le serveur dit d'un trophée : son nom, sa condition, l'avancée. */
    record Info(String name, String goal, long progress, long max, boolean secret) {}

    private static final Map<String, Info> INFO = new HashMap<>();
    private static boolean searched, synced;
    private static Field list, ready, look, name, progress, secret, goal, max;
    private static Method done, last;
    private static Method request;
    private static int ticks, asked, wanted;
    private static long next;
    /** Attente de la réponse avant de redemander, doublée à chaque essai. */
    private static final int TRIES = 5, WAIT_MS = 2000;
    /** Le joueur a déjà cliqué sans que la liste arrive. */
    private static boolean tried;

    private static List<String> mine() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        return Settings.get().themesOwned.computeIfAbsent(id, k -> new ArrayList<>());
    }

    static boolean owned(String theme) {
        return theme.isEmpty() || theme.equals(Theme.CUSTOM) || mine().contains(theme);
    }

    /** La liste du serveur a été lue depuis la connexion. */
    static boolean synced() {
        return synced;
    }

    static Info info(String theme) {
        return INFO.get(theme);
    }

    /** Nom du trophée. Ceux du serveur remplacent les nôtres dès qu'ils sont connus. */
    static String name(String theme) {
        String found = Settings.get().themeNames.get(theme);
        if (found != null) return found;
        return switch (theme) {
            case "" -> "ZenkaiSMP";
            case Theme.CUSTOM -> L.t("My colors", "Mes couleurs");
            case "dragon_orbit" -> "Dragon Balls";
            case "shenron_coil" -> "Shenron";
            case "legend_aura" -> "The Legendary";
            case "ultra_silver" -> "Beyond Instinct";
            case "hakai_ring" -> "Destroyer of Worlds";
            case "time_rings" -> "Time Patroller";
            case "nebula_steps" -> "Star Traveler";
            case "guardian_wings" -> "Guardian of Earth";
            case "zenkai_crown" -> "Zenkai Legend";
            default -> L.t("Full moon", "Pleine lune");
        };
    }

    private static void search() {
        searched = true;
        try {
            Class<?> data = Class.forName(DATA), trophy = Class.forName(DATA + "$Trofeu"), step = Class.forName(DATA + "$Grau");
            ready = data.getField("trofeusProntos");
            look = trophy.getField("vis");
            name = trophy.getField("n");
            progress = trophy.getField("p");
            secret = trophy.getField("sec");
            goal = step.getField("t");
            max = step.getField("m");
            done = trophy.getMethod("feito");
            last = trophy.getMethod("ultimo");
            list = data.getField("TROFEUS");
        } catch (ReflectiveOperationException | LinkageError e) {
            list = null;
            ZenkaiSMPUtilities.LOGGER.info("ZenkaiExtra trophies not found, themes stay as they are");
        }
        try {
            Class<?> net = Class.forName("com.nonopichy.yggdrasilremake.common.zenkai.social.SocialNet");
            wanted = net.getField("P_TROFEUS").getInt(null);
            request = net.getMethod("pedir", int.class, String.class, int.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            request = null;
        }
    }

    /** Demande la liste comme la page /trophies ; elle arrive un instant après. */
    private static boolean send() {
        if (!searched) search();
        if (request == null || list == null) return false;
        try {
            request.invoke(null, wanted, "", 0);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            request = null;
            return false;
        }
    }

    /** Clic du joueur. Faux si la demande discrète n'a rien donné : il reste /trophies. */
    static boolean ask() {
        if (tried && !synced) return false;
        tried = true;
        return send();
    }

    /** Une fois par lancement ; dès l'arrivée en jeu, puis de nouveau tant que le serveur n'a pas répondu. */
    private static void auto(Minecraft mc) {
        if (synced) asked = TRIES;
        if (asked >= TRIES || !Settings.get().trophyAuto || mc.getCurrentServer() == null) return;
        long now = System.currentTimeMillis();
        if (now < next) return;
        next = now + ((long) WAIT_MS << asked);
        asked = send() ? asked + 1 : TRIES;
    }

    static void tick(Minecraft mc) {
        // Plus souvent tant que la liste est attendue.
        if (ticks++ % (mc.player != null && !synced && asked < TRIES ? 4 : 20) != 0) return;
        if (mc.player == null) {
            synced = false;
            next = 0;
        } else {
            read();
            auto(mc);
        }
        Theme.refresh();
    }

    private static void read() {
        if (!searched) search();
        if (list == null) return;
        try {
            // Vidée par ZenkaiExtra à chaque connexion : une liste absente ne retire rien.
            List<?> trophies = (List<?>) list.get(null);
            if (!ready.getBoolean(null) || trophies.isEmpty()) {
                synced = false;
                return;
            }
            List<String> earned = new ArrayList<>();
            for (Object trophy : trophies) {
                String id = (String) look.get(trophy);
                if (id == null || id.isEmpty() || !Theme.known(id)) continue;
                Object step = last.invoke(trophy);
                boolean got = (boolean) done.invoke(trophy), hidden = secret.getBoolean(trophy) && !got;
                if (got) earned.add(id);
                INFO.put(id, new Info((String) name.get(trophy), (String) goal.get(step), progress.getLong(trophy), max.getLong(step), hidden));
                if (!hidden) Settings.get().themeNames.put(id, (String) name.get(trophy));
            }
            List<String> known = mine();
            if (synced) for (String id : earned) if (!known.contains(id)) announce(id);
            // La liste du serveur fait foi, dans les deux sens.
            if (!known.equals(earned)) {
                known.clear();
                known.addAll(earned);
            }
            synced = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            list = null;
            ZenkaiSMPUtilities.LOGGER.warn("ZenkaiExtra trophies unreadable, themes stay as they are", e);
        }
    }

    /** Carte « trophée gagné » du serveur : le thème est débloqué aussitôt, même si /trophies n'a pas été ouvert. */
    public static void toast(CompoundTag tag) {
        // k : 0 pour un trophée, le reste est un résumé ou une cape. g : 3 et 4 pour les Legendary.
        if (tag == null || tag.getInt("k") != 0 || tag.getInt("g") < 3) return;
        String earned = tag.getString("n");
        for (Theme.Look theme : Theme.ALL) {
            String id = theme.id();
            if (owned(id) || !name(id).equals(earned)) continue;
            mine().add(id);
            announce(id);
        }
    }

    private static void announce(String id) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(
                L.t("New menu theme unlocked: %s", "Nouveau thème de menu débloqué : %s").formatted(name(id))), false);
    }
}
