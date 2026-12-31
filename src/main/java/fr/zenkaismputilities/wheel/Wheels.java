package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.core.Settings.Shortcut;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.travel.LobbyMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Content of the shortcut wheels: the initial one, and the shortcuts added only once by a new version. */
public final class Wheels {
    private Wheels() {}

    private static Shortcut menu() {
        return new Shortcut("ZMP Utils", "/" + ClientEvents.COMMAND, "minecraft:nether_star");
    }

    private static Shortcut smelt() {
        return new Shortcut("Auto smelt", "/" + ClientEvents.SMELT, "minecraft:blast_furnace");
    }

    private static Shortcut lobby() {
        return new Shortcut("Lobby map", "/" + LobbyMap.COMMAND, "zenkaiextra:textures/gui/esc/icon-lobbymap.png");
    }

    private static Shortcut craft() {
        return new Shortcut("Auto craft", "/" + ClientEvents.CRAFT, "minecraft:iron_block");
    }

    private static Shortcut planets() {
        return new Shortcut("Planets", "/" + ClientEvents.PLANETS, "minecraft:ender_eye");
    }

    /** All the automated menus. Offered by the editor when it is not on a wheel. */
    static Shortcut auto() {
        return new Shortcut("Auto menus", "/" + ClientEvents.AUTO, ToolsScreen.ICON);
    }

    private static List<Shortcut> first() {
        return new ArrayList<>(List.of(
                new Shortcut("Vault", "/vault", "minecraft:ender_chest"),
                new Shortcut("Home", "/home", "minecraft:red_bed"),
                new Shortcut("Spawn", "/spawn", "minecraft:compass"),
                new Shortcut("Dungeon", "/dungeon", "minecraft:iron_sword"),
                new Shortcut("Auction", "/ah", "minecraft:gold_ingot"),
                new Shortcut("Warps", "/warps", "minecraft:ender_pearl"),
                menu(), lobby()));
    }

    /** Rank commands collected from store.zenkaismp.net, plus /rtp. */
    private static List<Shortcut> second() {
        return new ArrayList<>(List.of(
                new Shortcut("Craft", "/craft", "minecraft:crafting_table"),
                new Shortcut("Smelt", "/smelt", "minecraft:furnace"),
                new Shortcut("Enchanter", "/enchanter", "minecraft:enchanting_table"),
                new Shortcut("Auto orb", "/autoorb", "minecraft:experience_bottle"),
                new Shortcut("RTP", "/rtp", "minecraft:grass_block"),
                smelt(), auto(), planets()));
    }

    public static List<List<Shortcut>> defaults() {
        return new ArrayList<>(List.of(first(), second()));
    }

    /** Repairs the wheels read from the file, then puts the shortcuts of new versions there. Nothing is ever replaced. */
    public static void sanitize(Settings s) {
        if (s.wheels == null) {
            // New install: recipes are one click away in the automated menus, which take their place.
            if (s.shortcuts == null && s.shortcuts2 == null) s.toolShortcuts = true;
            s.wheels = new ArrayList<>();
            s.wheels.add(s.shortcuts != null ? s.shortcuts : first());
            s.wheels.add(s.shortcuts2 != null ? s.shortcuts2 : second());
        }
        s.shortcuts = null;
        s.shortcuts2 = null;
        s.wheels.removeIf(Objects::isNull);
        while (s.wheels.size() > Settings.MAX_WHEELS) s.wheels.remove(s.wheels.size() - 1);
        if (s.wheels.isEmpty()) s.wheels.add(first());
        for (List<Shortcut> wheel : s.wheels) wheel.removeIf(shortcut -> shortcut == null || shortcut.label == null || shortcut.command == null);
        if (!s.menuShortcut) {
            s.menuShortcut = true;
            // This one does not create a wheel: the menu already opens with its key.
            if (!has(s, menu())) room(s, menu());
        }
        if (!s.smeltShortcut) {
            s.smeltShortcut = true;
            // The second wheel first: it is the one of the rank commands.
            if (!has(s, smelt())) {
                if (s.wheels.size() > 1 && s.wheels.get(1).size() < Settings.MAX_SHORTCUTS) s.wheels.get(1).add(smelt());
                else s.place(smelt());
            }
        }
        if (!s.lobbyShortcut) {
            s.lobbyShortcut = true;
            once(s, lobby());
        }
        // The shortcut already there opened the blocks: it now opens the recipes, without a duplicate.
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) {
            if ("Auto craft".equals(shortcut.label) && ("/" + ClientEvents.BLOCKS).equals(shortcut.command.trim()))
                shortcut.command = "/" + ClientEvents.CRAFT;
        }
        if (!s.toolShortcuts) {
            s.toolShortcuts = true;
            once(s, craft());
            once(s, planets());
        }
        if (!s.autoShortcut) {
            s.autoShortcut = true;
            // Only in a free place: the wheels of the player do not change.
            if (!has(s, auto())) room(s, auto());
        }
    }

    static boolean has(Settings s, Shortcut wanted) {
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) if (wanted.command.equals(shortcut.command.trim())) return true;
        return false;
    }

    private static void once(Settings s, Shortcut added) {
        if (!has(s, added)) s.place(added);
    }

    /** Puts the shortcut in the first wheel with some room. False when all are full. */
    public static boolean room(Settings s, Shortcut added) {
        for (List<Shortcut> wheel : s.wheels) {
            if (wheel.size() >= Settings.MAX_SHORTCUTS) continue;
            wheel.add(added);
            return true;
        }
        return false;
    }
}
