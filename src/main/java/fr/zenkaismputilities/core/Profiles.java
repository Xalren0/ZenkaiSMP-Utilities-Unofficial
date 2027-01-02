package fr.zenkaismputilities.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Three starting points: Simple (discreet), Combat (camera, lock-on and alerts) and Complete (the normal settings of the mod). A
 * profile only
 * switches the features listed here. It never touches the keys, wheels, presets, lists, looks or the interface, and never turns on a
 * feature that acts by itself on the server.
 */
public final class Profiles {
    private Profiles() {}

    public enum Kind { SIMPLE, COMBAT, COMPLETE }

    /** One switch, and the smallest profile that has it on. */
    private record Switch(String name, Kind from, Function<Settings, Boolean> get, BiConsumer<Settings, Boolean> set) {}

    private static final List<Switch> SWITCHES = List.of(
            new Switch("cameraModule", Kind.COMBAT, s -> s.camera.cameraModule, (s, v) -> s.camera.cameraModule = v),
            new Switch("lockNext", Kind.COMBAT, s -> s.combat.lockNext, (s, v) -> s.combat.lockNext = v),
            new Switch("lockKeep", Kind.COMBAT, s -> s.combat.lockKeep, (s, v) -> s.combat.lockKeep = v),
            new Switch("riftReturn", Kind.COMBAT, s -> s.travel.riftReturn, (s, v) -> s.travel.riftReturn = v),
            new Switch("riftPopup", Kind.COMBAT, s -> s.travel.riftPopup, (s, v) -> s.travel.riftPopup = v),
            new Switch("fightPopup", Kind.COMBAT, s -> s.combat.fightPopup, (s, v) -> s.combat.fightPopup = v),
            new Switch("mentalAlert", Kind.COMBAT, s -> s.combat.mentalAlert, (s, v) -> s.combat.mentalAlert = v),
            new Switch("handRefill", Kind.COMBAT, s -> s.item.handRefill, (s, v) -> s.item.handRefill = v),
            new Switch("chatTabs", Kind.COMPLETE, s -> s.chat.chatTabs, (s, v) -> s.chat.chatTabs = v),
            new Switch("emoteBar", Kind.COMPLETE, s -> s.chat.emoteBar, (s, v) -> s.chat.emoteBar = v),
            new Switch("sagaButton", Kind.COMPLETE, s -> s.world.sagaButton, (s, v) -> s.world.sagaButton = v),
            new Switch("blockButton", Kind.COMPLETE, s -> s.craft.blockButton, (s, v) -> s.craft.blockButton = v),
            new Switch("chestButton", Kind.COMPLETE, s -> s.craft.chestButton, (s, v) -> s.craft.chestButton = v),
            new Switch("sortButton", Kind.COMPLETE, s -> s.item.sortButton, (s, v) -> s.item.sortButton = v),
            new Switch("vaultButton", Kind.COMPLETE, s -> s.item.vaultButton, (s, v) -> s.item.vaultButton = v),
            new Switch("lobbyMapExtras", Kind.COMPLETE, s -> s.travel.lobbyMapExtras, (s, v) -> s.travel.lobbyMapExtras = v));

    /** What the last profile replaced, until the game closes. */
    private static Map<String, Boolean> before;
    private static String beforeName;

    public static void apply(Settings s, Kind kind) {
        if (before == null) {
            before = new HashMap<>();
            for (Switch one : SWITCHES) before.put(one.name, one.get.apply(s));
            beforeName = s.menu.profile;
        }
        for (Switch one : SWITCHES) one.set.accept(s, kind.compareTo(one.from) >= 0);
        s.menu.profile = kind.name();
    }

    public static boolean canUndo() {
        return before != null;
    }

    public static void undo(Settings s) {
        if (before == null) return;
        for (Switch one : SWITCHES) one.set.accept(s, before.get(one.name));
        s.menu.profile = beforeName;
        before = null;
    }

    /** Profile chosen by the player and still true, or null: they may have changed a switch since. */
    public static Kind current(Settings s) {
        for (Kind kind : Kind.values()) {
            if (!kind.name().equals(s.menu.profile)) continue;
            for (Switch one : SWITCHES) if (one.get.apply(s) != kind.compareTo(one.from) >= 0) return null;
            return kind;
        }
        return null;
    }

    public static boolean known(String name) {
        for (Kind kind : Kind.values()) if (kind.name().equals(name)) return true;
        return false;
    }
}
