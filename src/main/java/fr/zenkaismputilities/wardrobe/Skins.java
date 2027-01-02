package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.mixin.PlayerPartsAccess;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Outfits to choose from: Champa, hidden Doom mask. Only the display changes, never the armour. The choice is read by the other players
 * of the mod in the "skin parts" of the game, which the server already passes on to everyone: bit 7, unused by the game, says that the
 * mod is speaking; bits 1 to 5 (jacket, sleeves, legs) are not visible under an armour and carry the outfit; bit 0 (game cape) off hides
 * the mask. Nothing is sent as long as nothing is chosen.
 */
public final class Skins {
    private Skins() {}

    static final int CHAMPA = 16;
    private static final int SPEAKS = 0x80, OUTFIT = 0x3E;
    private static final String TAG = "ZmpuSkin";
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
    /** Server armour left in low definition in its pack, redrawn in its HD style. */
    private static final Set<String> HD = Set.of("a13", "a14", "a17super", "a18cell", "a18kame", "a18tournament", "a20", "capsule_corp", "chaoz",
            "cooler_soldier", "dragon_clan", "evil_buu", 
            "fighter", "fzamasu_gi", "gero", "gilgamesh", "goku_gi_damaged", "gokuwhis", "great_saiyaman_2", "kefla", "kibito",
            "king_vegeta", "majin21", "mighty_majin", 
            "mystic", "raditz", "saiyaman_gi_damaged", "slug", "subaru_natsuki", "subaru_natsuki_arc6", "super_buu",
            "thragg", "vegeta_saiyan_armor_damaged", 
            "vegetagt", "vegetawhis", "vergil", "videl", "warrior_clan", "whis", "wonder_majin", "xeno_goku", "xeno_goku_patreon");
    /** Outfits of /skins left in 128 x 64: same sheets, eight times finer. */
    private static final Set<String> WORN_HD = Set.of("basickimono", "emperorkimono", "samuraikimono", "senseikimono", "samurai", "redsamurai",
            "richsamurai", "decoratesamurai",
            "japanwarrior", "halloween_candlelight_armor");
    private static final Map<String, String> WORN = new HashMap<>();
    private static final Map<EquipmentSlot, ItemStack> PIECES = new HashMap<>();
    private static int ticks, sent = -1;
    private static Object link;

    private static ResourceLocation id(String path) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, path);
    }

    // ------------------------------------------------------------------ the player's choice

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            sent = -1;
            return;
        }
        // Another lobby: the server just joined does not know the choice yet.
        if (link != mc.getConnection()) {
            link = mc.getConnection();
            sent = -1;
        }
        if (++ticks % 10 != 0 && !Looks.talking()) return;
        int parts = parts(plain(mc));
        // On the first pass, the game has just sent its own settings.
        if (sent < 0) sent = plain(mc);
        if (parts != sent) {
            sent = parts;
            mc.options.broadcastOptions();
        }
    }

    private static int plain(Minecraft mc) {
        int parts = 0;
        for (var part : PlayerModelPart.values()) if (mc.options.isModelPartEnabled(part))
            parts |= part.getMask();
        return parts;
    }

    /** The skin parts to send, with our choices. Without a choice: the game's, unchanged. */
    public static int parts(int plain) {
        Player me = Minecraft.getInstance().player;
        if (me == null) return plain;
        int outfit = chosen(me);
        // Chosen pieces also say Champa: their message goes first.
        boolean personal = Looks.personal();
        if (Looks.code() > 0 && (Looks.tellsBody() || armored(me))) outfit = Looks.code();
        boolean noMask = Settings.get().wardrobe.doomNoMask;
        if (outfit == 0 && !noMask && !personal) return plain;
        int parts = plain | SPEAKS | 1;
        if (noMask) parts &= ~1;
        if (outfit != 0) parts = parts & ~OUTFIT | outfit << 1;
        return parts;
    }

    private static int chosen(Player me) {
        return armored(me) && Settings.get().wardrobe.champaSkin ? CHAMPA : 0;
    }

    /** A whole outfit is set: it goes before the chosen pieces. */
    static boolean whole() {
        return Settings.get().wardrobe.champaSkin;
    }

    /** Without a chestplate or leggings, the bits of the outfit are the player's real skin settings. */
    static boolean armored(Player player) {
        return !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
    }

    private static int heard(Player player) {
        return player.getEntityData().get(PlayerPartsAccess.zenkaismp$parts()) & 0xFF;
    }

    /** Outfit code said by another player, 0: none. */
    public static int said(Player player) {
        int parts = heard(player);
        return (parts & SPEAKS) != 0 && armored(player) ? (parts & OUTFIT) >> 1 : 0;
    }

    /** This player has the mod and says something. */
    public static boolean speaks(Player player) {
        return (heard(player) & SPEAKS) != 0;
    }

    /** Code said by this player, even without armour: these are then their real skin settings, except during a message. */
    static int spoken(Player player) {
        int parts = heard(player);
        return (parts & SPEAKS) != 0 ? (parts & OUTFIT) >> 1 : 0;
    }

    private static int outfit(Player player) {
        if (player == Minecraft.getInstance().player) return chosen(player);
        return said(player);
    }

    // ------------------------------------------------------------------ the drawing

    /** Piece to draw in place of the worn armour. shown: cosmetic armour, or null. */
    public static ItemStack piece(Player player, EquipmentSlot slot, ItemStack shown) {
        player = MenuTwin.real(player);
        if (slot.isArmor() && Preview.dressed(player) && Preview.armor(slot) != null) return Preview.armor(slot);
        if (player == null || !slot.isArmor()) return shown;
        if (player == Minecraft.getInstance().player) MINE[slot.getIndex()] = shown;
        int outfit = outfit(player);
        if (armored(player)) {
            ItemStack look = Looks.shown(player, slot, outfit);
            if (look != null) return look;
        }
        if (slot == EquipmentSlot.HEAD) return shown;
        if (outfit != CHAMPA && !(armored(player) && Traits.any(player, Traits.CHAMPA))) return shown;
        ItemStack worn = shown != null ? shown : player.getItemBySlot(slot);
        return !worn.isEmpty() && worn.getItem() == beerus(slot) ? champa(slot, shown) : shown;
    }

    /** Cosmetic armour shown on the player, per slot. */
    private static final ItemStack[] MINE = new ItemStack[4];

    /** True when the player wears this Beerus piece, or shows it as cosmetic armour. */
    static boolean overBeerus(Player me, EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD) return false;
        ItemStack shown = MINE[slot.getIndex()];
        ItemStack worn = shown != null && !shown.isEmpty() ? shown : me.getItemBySlot(slot);
        return !worn.isEmpty() && worn.getItem() == beerus(slot);
    }

    /** Champa for the preview: feet, legs, chest; no head. */
    static ItemStack[] champa() {
        return new ItemStack[]{champa(EquipmentSlot.FEET, ItemStack.EMPTY), champa(EquipmentSlot.LEGS, ItemStack.EMPTY),
                champa(EquipmentSlot.CHEST, ItemStack.EMPTY), ItemStack.EMPTY};
    }

    private static Item beerus(EquipmentSlot slot) {
        String piece = slot == EquipmentSlot.CHEST ? "chestplate" : slot == EquipmentSlot.LEGS ? "leggings" : "boots";
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation("dragonminez", "beerus_armor_" + piece));
    }

    private static ItemStack champa(EquipmentSlot slot, ItemStack otherwise) {
        ItemStack made = PIECES.computeIfAbsent(slot, key -> {
            Item item = beerus(slot);
            if (item == null) return ItemStack.EMPTY;
            ItemStack stack = new ItemStack(item);
            stack.getOrCreateTag().putString(TAG, "champa");
            return stack;
        });
        return made.isEmpty() ? otherwise : made;
    }

    /** Texture of a DragonMineZ armour, or null to keep its own. */
    public static ResourceLocation texture(String item, EquipmentSlot slot, ItemStack stack) {
        String skin = stack != null && stack.hasTag() ? stack.getTag().getString(TAG) : "";
        if (skin.isEmpty()) {
            if (!"beerus".equals(item) || !Settings.get().wardrobe.armorsHd) return null;
            skin = "beerus";
        }
        return ours(skin, slot);
    }

    /** Shorter collar for a torso made of two cubes (BigBody). Images that are not ours stay as is. */
    static ResourceLocation big(ResourceLocation texture) {
        if (!texture.getNamespace().equals(ZenkaiSMPUtilities.ID)) return texture;
        return texture.getPath().contains("/champa_") ? ours("champa_big", EquipmentSlot.CHEST) : ours("beerus_big", EquipmentSlot.CHEST);
    }

    /** HD version of the texture chosen by DragonMineZ (damaged or not), or null. */
    public static ResourceLocation sharper(ResourceLocation chosen, EquipmentSlot slot) {
        if (chosen == null || !Settings.get().wardrobe.armorsHd) return null;
        String path = chosen.getPath();
        int from = path.lastIndexOf('/') + 1, to = path.lastIndexOf("_layer");
        if (to <= from) return null;
        String name = path.substring(from, to);
        return HD.contains(name) ? ours(name, slot) : null;
    }

    /** HD version of the texture of a /skins outfit (kimonos, samurai, candles), or null. */
    public static String sharperSkin(String chosen) {
        if (chosen == null || !Settings.get().wardrobe.armorsHd) return null;
        String ours = WORN.computeIfAbsent(chosen, path -> {
            String file = path.substring(path.lastIndexOf('/') + 1);
            int to = file.lastIndexOf("_layer_");
            return to > 0 && WORN_HD.contains(file.substring(0, to)) ? ZenkaiSMPUtilities.ID + ":textures/armor/skins/" + file : "";
        });
        return ours.isEmpty() ? null : ours;
    }

    private static ResourceLocation ours(String skin, EquipmentSlot slot) {
        return TEXTURES.computeIfAbsent(skin + (slot == EquipmentSlot.LEGS ? "_layer2" : "_layer1"),
                name -> id("textures/armor/" + name + ".png"));
    }

    /** This player hides their Doom mask. */
    static boolean noMask(Player player) {
        if (player == Minecraft.getInstance().player) return Settings.get().wardrobe.doomNoMask;
        return (heard(player) & (SPEAKS | 1)) == SPEAKS;
    }
}
