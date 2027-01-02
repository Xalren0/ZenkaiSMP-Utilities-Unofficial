package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** The sounds the mod plays, and those the player can put in their place. Read from the modpack, never copied. */
public final class Sfx {
    private Sfx() {}

    /** Moments when the mod plays a sound. key: name kept in the settings. */
    public enum Slot {
        WHEEL("wheel", "dragonminez:ui_menu_switch", CLICK_ID),
        PICK("pick", CLICK_ID, CLICK_ID),
        CLICK("click", CLICK_ID, CLICK_ID),
        ALERT("alert", "zenkaismp:trofeu.legendary", "minecraft:ui.toast.challenge_complete"),
        MARKET("market", "minecraft:block.note_block.bell", "minecraft:block.note_block.bell"),
        MENTION("mention", "zenkaismp:social.receive", "minecraft:block.note_block.bell");

        final String key, original, spare;

        Slot(String key, String original, String spare) {
            this.key = key;
            this.original = original;
            this.spare = spare;
        }

        String label() {
            return switch (this) {
                case WHEEL -> L.t("Open or change wheel");
                case PICK -> L.t("Choose a command");
                case CLICK -> L.t("Menu clicks");
                case ALERT -> L.t("Fight alert");
                case MARKET -> L.t("Price alert");
                case MENTION -> L.t("Chat alert");
            };
        }
    }

    private static final String CLICK_ID = "minecraft:ui.button.click";
    /** Choice without a sound. */
    static final String NONE = "none";

    /** From the most discreet to the longest. */
    private static final List<String> SOUNDS = List.of(CLICK_ID, "dragonminez:ui_menu_switch", "zenkaismp:social.click",
            "zenkaismp:social.select", "zenkaismp:social.tab", "zenkaismp:social.open", "zenkaismp:social.popup",
            "zenkaismp:social.equip", "zenkaismp:social.star", "zenkaismp:social.receive", "zenkaismp:social.claim",
            "zenkaismp:dialogo.decide", "zenkaismp:dialogo.pageswitch", "zenkaismp:superdash_ready", "minecraft:block.note_block.bell",
            "minecraft:entity.player.levelup", "zenkaiextra:boss.chime", "zenkaiextra:comunidade.emblem_get",
            "zenkaiextra:comunidade.community_levelup", "zenkaismp:trofeu.bronze", "zenkaismp:trofeu.silver", "zenkaismp:trofeu.gold",
            "zenkaismp:trofeu.platinum", "zenkaismp:trofeu.legendary", "minecraft:ui.toast.challenge_complete");

    private static SoundInstance preview;

    public static String name(String id) {
        return switch (id) {
            case "" -> L.t("Original");
            case NONE -> L.t("Silent");
            case CLICK_ID -> L.t("Minecraft click");
            case "dragonminez:ui_menu_switch" -> L.t("Server wheel");
            case "zenkaismp:social.click" -> L.t("Soft click");
            case "zenkaismp:social.select" -> L.t("Selection");
            case "zenkaismp:social.tab" -> L.t("Tab");
            case "zenkaismp:social.open" -> L.t("Opening");
            case "zenkaismp:social.popup" -> "Pop";
            case "zenkaismp:social.equip" -> L.t("Equip");
            case "zenkaismp:social.star" -> L.t("Star");
            case "zenkaismp:social.receive" -> "Message";
            case "zenkaismp:social.claim" -> L.t("Reward");
            case "zenkaismp:dialogo.decide" -> L.t("Confirm");
            case "zenkaismp:dialogo.pageswitch" -> "Page";
            case "zenkaismp:superdash_ready" -> "Super dash";
            case "minecraft:block.note_block.bell" -> L.t("Bell");
            case "minecraft:entity.player.levelup" -> L.t("Minecraft level up");
            case "zenkaiextra:boss.chime" -> L.t("Chime");
            case "zenkaiextra:comunidade.emblem_get" -> L.t("Emblem");
            case "zenkaiextra:comunidade.community_levelup" -> L.t("Community level");
            case "zenkaismp:trofeu.bronze" -> L.t("Bronze trophy");
            case "zenkaismp:trofeu.silver" -> L.t("Silver trophy");
            case "zenkaismp:trofeu.gold" -> L.t("Gold trophy");
            case "zenkaismp:trofeu.platinum" -> L.t("Platinum trophy");
            case "zenkaismp:trofeu.legendary" -> L.t("Legendary trophy");
            default -> L.t("Minecraft challenge");
        };
    }

    public static boolean known(String id) {
        return NONE.equals(id) || SOUNDS.contains(id);
    }

    /** The choices to show: the original, silence, then the sounds the player's game has. */
    public static List<String> choices() {
        List<String> list = new ArrayList<>(List.of("", NONE));
        for (String id : SOUNDS) if (present(id)) list.add(id);
        return list;
    }

    private static boolean present(String id) {
        return Minecraft.getInstance().getSoundManager().getSoundEvent(new ResourceLocation(id)) != null;
    }

    public static String chosen(Slot slot) {
        return Settings.get().look.sounds.getOrDefault(slot.key, "");
    }

    public static void choose(Slot slot, String id) {
        if (id.isEmpty()) Settings.get().look.sounds.remove(slot.key);
        else Settings.get().look.sounds.put(slot.key, id);
    }

    private static SoundInstance start(Slot slot, String id) {
        double level = Settings.get().look.soundVolume;
        if (id.equals(NONE) || level <= 0) return null;
        // Chosen but missing sound (modpack changed): the original one.
        if (id.isEmpty() || !present(id)) id = present(slot.original) ? slot.original : slot.spare;
        // Same strength as the game click; the server sounds are already recorded at their level.
        float volume = id.equals(CLICK_ID) ? 0.25f : 1f;
        SoundInstance sound = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(new ResourceLocation(id)), 1f,
                (float) (volume * level));
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    public static void play(Slot slot) {
        start(slot, chosen(slot));
    }

    /** Preview: stops the previous one, so that long sounds do not mix. */
    public static void preview(Slot slot, String id) {
        quiet();
        preview = start(slot, id);
    }

    public static void quiet() {
        if (preview != null) Minecraft.getInstance().getSoundManager().stop(preview);
        preview = null;
    }

    /** Click of a mod button. */
    public static void click() {
        play(Slot.CLICK);
    }
}
