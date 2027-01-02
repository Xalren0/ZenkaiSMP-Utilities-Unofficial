package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.render.Warm;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Presets of the wardrobe, and putting one on. A preset only starts after a click, a key or a command: one request at a time, the next one
 * after the server's answer.
 */
public final class Wardrobe {
    private Wardrobe() {}

    /** The server ignores two requests less than 250 ms apart. */
    private static final long PACE = 300, PATIENCE = WardrobeList.PATIENCE;

    private static Map<String, String> wanted;
    private static String label = "", status = "";
    private static boolean good;
    private static final Set<String> skipped = new HashSet<>();
    private static final List<String> missing = new ArrayList<>(), refused = new ArrayList<>();
    private static PresetLogic.Step pending;
    private static long sentAt, startedAt;
    private static Object answerBefore;
    /** The requested weapon skin found no weapon within reach. */
    private static boolean unarmed;

    /** What the player wears now, settings of the tab included. */
    public static Map<String, String> worn() {
        Map<String, String> worn = new HashMap<>();
        Player me = Minecraft.getInstance().player;
        Settings s = Settings.get();
        worn.put(PresetLogic.CHAMPA, s.wardrobe.champaSkin ? "1" : "0");
        worn.put(PresetLogic.NO_MASK, s.wardrobe.doomNoMask ? "1" : "0");
        worn.put(PresetLogic.HOOD_DOWN, s.wardrobe.doomHoodDown ? "1" : "0");
        worn.put(PresetLogic.HORNS, s.wardrobe.hornsOnly ? "1" : "0");
        for (int i = 0; i < LookLogic.PARTS; i++) worn.put(LookLogic.slot(i), Skins.whole() ? "" : Looks.chosen(i));
        if (me == null) return worn;
        WardrobeApi.equipped(worn, me);
        worn.put(WardrobeList.WEAPON, WardrobeList.skinOf(Weapons.mine(me)));
        return worn;
    }

    public static List<WardrobeSettings.SkinPreset> presets() {
        Player me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : Settings.get().wardrobe.skinPresets.computeIfAbsent(me.getUUID().toString(),
                key -> new ArrayList<>());
    }

    public static List<String> names() {
        return presets().stream().map(preset -> preset.name).toList();
    }

    /** From the chat or the wheel. */
    public static void apply(String name) {
        List<WardrobeSettings.SkinPreset> all = presets();
        int at = PresetLogic.find(names(), name);
        if (at < 0) say(L.t("No preset named %s").formatted(PresetLogic.clean(name)), false);
        else apply(all.get(at));
    }

    public static void next() {
        int at = PresetLogic.after(names(), Settings.get().wardrobe.lastPreset);
        if (at < 0) say(L.t("No preset yet: Menu > My style > Outfit presets"), false);
        else apply(presets().get(at));
    }

    public static void apply(WardrobeSettings.SkinPreset preset) {
        Settings s = Settings.get();
        s.wardrobe.lastPreset = preset.name;
        String champa = preset.slots.get(PresetLogic.CHAMPA), mask = preset.slots.get(PresetLogic.NO_MASK);
        String hood = preset.slots.get(PresetLogic.HOOD_DOWN), horns = preset.slots.get(PresetLogic.HORNS);
        if (champa != null) s.wardrobe.champaSkin = champa.equals("1");
        if (mask != null) s.wardrobe.doomNoMask = mask.equals("1");
        if (hood != null) s.wardrobe.doomHoodDown = hood.equals("1");
        if (horns != null) s.wardrobe.hornsOnly = horns.equals("1");
        for (int i = 0; i < LookLogic.PARTS; i++)
            if (preset.slots.containsKey(LookLogic.slot(i))) Looks.choose(i, preset.slots.get(LookLogic.slot(i)));
        Bodies.outfit(preset.body);
        s.save();
        apply(preset.name, preset.slots);
    }

    /** A change already sent is finished first: what follows is decided with what the server will have answered. */
    static void apply(String name, Map<String, String> slots) {
        wanted = new HashMap<>(slots);
        label = name;
        skipped.clear();
        missing.clear();
        refused.clear();
        Warm.watch();
        unarmed = false;
        startedAt = System.currentTimeMillis();
        boolean known = true;
        for (String slot : PresetLogic.WORN) {
            String id = slots.get(slot);
            if (id != null && !WardrobeList.owned(slot, id)) known = false;
        }
        // Everything is already known: nothing to ask again, the change goes right away.
        if (!known) {
            WardrobeList.changed();
            fresh = WardrobeList.version();
            WardrobeList.ask();
        } else fresh = -1;
        say(L.t("Changing: %s").formatted(name), true);
    }

    /** Version of the lists at the time of the request; -1: nothing to wait for. */
    private static int fresh = -1;

    public static boolean busy() {
        return wanted != null;
    }

    public static String status() {
        return status;
    }

    static boolean good() {
        return good;
    }

    static void forget() {
        status = "";
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            Weapons.forget();
            wanted = null;
            pending = null;
            return;
        }
        if (pending == null && wanted == null) return;
        long now = System.currentTimeMillis();
        Map<String, String> worn = worn();
        if (pending != null) {
            boolean done = pending.to().equals(worn.getOrDefault(pending.slot(), ""));
            String notice = done ? null : refusal();
            if (!done && notice == null && now - sentAt < PATIENCE) return;
            if (!done && wanted != null) {
                skipped.add(pending.slot());
                refused.add(notice != null && !notice.isEmpty() ? notice
                        : WardrobeList.name(pending.slot(), pending.to().isEmpty() ? pending.from() : pending.to()));
            }
            pending = null;
        }
        if (wanted == null || now - sentAt < PACE) return;
        if (fresh >= 0) {
            boolean skinsKnown = WardrobeList.version() != fresh, cosmeticsKnown = WardrobeApi.answer() != null;
            if ((!skinsKnown || !cosmeticsKnown) && now - startedAt < PATIENCE) return;
            fresh = -1;
            if (!skinsKnown && !cosmeticsKnown) {
                stop();
                say(L.t("The server did not answer. Try again."), false);
                return;
            }
        }
        PresetLogic.Step step = PresetLogic.next(wanted, worn, skipped);
        if (step == null) {
            finish();
            return;
        }
        if (!WardrobeList.owned(step.slot(), step.to())) {
            skipped.add(step.slot());
            missing.add(WardrobeList.name(step.slot(), step.to()));
            return;
        }
        if (step.slot().equals(WardrobeList.WEAPON)) {
            Weapons.Ready ready = Weapons.ready(mc, WardrobeList.model(step.to().isEmpty() ? step.from() : step.to()));
            if (ready == Weapons.Ready.SOON) return;
            if (ready == Weapons.Ready.NO) {
                skipped.add(WardrobeList.WEAPON);
                unarmed = true;
                return;
            }
        }
        try {
            send(step);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WardrobeApi.failed(e);
            stop();
            say(L.t("Skins of the server not readable"), false);
        }
    }

    static void stop() {
        Weapons.back();
        wanted = null;
        pending = null;
    }

    private static void finish() {
        Weapons.back();
        wanted = null;
        WardrobeList.changed();
        if (!refused.isEmpty()) say(L.t("Refused by the server: %s").formatted(String.join(", ", refused)), false);
        else if (unarmed) say(L.t("Put that weapon in your hotbar, then try again"), false);
        else if (!missing.isEmpty()) say(L.t("Not yours yet: %s").formatted(String.join(", ", missing)), false);
        else say(L.t("Done: %s").formatted(label), true);
    }

    /** Refusal written by the server in its answer, or null. */
    private static String refusal() {
        Object answer = WardrobeApi.answer();
        if (answer == null || answer == answerBefore || WardrobeApi.kind(pending.slot()) < 0) return null;
        try {
            return (boolean) Reflect.get(answer, "noticeError") ? WardrobeList.plain((String) Reflect.get(answer, "notice")) : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void send(PresetLogic.Step step) throws ReflectiveOperationException {
        sentAt = System.currentTimeMillis();
        int kind = WardrobeApi.kind(step.slot());
        if (kind < 0) {
            // A single command to put on and take off: clicking the one being worn removes it. For a weapon, it is an empty name.
            WardrobeList.quiet();
            WardrobeApi.skin(step.to().isEmpty() && !step.slot().equals(WardrobeList.WEAPON) ? step.from() : step.to());
            pending = step;
            return;
        }
        answerBefore = WardrobeApi.answer();
        String off = step.from();
        if (kind == 1) {
            // Free 3D auras are a DragonMineZ setting: they give way to a server aura.
            boolean free = step.to().startsWith(PresetLogic.FREE_3D);
            WardrobeApi.choose3D(free ? step.to().substring(PresetLogic.FREE_3D.length()) : null);
            if (off.startsWith(PresetLogic.FREE_3D)) off = "";
            if (free || step.to().isEmpty()) {
                if (!off.isEmpty()) WardrobeApi.act(WardrobeApi.OFF, kind, off);
                pending = step;
                return;
            }
        }
        if (step.to().isEmpty()) WardrobeApi.act(WardrobeApi.OFF, kind, off);
        else WardrobeApi.act(WardrobeApi.ON, kind, step.to());
        pending = step;
    }

    private static void say(String text, boolean fine) {
        status = text;
        good = fine;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) mc.gui.setOverlayMessage((Component) Ui.text(text), false);
    }
}
