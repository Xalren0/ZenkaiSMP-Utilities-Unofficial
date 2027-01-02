package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.camera.PhotoMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Previewed outfit: armour, accessories, halo, cape, aura and weapon shown on the player's character, on their screen only. It only
 * exists while the wardrobe is drawn, and in photo mode when turned on there. Nothing is sent to the server.
 */
public final class Preview {
    private Preview() {}

    /** Slots of PresetLogic.WORN; a missing slot keeps what is really worn. */
    public static final Map<String, String> LOOK = new HashMap<>();
    /** Pieces in the order of EquipmentSlot.getIndex(): feet, legs, chest, head. null: the real armour. */
    private static ItemStack[] armor;
    private static ItemStack weapon = ItemStack.EMPTY;
    /** Identifiers of the chosen cards, to mark them in the wardrobe. */
    private static String armorId = "", weaponId = "";
    /** Hood of the Doom cape: it goes before the head accessory, as in ZenkaiExtra. */
    private static String capeHood;

    private static boolean drawing, world;
    private static int heldSlot = -1;
    private static ItemStack held;

    public static void begin() {
        capeHood = WardrobeApi.hood(cape());
        drawing = true;
    }

    public static void end() {
        drawing = false;
    }

    /** The character of a menu is being drawn. */
    public static boolean drawing() {
        return drawing;
    }

    /** Worn in the world, as long as photo mode is open. */
    public static boolean inWorld() {
        return world;
    }

    public static void inWorld(boolean on) {
        world = on;
        capeHood = WardrobeApi.hood(cape());
    }

    /** Cape shown with the preview: the one tried, or the one worn. */
    private static String cape() {
        String tried = LOOK.get(PresetLogic.CAPE);
        return tried == null ? WardrobeApi.cape() : tried;
    }

    public static boolean empty() {
        return LOOK.isEmpty() && armor == null && weapon.isEmpty();
    }

    public static void clear() {
        LOOK.clear();
        wear("", null);
        hold("", ItemStack.EMPTY);
        capeHood = null;
    }

    /** Outfit of a preset, ready to be drawn on many frames. */
    public static final class Costume {
        private final Map<String, String> look = new HashMap<>();
        private ItemStack[] armor;
        private ItemStack weapon = ItemStack.EMPTY;

        public Costume(Map<String, String> slots) {
            for (String slot : PresetLogic.WORN)
                if (slots.containsKey(slot) && !slot.equals(PresetLogic.WEAPON)) look.put(slot, slots.get(slot));
            for (int i = 0; i < LookLogic.PARTS; i++) {
                String id = slots.getOrDefault(LookLogic.slot(i), "");
                if (!Looks.has(id, i)) continue;
                if (armor == null) armor = new ItemStack[LookLogic.PARTS];
                armor[i] = Looks.piece(id, i);
            }
            weapon = WardrobeList.weapon(slots.getOrDefault(PresetLogic.WEAPON, ""));
        }

        private Costume() {}

        /** Nothing at all: to see the body, the face and the hair. */
        public static Costume bare() {
            Costume bare = new Costume();
            for (String slot : PresetLogic.WORN) if (!slot.equals(PresetLogic.WEAPON)) bare.look.put(slot, "");
            bare.armor = new ItemStack[LookLogic.PARTS];
            Arrays.fill(bare.armor, ItemStack.EMPTY);
            return bare;
        }

        public String aura() {
            return look.getOrDefault(PresetLogic.AURA, "");
        }
    }

    /** The costume is previewed until another one, or until clear. */
    public static void put(Costume costume) {
        clear();
        if (costume == null) return;
        LOOK.putAll(costume.look);
        armor = costume.armor;
        weapon = costume.weapon;
    }

    static void wear(String id, ItemStack[] pieces) {
        armorId = id;
        armor = pieces;
        Arrays.fill(PARTS, "");
    }

    /** Previewed outfit for each piece, empty: none. */
    static final String[] PARTS = {"", "", "", ""};

    /** A single piece: the rest keeps the current preview, or the worn armour. */
    static void part(int part, String id, ItemStack piece) {
        armorId = "";
        PARTS[part] = id;
        ItemStack[] pieces = armor == null ? new ItemStack[LookLogic.PARTS] : armor.clone();
        pieces[part] = id.isEmpty() ? null : piece;
        armor = Arrays.stream(pieces).allMatch(Objects::isNull) ? null : pieces;
    }

    static void hold(String id, ItemStack stack) {
        weaponId = id;
        weapon = stack;
    }

    /** True when this item is only in hand for the preview. */
    static boolean holds(ItemStack stack) {
        return !weapon.isEmpty() && stack == weapon;
    }

    // ------------------------------------------------------------------ read while drawing

    private static boolean on(Player player) {
        return (drawing || world && PhotoMode.active()) && player != null && player == Minecraft.getInstance().player;
    }

    /** What this player must show in this slot; null: change nothing, empty: nothing. */
    public static String shown(Player player, String slot) {
        if (!on(player)) return null;
        if (capeHood != null && PresetLogic.HEAD.equals(slot)) return capeHood;
        return LOOK.get(slot);
    }

    /** Head accessory being tried, even under the hood of a Doom cape; null: the one really worn. */
    public static String hat(Player player) {
        return on(player) ? LOOK.get(PresetLogic.HEAD) : null;
    }

    /** True when the armour piece comes from the preview; it may be empty. */
    static boolean dressed(Player player) {
        return armor != null && on(player);
    }

    static ItemStack armor(EquipmentSlot slot) {
        return armor[slot.getIndex()];
    }

    /** 3D style of the previewed aura; null: change nothing, empty: not in 3D. */
    public static String aura3D(Player player) {
        String aura = shown(player, PresetLogic.AURA);
        return aura == null ? null : aura.startsWith(PresetLogic.FREE_3D) ? aura.substring(PresetLogic.FREE_3D.length())
                : WardrobeApi.cosmetic3D(aura);
    }

    /** The weapon is only in hand while drawing: the real one comes back at once. */
    public static void take(Entity entity) {
        if (weapon.isEmpty() || !(entity instanceof Player player) || !on(player)) return;
        giveBack();
        Inventory inventory = player.getInventory();
        heldSlot = inventory.selected;
        held = inventory.items.get(heldSlot);
        inventory.items.set(heldSlot, weapon);
    }

    /** Also called before each frame, in case a drawing stopped halfway. */
    public static void giveBack() {
        if (held == null) return;
        Player player = Minecraft.getInstance().player;
        // If the server filled the slot meanwhile, its item stays.
        if (player != null && player.getInventory().items.get(heldSlot) == weapon) player.getInventory().items.set(heldSlot, held);
        held = null;
    }

    static String armorId() {
        return armorId;
    }

    static String weaponId() {
        return weaponId;
    }
}
