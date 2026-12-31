package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Tenue essayée : armure, accessoires, halo, cape, aura et arme montrés sur ton personnage, à ton écran seulement.
 * Elle n'existe que pendant le dessin de la garde-robe, et en mode photo si on l'y active. Rien n'est envoyé au serveur.
 */
public final class Preview {
    private Preview() {}

    /** Emplacements de PresetLogic.WORN ; un emplacement absent garde ce qui est vraiment porté. */
    static final Map<String, String> LOOK = new HashMap<>();
    /** Pièces dans l'ordre de EquipmentSlot.getIndex() : pieds, jambes, torse, tête. null : la vraie armure. */
    private static ItemStack[] armor;
    private static ItemStack weapon = ItemStack.EMPTY;
    /** Identifiants des cartes choisies, pour les marquer dans la garde-robe. */
    static String armorId = "", weaponId = "";
    /** Capuche de la cape de Doom : elle passe avant l'accessoire de tête, comme chez ZenkaiExtra. */
    private static String capeHood;

    private static boolean drawing, world;
    private static int heldSlot = -1;
    private static ItemStack held;

    static void begin() {
        capeHood = Wardrobe.hood(LOOK.get(PresetLogic.CAPE));
        drawing = true;
    }

    static void end() {
        drawing = false;
    }

    /** Portée dans le monde, tant que le mode photo est ouvert. */
    static boolean inWorld() {
        return world;
    }

    static void inWorld(boolean on) {
        world = on;
        capeHood = Wardrobe.hood(LOOK.get(PresetLogic.CAPE));
    }

    static boolean empty() {
        return LOOK.isEmpty() && armor == null && weapon.isEmpty();
    }

    static void clear() {
        LOOK.clear();
        wear("", null);
        hold("", ItemStack.EMPTY);
        capeHood = null;
    }

    static void wear(String id, ItemStack[] pieces) {
        armorId = id;
        armor = pieces;
        java.util.Arrays.fill(PARTS, "");
    }

    /** Tenue essayée pour chaque pièce, vide : aucune. */
    static final String[] PARTS = {"", "", "", ""};

    /** Une seule pièce : le reste garde l'essai en cours, ou l'armure portée. */
    static void part(int part, String id, ItemStack piece) {
        armorId = "";
        PARTS[part] = id;
        ItemStack[] pieces = armor == null ? new ItemStack[LookLogic.PARTS] : armor.clone();
        pieces[part] = id.isEmpty() ? null : piece;
        armor = java.util.Arrays.stream(pieces).allMatch(java.util.Objects::isNull) ? null : pieces;
    }

    static void hold(String id, ItemStack stack) {
        weaponId = id;
        weapon = stack;
    }

    /** Vrai si cet objet n'est en main que pour l'aperçu. */
    static boolean holds(ItemStack stack) {
        return !weapon.isEmpty() && stack == weapon;
    }

    // ------------------------------------------------------------------ lu pendant le dessin

    private static boolean on(Player player) {
        return (drawing || world && PhotoMode.active()) && player != null && player == Minecraft.getInstance().player;
    }

    /** Ce que ce joueur doit montrer à cet emplacement ; null : ne rien changer, vide : rien. */
    public static String shown(Player player, String slot) {
        if (!on(player)) return null;
        if (capeHood != null && PresetLogic.HEAD.equals(slot)) return capeHood;
        return LOOK.get(slot);
    }

    /** Vrai si la pièce d'armure vient de l'essai ; elle peut être vide. */
    static boolean dressed(Player player) {
        return armor != null && on(player);
    }

    static ItemStack armor(EquipmentSlot slot) {
        return armor[slot.getIndex()];
    }

    /** Style 3D de l'aura essayée ; null : ne rien changer, vide : pas en 3D. */
    public static String aura3D(Player player) {
        String aura = shown(player, PresetLogic.AURA);
        return aura == null ? null : aura.startsWith(PresetLogic.FREE_3D) ? aura.substring(PresetLogic.FREE_3D.length()) : Wardrobe.cosmetic3D(aura);
    }

    /** L'arme n'est en main que le temps du dessin : la vraie revient aussitôt. */
    public static void take(Entity entity) {
        if (weapon.isEmpty() || !(entity instanceof Player player) || !on(player)) return;
        giveBack();
        Inventory inventory = player.getInventory();
        heldSlot = inventory.selected;
        held = inventory.items.get(heldSlot);
        inventory.items.set(heldSlot, weapon);
    }

    /** Appelé aussi avant chaque image, au cas où un dessin se serait arrêté en route. */
    public static void giveBack() {
        if (held == null) return;
        Player player = Minecraft.getInstance().player;
        // Si le serveur a rempli la case entre-temps, son objet reste.
        if (player != null && player.getInventory().items.get(heldSlot) == weapon) player.getInventory().items.set(heldSlot, held);
        held = null;
    }
}
