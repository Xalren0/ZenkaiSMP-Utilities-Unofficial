package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.ArrayList;
import java.util.List;

/** Les sons que joue le mod, et ceux que le joueur peut mettre à la place. Lus dans le modpack, jamais copiés. */
final class Sfx {
    private Sfx() {}

    /** Moments où le mod joue un son. key : nom gardé dans les réglages. */
    enum Slot {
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
                case WHEEL -> L.t("Open or change wheel", "Ouvrir ou changer de roue");
                case PICK -> L.t("Choose a command", "Choisir une commande");
                case CLICK -> L.t("Menu clicks", "Clics des menus");
                case ALERT -> L.t("Fight alert", "Alerte de combat");
                case MARKET -> L.t("Price alert", "Alerte de prix");
                case MENTION -> L.t("Chat alert", "Alerte du chat");
            };
        }
    }

    private static final String CLICK_ID = "minecraft:ui.button.click";
    /** Choix sans son. */
    static final String NONE = "none";

    /** Du plus discret au plus long. */
    private static final List<String> SOUNDS = List.of(CLICK_ID, "dragonminez:ui_menu_switch", "zenkaismp:social.click",
            "zenkaismp:social.select", "zenkaismp:social.tab", "zenkaismp:social.open", "zenkaismp:social.popup",
            "zenkaismp:social.equip", "zenkaismp:social.star", "zenkaismp:social.receive", "zenkaismp:social.claim",
            "zenkaismp:dialogo.decide", "zenkaismp:dialogo.pageswitch", "zenkaismp:superdash_ready", "minecraft:block.note_block.bell",
            "minecraft:entity.player.levelup", "zenkaiextra:boss.chime", "zenkaiextra:comunidade.emblem_get",
            "zenkaiextra:comunidade.community_levelup", "zenkaismp:trofeu.bronze", "zenkaismp:trofeu.silver", "zenkaismp:trofeu.gold",
            "zenkaismp:trofeu.platinum", "zenkaismp:trofeu.legendary", "minecraft:ui.toast.challenge_complete");

    private static SoundInstance preview;

    static String name(String id) {
        return switch (id) {
            case "" -> L.t("Original", "D'origine");
            case NONE -> L.t("Silent", "Aucun son");
            case CLICK_ID -> L.t("Minecraft click", "Clic de Minecraft");
            case "dragonminez:ui_menu_switch" -> L.t("Server wheel", "Roue du serveur");
            case "zenkaismp:social.click" -> L.t("Soft click", "Clic doux");
            case "zenkaismp:social.select" -> L.t("Selection", "Sélection");
            case "zenkaismp:social.tab" -> L.t("Tab", "Onglet");
            case "zenkaismp:social.open" -> L.t("Opening", "Ouverture");
            case "zenkaismp:social.popup" -> "Pop";
            case "zenkaismp:social.equip" -> L.t("Equip", "Équiper");
            case "zenkaismp:social.star" -> L.t("Star", "Étoile");
            case "zenkaismp:social.receive" -> "Message";
            case "zenkaismp:social.claim" -> L.t("Reward", "Récompense");
            case "zenkaismp:dialogo.decide" -> L.t("Confirm", "Valider");
            case "zenkaismp:dialogo.pageswitch" -> "Page";
            case "zenkaismp:superdash_ready" -> "Super dash";
            case "minecraft:block.note_block.bell" -> L.t("Bell", "Cloche");
            case "minecraft:entity.player.levelup" -> L.t("Minecraft level up", "Niveau Minecraft");
            case "zenkaiextra:boss.chime" -> L.t("Chime", "Carillon");
            case "zenkaiextra:comunidade.emblem_get" -> L.t("Emblem", "Emblème");
            case "zenkaiextra:comunidade.community_levelup" -> L.t("Community level", "Niveau de communauté");
            case "zenkaismp:trofeu.bronze" -> L.t("Bronze trophy", "Trophée bronze");
            case "zenkaismp:trofeu.silver" -> L.t("Silver trophy", "Trophée argent");
            case "zenkaismp:trofeu.gold" -> L.t("Gold trophy", "Trophée or");
            case "zenkaismp:trofeu.platinum" -> L.t("Platinum trophy", "Trophée platine");
            case "zenkaismp:trofeu.legendary" -> L.t("Legendary trophy", "Trophée Legendary");
            default -> L.t("Minecraft challenge", "Défi Minecraft");
        };
    }

    static boolean known(String id) {
        return NONE.equals(id) || SOUNDS.contains(id);
    }

    /** Les choix à montrer : l'original, le silence, puis les sons que le jeu du joueur possède. */
    static List<String> choices() {
        List<String> list = new ArrayList<>(List.of("", NONE));
        for (String id : SOUNDS) if (present(id)) list.add(id);
        return list;
    }

    private static boolean present(String id) {
        return Minecraft.getInstance().getSoundManager().getSoundEvent(new ResourceLocation(id)) != null;
    }

    static String chosen(Slot slot) {
        return Settings.get().sounds.getOrDefault(slot.key, "");
    }

    static void choose(Slot slot, String id) {
        if (id.isEmpty()) Settings.get().sounds.remove(slot.key);
        else Settings.get().sounds.put(slot.key, id);
    }

    private static SoundInstance start(Slot slot, String id) {
        double level = Settings.get().soundVolume;
        if (id.equals(NONE) || level <= 0) return null;
        // Son choisi mais absent (modpack changé) : celui d'origine.
        if (id.isEmpty() || !present(id)) id = present(slot.original) ? slot.original : slot.spare;
        // Même force que le clic du jeu ; les sons du serveur sont déjà enregistrés à leur niveau.
        float volume = id.equals(CLICK_ID) ? 0.25f : 1f;
        SoundInstance sound = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(new ResourceLocation(id)), 1f, (float) (volume * level));
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    static void play(Slot slot) {
        start(slot, chosen(slot));
    }

    /** Écoute : coupe la précédente, pour que les sons longs ne se mélangent pas. */
    static void preview(Slot slot, String id) {
        quiet();
        preview = start(slot, id);
    }

    static void quiet() {
        if (preview != null) Minecraft.getInstance().getSoundManager().stop(preview);
        preview = null;
    }

    /** Clic d'un bouton du mod. */
    static void click() {
        play(Slot.CLICK);
    }
}
