package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.emote.Stunt.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** All the emotes. The generic ones are drawn for this mod; the poses and the attacks of the server use the animations of the server. */
public final class EmoteList {
    private EmoteList() {}

    private static final List<Emote> ALL = new ArrayList<>();

    static {
        // Never change a number: the other players hear it.
        once(1, "wave", () -> L.t("Hello"), "minecraft:bell");
        once(2, "bow", () -> L.t("Bow"), "minecraft:bamboo");
        loop(3, "clap", () -> L.t("Applause"), "minecraft:firework_rocket", false);
        loop(4, "laugh", () -> L.t("Laugh"), "minecraft:sunflower", false);
        loop(5, "cry", () -> L.t("Cry"), "minecraft:ghast_tear", false);
        once(6, "facepalm", () -> L.t("Facepalm"), "minecraft:barrier");
        once(7, "point", () -> L.t("Point"), "minecraft:arrow");
        loop(8, "crossed", () -> L.t("Arms crossed"), "minecraft:iron_chestplate", false);
        loop(9, "sit", () -> L.t("Sit"), "minecraft:oak_stairs", true);
        loop(10, "nap", () -> L.t("Nap"), "minecraft:red_bed", true);
        loop(11, "cheer", () -> L.t("Victory"), "minecraft:totem_of_undying", false);
        loop(12, "groove", () -> L.t("Dance"), "minecraft:jukebox", false);
        loop(13, "swing", () -> L.t("Arm swing dance"), "minecraft:note_block", false);
        loop(14, "pushups", () -> L.t("Push-ups"), "minecraft:anvil", true);
        loop(15, "think", () -> L.t("Think"), "minecraft:book", false);
        once(16, "shrug", () -> L.t("Shrug"), "minecraft:feather");
        loop(17, "kneel", () -> L.t("Kneel"), "minecraft:golden_helmet", true);
        once(18, "taunt", () -> L.t("Come at me"), "minecraft:blaze_powder");
        loop(19, "heropose", () -> L.t("Heroic pose"), "minecraft:gold_block", true);
        loop(20, "champion", () -> L.t("Champion pose"), "minecraft:golden_sword", true);
        loop(21, "defeated", () -> L.t("Defeated"), "minecraft:wither_rose", true);
        loop(22, "handsback", () -> L.t("Hands behind the back"), "minecraft:leather_chestplate", true);
        loop(23, "thinker", () -> L.t("The thinker"), "minecraft:writable_book", true);
        loop(24, "lean", () -> L.t("Lean back, arms crossed"), "minecraft:stone_bricks", true);
        loop(25, "floating", () -> L.t("Float, arms crossed"), "minecraft:elytra", true);
        loop(26, "lounge", () -> L.t("Lounge"), "minecraft:campfire", true);
        loop(27, "beast", () -> L.t("Beast stance"), "minecraft:bone", true);

        // 28 to 31 are free; 32 to 43 and 64 to 75 belong to the server.
        loop(44, "flex", () -> L.t("Muscle show"), "minecraft:iron_ingot", false);
        once(45, "salute", () -> L.t("Salute"), "minecraft:white_banner");
        once(46, "thumbsup", () -> L.t("Thumbs up"), "minecraft:emerald");
        loop(47, "shadowbox", () -> L.t("Shadow boxing"), "minecraft:red_wool", false);
        loop(48, "jacks", () -> L.t("Jumping jacks"), "minecraft:slime_ball", true);
        loop(49, "airguitar", () -> L.t("Air guitar"), "minecraft:music_disc_cat", false);
        loop(50, "robot", () -> L.t("Robot dance"), "minecraft:redstone", false);
        once(51, "stretch", () -> L.t("Stretch"), "minecraft:string");
        loop(52, "plead", () -> L.t("Beg"), "minecraft:poppy", false);
        once(53, "spin", () -> L.t("Spin"), "minecraft:ender_pearl");

        loop(54, "openarms", () -> L.t("Open arms"), "minecraft:target", true);
        loop(55, "pockets", () -> L.t("Hands in pockets"), "minecraft:leather_leggings", true);
        loop(56, "fighter", () -> L.t("Martial artist"), "minecraft:stick", true);
        loop(57, "crane", () -> L.t("Crane stance"), "minecraft:feather", true);
        loop(58, "hilt", () -> L.t("Ready to draw"), "minecraft:iron_sword", true);
        loop(59, "prayer", () -> L.t("Hands joined"), "minecraft:candle", true);
        loop(60, "airnap", () -> L.t("Nap in the air"), "minecraft:white_bed", true);
        loop(61, "tyrant", () -> L.t("Tyrant"), "minecraft:purple_dye", true);
        loop(62, "angelic", () -> L.t("Angel's manners"), "minecraft:diamond", true);
        loop(63, "ascend", () -> L.t("Ascension"), "minecraft:beacon", true);

        server(32, "meditate", () -> L.t("Meditation"), "minecraft:lily_pad", true, true, "base.meditation");
        server(33, "guard", () -> L.t("Guard"), "minecraft:shield", true, false, "base.block");
        server(34, "charge", () -> L.t("Ki charge"), "minecraft:glowstone", true, true, "base.ki_charge_saiyan");
        server(35, "overcharge", () -> L.t("Ki overcharge"), "minecraft:lightning_rod", true, true, "base.ki_overcharge");
        server(36, "rage", () -> L.t("Cry of rage"), "minecraft:goat_horn", true, true, "evs.rage_scream");
        server(37, "transform", () -> L.t("Transformation"), "minecraft:nether_star", true, true, "transf.ssj");
        server(38, "taiyoken", () -> "Taiyoken", "minecraft:lantern", false, true, "evs.taiyoken");
        server(39, "fusionleft", () -> L.t("Fusion, left"), "minecraft:lime_dye", false, true, "base.fusion_dance_left");
        server(40, "fusionright", () -> L.t("Fusion, right"), "minecraft:orange_dye", false, true, "base.fusion_dance_right");
        server(41, "knockedout", () -> L.t("Knocked out"), "minecraft:skeleton_skull", true, true, "base.faint_horizontal");
        server(42, "eat", () -> L.t("Eat a senzu"), "minecraft:lime_candle", false, false, "base.eat");
        server(43, "breath", () -> L.t("Catch your breath"), "minecraft:potion", false, false, "evs.sleep_recovery");

        attack(64, "dragonfist", "Dragon Fist", "minecraft:dragon_head", new Stunt(Shape.DRAGON, "skp.dragon_fist", null, 5, 55,
                "sp_dragon_fist", "setupDragonFist", new Object[]{1f}, new int[]{16766720, 16747520, 16777215, 5}, 45));
        attack(65, "finalexplosion", "Final Explosion", "minecraft:tnt", ki(Shape.BURST, "ki.explosion", 50, "ki_explosion",
                "setupExplosionPlayer", 5f, 16775833, 16577898, 16777212));
        attack(66, "kamehameha", "Kamehameha", "minecraft:light_blue_dye", ki(Shape.WAVE, "ki.kameha", 50, "ki_wave",
                "setupKiHamePlayer", 1.2f, 0.6f, 30719));
        attack(67, "finalflash", "Final Flash", "minecraft:yellow_dye", ki(Shape.WAVE, "ki.finalflash", 50, "ki_wave",
                "setupFinalFlashPlayer", 1.2f, 0.7f, 16105504));
        attack(68, "galickgun", "Galick Gun", "minecraft:purple_dye", ki(Shape.WAVE, "ki.galick", 50, "ki_wave",
                "setupKiGalickGunPlayer", 1.2f, 0.6f, 7407293));
        attack(69, "masenko", "Masenko", "minecraft:glowstone_dust", ki(Shape.WAVE, "ki.masenko", 50, "ki_wave",
                "setupKiMasenkoPlayer", 1.2f, 0.4f, 16777215));
        attack(70, "makankosappo", "Makankosappo", "minecraft:spectral_arrow", ki(Shape.LASER, "ki.makkako", 50, "ki_laser",
                "setupKiMakkankosanpoPlayer", 2f, 9115599, 1f));
        attack(71, "spiritbomb", "Genki Dama", "minecraft:heart_of_the_sea", ki(Shape.BALL, "ki.large_ball", 60, "ki_blast",
                "setupKiGenkiPlayer", 0.5f, 16777215, 5f));
        attack(72, "bigbang", "Big Bang Attack", "minecraft:snowball", ki(Shape.BALL, "ki.bigbang", 40, "ki_blast",
                "setupKiBlastPlayer", 0.9f, 14942207, 14942207, 8952217, 1.8f));
        attack(73, "kienzan", "Kienzan", "minecraft:gold_ingot", ki(Shape.DISC, "ki.kienzan", 30, "ki_disc",
                "setupKiDiskPlayer", 1f, 16776061, 16771584, 16777215, 1.2f));
        attack(74, "soulpunisher", "Soul Punisher", "minecraft:amethyst_shard", ki(Shape.BALL, "ki.soul_punisher", 45, "ki_blast",
                "setupSoulPunisherPlayer", 0.5f, 16777215, 16777215, 2f));
        attack(75, "supergodfist", "Super God Fist", "minecraft:fire_charge", new Stunt(Shape.PUNCH, "skp.super_god_fist", null, 14, 26,
                null, null, null, new int[]{16106791, 16106791, 16777215, 3}, 14));
    }

    private static void once(int id, String key, Supplier<String> name, String icon) {
        ALL.add(new Emote(id, key, name, icon, false, false, null, null));
    }

    private static void loop(int id, String key, Supplier<String> name, String icon, boolean floor) {
        ALL.add(new Emote(id, key, name, icon, true, floor, null, null));
    }

    /** A pose of the server: its animation only, without its effects, so no TP and no ki. */
    private static void server(int id, String key, Supplier<String> name, String icon, boolean loop, boolean floor, String clip) {
        ALL.add(new Emote(id, key, name, icon, loop, floor, clip, null));
    }

    private static void attack(int id, String key, String name, String icon, Stunt stunt) {
        ALL.add(new Emote(id, key, () -> name, icon, false, true, null, stunt));
    }

    private static Stunt ki(Shape shape, String clip, double fire, String entity, String setup, Object... values) {
        return new Stunt(shape, clip + "_cast", clip + "_fire", 40, fire, entity, setup, values, null, 0);
    }

    public static List<Emote> all() {
        return ALL;
    }

    /** Null when this version does not know it. */
    static Emote of(int id) {
        for (Emote emote : ALL) if (emote.id() == id) return emote;
        return null;
    }

    /** By the name of the command, or as it is written in the menu. */
    static Emote of(String name) {
        String wanted = name.strip();
        for (Emote emote : ALL) if (emote.key().equalsIgnoreCase(wanted) || emote.name().get().equalsIgnoreCase(wanted)) return emote;
        return null;
    }

    /** Poses that can be held at rest, those standing up first. */
    private static final List<String> STANCES = List.of("crossed", "handsback", "pockets", "openarms", "beast", "fighter", "crane",
            "hilt", "tyrant", "angelic", "prayer", "think", "lean", "heropose", "champion", "floating", "ascend", "airnap", "kneel", "sit",
            "thinker", "lounge", "meditate");

    static List<Emote> stances() {
        return STANCES.stream().map(EmoteList::stance).toList();
    }

    /** Null when it is not a base pose. */
    static Emote stance(String key) {
        if (STANCES.contains(key)) for (Emote emote : ALL) if (emote.key().equals(key)) return emote;
        return null;
    }

    static Emote stance(int id) {
        Emote emote = id == 0 ? null : of(id);
        return emote != null && STANCES.contains(emote.key()) ? emote : null;
    }

    /** What the command accepts. */
    public static List<String> names() {
        return Stream.concat(Stream.of("stop"), ALL.stream().map(Emote::key)).toList();
    }
}
