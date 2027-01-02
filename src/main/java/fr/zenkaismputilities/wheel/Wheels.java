package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.travel.LobbyMap;
import fr.zenkaismputilities.wheel.WheelSettings.Shortcut;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Content of the shortcut wheels: the initial one, and the shortcuts added only once by a new version. */
public final class Wheels {
    private Wheels() {}

    private static final String EMOTE = "zmpuemote";

    private static Shortcut menu() {
        return new Shortcut("ZMP Utils", "/" + ModCommands.COMMAND, "minecraft:nether_star");
    }

    private static Shortcut smelt() {
        return new Shortcut("Auto smelt", "/" + ModCommands.SMELT, "minecraft:blast_furnace");
    }

    private static Shortcut lobby() {
        return new Shortcut("Lobby map", "/" + LobbyMap.COMMAND, "zenkaiextra:textures/gui/esc/icon-lobbymap.png");
    }

    private static Shortcut craft() {
        return new Shortcut("Auto craft", "/" + ModCommands.CRAFT, "minecraft:iron_block");
    }

    private static Shortcut planets() {
        return new Shortcut("Planets", "/" + ModCommands.PLANETS, "minecraft:ender_eye");
    }

    /** All the automated menus. Offered by the editor when it is not on a wheel. */
    static Shortcut auto() {
        return new Shortcut("Auto menus", "/" + ModCommands.AUTO, "zenkaiextra:textures/gui/esc/icon-options.png");
    }

    private static Shortcut dungeon() {
        return new Shortcut("Dungeon", "/dungeon", "minecraft:iron_sword");
    }

    private static Shortcut warps() {
        return new Shortcut("Warps", "/warps", "minecraft:ender_pearl");
    }

    private static List<Shortcut> first() {
        return new ArrayList<>(List.of(
                new Shortcut("Vault", "/vault", "minecraft:ender_chest"),
                new Shortcut("Home", "/home", "minecraft:red_bed"),
                new Shortcut("Spawn", "/spawn", "minecraft:compass"),
                auto(),
                new Shortcut("Auction", "/ah", "minecraft:gold_ingot"),
                new Shortcut("Emotes", "/" + EMOTE, "minecraft:player_head"),
                menu(),
                new Shortcut("Forms", "/" + ModCommands.FORM, "dragonminez:flying_nimbus")));
    }

    /** First wheel of a new install before 3.1. */
    private static List<Shortcut> former() {
        return List.of(new Shortcut("Vault", "/vault", ""), new Shortcut("Home", "/home", ""), new Shortcut("Spawn", "/spawn", ""), dungeon(),
                new Shortcut("Auction", "/ah", ""), warps(), menu(), lobby());
    }

    /** Command without what follows it: "/home base" is the home shortcut of the player. */
    private static List<String> commands(List<Shortcut> wheel) {
        return wheel.stream().map(shortcut -> shortcut.command.trim().split(" ")[0]).toList();
    }

    static List<List<Shortcut>> copy(List<List<Shortcut>> wheels) {
        List<List<Shortcut>> copy = new ArrayList<>();
        for (List<Shortcut> wheel : wheels) {
            List<Shortcut> same = new ArrayList<>();
            for (Shortcut one : wheel) same.add(new Shortcut(one.label, one.command, one.icon));
            copy.add(same);
        }
        return copy;
    }

    /**
     * 3.1: a new first wheel, once. The one of the player moves to the second place and the others follow. One that was never changed is
     * replaced, and its shortcuts that are no longer on any wheel get their own. Everything can be put back (swap).
     */
    private static void renew(WheelSettings s) {
        List<Shortcut> old = s.wheels.get(0), fresh = first();
        if (old.isEmpty()) {
            s.wheels.set(0, fresh);
            return;
        }
        if (commands(old).containsAll(commands(fresh))) return;
        s.wheelsBefore = copy(s.wheels);
        // The home of the player stays the one of the first wheel.
        for (Shortcut one : old) if (one.command.trim().startsWith("/home ")) {
            fresh.set(1, new Shortcut(one.label, one.command, one.icon));
            break;
        }
        boolean untouched = old.size() == former().size();
        for (int i = 0; untouched && i < old.size(); i++)
            untouched = old.get(i).command.trim().equals(former().get(i).command) && old.get(i).label.equals(former().get(i).label);
        if (untouched) {
            s.wheels.set(0, fresh);
            for (Shortcut one : List.of(dungeon(), warps(), lobby())) once(s, one);
        } else s.wheels.add(0, fresh);
    }

    /** The wheels as they were before the new first one, or the way back: nothing is lost in either direction. */
    public static void swap(WheelSettings s) {
        if (s.wheelsBefore == null) return;
        List<List<Shortcut>> now = s.wheels;
        s.wheels = s.wheelsBefore;
        s.wheelsBefore = now;
        s.wheelsOld = !s.wheelsOld;
    }

    /** Rank commands collected from store.zenkaismp.net, plus /rtp. */
    private static List<Shortcut> second() {
        return new ArrayList<>(List.of(
                new Shortcut("Craft", "/craft", "minecraft:crafting_table"),
                new Shortcut("Smelt", "/smelt", "minecraft:furnace"),
                new Shortcut("Enchanter", "/enchanter", "minecraft:enchanting_table"),
                new Shortcut("Auto orb", "/autoorb", "minecraft:experience_bottle"),
                new Shortcut("RTP", "/rtp", "minecraft:grass_block"),
                dungeon(), warps(), lobby()));
    }

    public static List<List<Shortcut>> defaults() {
        return new ArrayList<>(List.of(first(), second()));
    }

    /** Repairs the wheels read from the file, then puts the shortcuts of new versions there. Nothing is ever replaced. */
    public static void sanitize(WheelSettings s) {
        if (s.wheels == null) {
            // New install: recipes are one click away in the automated menus, which take their place.
            if (s.shortcuts == null && s.shortcuts2 == null)
                s.toolShortcuts = s.smeltShortcut = s.lobbyShortcut = s.firstWheel = true;
            s.wheels = new ArrayList<>();
            s.wheels.add(s.shortcuts != null ? s.shortcuts : first());
            s.wheels.add(s.shortcuts2 != null ? s.shortcuts2 : second());
        }
        s.shortcuts = null;
        s.shortcuts2 = null;
        s.wheels.removeIf(Objects::isNull);
        while (s.wheels.size() > WheelSettings.MOST_WHEELS) s.wheels.remove(s.wheels.size() - 1);
        if (s.wheels.isEmpty()) s.wheels.add(first());
        for (List<Shortcut> wheel : s.wheels) wheel.removeIf(shortcut -> shortcut == null || shortcut.label == null
                || shortcut.command == null);
        if (s.wheelsBefore != null) {
            s.wheelsBefore.removeIf(Objects::isNull);
            for (List<Shortcut> wheel : s.wheelsBefore) wheel.removeIf(shortcut -> shortcut == null || shortcut.label == null
                    || shortcut.command == null);
            if (s.wheelsBefore.isEmpty()) s.wheelsBefore = null;
        }
        if (!s.firstWheel) {
            s.firstWheel = true;
            renew(s);
        }
        if (!s.menuShortcut) {
            s.menuShortcut = true;
            // This one does not create a wheel: the menu already opens with its key.
            if (!has(s, menu())) room(s, menu());
        }
        if (!s.smeltShortcut) {
            s.smeltShortcut = true;
            // The second wheel first: it is the one of the rank commands.
            if (!has(s, smelt())) {
                if (s.wheels.size() > 1 && s.wheels.get(1).size() < WheelSettings.MAX_SHORTCUTS) s.wheels.get(1).add(smelt());
                else s.place(smelt());
            }
        }
        if (!s.lobbyShortcut) {
            s.lobbyShortcut = true;
            once(s, lobby());
        }
        // The shortcut already there opened the blocks: it now opens the recipes, without a duplicate.
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) {
            if ("Auto craft".equals(shortcut.label) && ("/" + ModCommands.BLOCKS).equals(shortcut.command.trim()))
                shortcut.command = "/" + ModCommands.CRAFT;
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

    static boolean has(WheelSettings s, Shortcut wanted) {
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) if (wanted.command.equals(shortcut.command.trim()))
            return true;
        return false;
    }

    private static void once(WheelSettings s, Shortcut added) {
        if (!has(s, added)) s.place(added);
    }

    /** Puts the shortcut in the first wheel with some room. False when all are full. */
    public static boolean room(WheelSettings s, Shortcut added) {
        for (List<Shortcut> wheel : s.wheels) {
            if (wheel.size() >= WheelSettings.MAX_SHORTCUTS) continue;
            wheel.add(added);
            return true;
        }
        return false;
    }
}
