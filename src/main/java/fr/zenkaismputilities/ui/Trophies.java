package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/**
 * Legendary trophies of the player, read where ZenkaiExtra stores what the server sends it, then remembered per account. The list is
 * requested once per launch, with the request the /trophies page makes, without opening a screen.
 */
public final class Trophies {
    private Trophies() {}

    private static final String DATA = "com.nonopichy.yggdrasilremake.client.zenkai.social.SocialDados";

    /** What the server says about a trophy: its name, its condition, the progress. */
    record Info(String name, String goal, long progress, long max, boolean secret) {}

    private static final Map<String, Info> INFO = new HashMap<>();
    private static boolean searched, synced;
    private static Field list, ready, look, name, progress, secret, goal, max;
    private static Method done, last;
    private static Method request;
    private static int ticks, asked, wanted;
    private static long next;
    /** Wait for the answer before asking again, doubled on each attempt. */
    private static final int TRIES = 5, WAIT_MS = 2000;
    /** The player has already clicked without the list arriving. */
    private static boolean tried;

    private static List<String> mine() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        return Settings.get().look.themesOwned.computeIfAbsent(id, k -> new ArrayList<>());
    }

    static boolean owned(String theme) {
        return theme.isEmpty() || theme.equals(Theme.CUSTOM) || mine().contains(theme);
    }

    /** The server list has been read since the connection. */
    static boolean synced() {
        return synced;
    }

    static Info info(String theme) {
        return INFO.get(theme);
    }

    /** Name of the trophy. The server's own replace ours as soon as they are known. */
    static String name(String theme) {
        String found = Settings.get().look.themeNames.get(theme);
        if (found != null) return found;
        return switch (theme) {
            case "" -> "ZenkaiSMP";
            case Theme.CUSTOM -> L.t("My colors");
            case "dragon_orbit" -> "Dragon Balls";
            case "shenron_coil" -> "Shenron";
            case "legend_aura" -> "The Legendary";
            case "ultra_silver" -> "Beyond Instinct";
            case "hakai_ring" -> "Destroyer of Worlds";
            case "time_rings" -> "Time Patroller";
            case "nebula_steps" -> "Star Traveler";
            case "guardian_wings" -> "Guardian of Earth";
            case "zenkai_crown" -> "Zenkai Legend";
            default -> L.t("Full moon");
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

    /** Requests the list like the /trophies page; it arrives a moment later. */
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

    /** Player click. False when the discreet request gave nothing: /trophies remains. */
    static boolean ask() {
        if (tried && !synced) return false;
        tried = true;
        return send();
    }

    /** Once per launch; as soon as the player is in game, then again as long as the server has not answered. */
    private static void auto(Minecraft mc) {
        if (synced) asked = TRIES;
        if (asked >= TRIES || !Settings.get().look.trophyAuto || mc.getCurrentServer() == null) return;
        long now = System.currentTimeMillis();
        if (now < next) return;
        next = now + ((long) WAIT_MS << asked);
        asked = send() ? asked + 1 : TRIES;
    }

    public static void tick(Minecraft mc) {
        // More often while the list is expected.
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
            // Emptied by ZenkaiExtra on each connection: a missing list removes nothing.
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
                INFO.put(id, new Info((String) name.get(trophy), (String) goal.get(step), progress.getLong(trophy),
                        max.getLong(step), hidden));
                if (!hidden) Settings.get().look.themeNames.put(id, (String) name.get(trophy));
            }
            List<String> known = mine();
            if (synced) for (String id : earned) if (!known.contains(id)) announce(id);
            // The server list is the reference, both ways.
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

    /** "Trophy won" card of the server: the theme is unlocked right away, even when /trophies has not been opened. */
    public static void toast(CompoundTag tag) {
        // k: 0 for a trophy, the rest is a summary or a cape. g: 3 and 4 for the Legendary ones.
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
                L.t("New menu theme unlocked: %s").formatted(name(id))), false);
    }
}
