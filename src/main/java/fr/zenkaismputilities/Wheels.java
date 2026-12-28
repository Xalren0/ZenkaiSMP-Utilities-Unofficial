package fr.zenkaismputilities;

import fr.zenkaismputilities.Settings.Shortcut;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Contenu des roues de raccourcis : celui du départ, et les raccourcis ajoutés une seule fois par une nouvelle version. */
final class Wheels {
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

    /** Commandes de grade relevées sur store.zenkaismp.net, plus /rtp. */
    private static List<Shortcut> second() {
        return new ArrayList<>(List.of(
                new Shortcut("Craft", "/craft", "minecraft:crafting_table"),
                new Shortcut("Smelt", "/smelt", "minecraft:furnace"),
                new Shortcut("Enchanter", "/enchanter", "minecraft:enchanting_table"),
                new Shortcut("Auto orb", "/autoorb", "minecraft:experience_bottle"),
                new Shortcut("RTP", "/rtp", "minecraft:grass_block"),
                smelt(), craft(), planets()));
    }

    static List<List<Shortcut>> defaults() {
        return new ArrayList<>(List.of(first(), second()));
    }

    /** Répare les roues lues dans le fichier, puis y pose les raccourcis des nouvelles versions. Rien n'est jamais remplacé. */
    static void sanitize(Settings s) {
        if (s.wheels == null) {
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
            // Celui-ci ne crée pas de roue : le menu s'ouvre déjà avec sa touche.
            if (!has(s, menu())) room(s, menu());
        }
        if (!s.smeltShortcut) {
            s.smeltShortcut = true;
            // La deuxième roue d'abord : c'est celle des commandes de grade.
            if (!has(s, smelt())) {
                if (s.wheels.size() > 1 && s.wheels.get(1).size() < Settings.MAX_SHORTCUTS) s.wheels.get(1).add(smelt());
                else s.place(smelt());
            }
        }
        if (!s.lobbyShortcut) {
            s.lobbyShortcut = true;
            once(s, lobby());
        }
        // Le raccourci déjà posé ouvrait les blocs : il passe aux recettes, sans doublon.
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) {
            if ("Auto craft".equals(shortcut.label) && ("/" + ClientEvents.BLOCKS).equals(shortcut.command.trim())) shortcut.command = "/" + ClientEvents.CRAFT;
        }
        if (!s.toolShortcuts) {
            s.toolShortcuts = true;
            once(s, craft());
            once(s, planets());
        }
    }

    private static boolean has(Settings s, Shortcut wanted) {
        for (List<Shortcut> wheel : s.wheels) for (Shortcut shortcut : wheel) if (wanted.command.equals(shortcut.command.trim())) return true;
        return false;
    }

    private static void once(Settings s, Shortcut added) {
        if (!has(s, added)) s.place(added);
    }

    /** Pose le raccourci dans la première roue qui a de la place. Faux si toutes sont pleines. */
    static boolean room(Settings s, Shortcut added) {
        for (List<Shortcut> wheel : s.wheels) {
            if (wheel.size() >= Settings.MAX_SHORTCUTS) continue;
            wheel.add(added);
            return true;
        }
        return false;
    }
}
