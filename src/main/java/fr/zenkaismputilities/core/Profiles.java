package fr.zenkaismputilities.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.BiConsumer;

/**
 * Three starting points: Simple (discreet), Combat (camera, lock-on and alerts) and Complete (the normal settings of the mod). A profile only
 * switches the features listed here. It never touches the keys, wheels, presets, lists, looks or the interface, and never turns on a
 * feature that acts by itself on the server.
 */
public final class Profiles {
    private Profiles() {}

    public enum Kind { SIMPLE, COMBAT, COMPLETE }

    /** One switch, and the smallest profile that has it on. */
    private record Switch(String name, Kind from, Function<Settings, Boolean> get, BiConsumer<Settings, Boolean> set) {}

    private static final List<Switch> SWITCHES = List.of(
            new Switch("cameraModule", Kind.COMBAT, s -> s.cameraModule, (s, v) -> s.cameraModule = v),
            new Switch("lockNext", Kind.COMBAT, s -> s.lockNext, (s, v) -> s.lockNext = v),
            new Switch("lockKeep", Kind.COMBAT, s -> s.lockKeep, (s, v) -> s.lockKeep = v),
            new Switch("riftReturn", Kind.COMBAT, s -> s.riftReturn, (s, v) -> s.riftReturn = v),
            new Switch("riftPopup", Kind.COMBAT, s -> s.riftPopup, (s, v) -> s.riftPopup = v),
            new Switch("fightPopup", Kind.COMBAT, s -> s.fightPopup, (s, v) -> s.fightPopup = v),
            new Switch("mentalAlert", Kind.COMBAT, s -> s.mentalAlert, (s, v) -> s.mentalAlert = v),
            new Switch("handRefill", Kind.COMBAT, s -> s.handRefill, (s, v) -> s.handRefill = v),
            new Switch("chatTabs", Kind.COMPLETE, s -> s.chatTabs, (s, v) -> s.chatTabs = v),
            new Switch("emoteBar", Kind.COMPLETE, s -> s.emoteBar, (s, v) -> s.emoteBar = v),
            new Switch("sagaButton", Kind.COMPLETE, s -> s.sagaButton, (s, v) -> s.sagaButton = v),
            new Switch("blockButton", Kind.COMPLETE, s -> s.blockButton, (s, v) -> s.blockButton = v),
            new Switch("chestButton", Kind.COMPLETE, s -> s.chestButton, (s, v) -> s.chestButton = v),
            new Switch("sortButton", Kind.COMPLETE, s -> s.sortButton, (s, v) -> s.sortButton = v),
            new Switch("vaultButton", Kind.COMPLETE, s -> s.vaultButton, (s, v) -> s.vaultButton = v),
            new Switch("lobbyMapExtras", Kind.COMPLETE, s -> s.lobbyMapExtras, (s, v) -> s.lobbyMapExtras = v));

    /** What the last profile replaced, until the game closes. */
    private static Map<String, Boolean> before;
    private static String beforeName;

    public static void apply(Settings s, Kind kind) {
        if (before == null) {
            before = new HashMap<>();
            for (Switch one : SWITCHES) before.put(one.name, one.get.apply(s));
            beforeName = s.profile;
        }
        for (Switch one : SWITCHES) one.set.accept(s, kind.compareTo(one.from) >= 0);
        s.profile = kind.name();
    }

    public static boolean canUndo() {
        return before != null;
    }

    public static void undo(Settings s) {
        if (before == null) return;
        for (Switch one : SWITCHES) one.set.accept(s, before.get(one.name));
        s.profile = beforeName;
        before = null;
    }

    /** Profile chosen by the player and still true, or null: they may have changed a switch since. */
    public static Kind current(Settings s) {
        for (Kind kind : Kind.values()) {
            if (!kind.name().equals(s.profile)) continue;
            for (Switch one : SWITCHES) if (one.get.apply(s) != kind.compareTo(one.from) >= 0) return null;
            return kind;
        }
        return null;
    }

    static boolean known(String name) {
        for (Kind kind : Kind.values()) if (kind.name().equals(name)) return true;
        return false;
    }
}
