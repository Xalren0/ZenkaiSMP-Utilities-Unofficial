package fr.zenkaismputilities;

import fr.zenkaismputilities.mixin.PlayerPartsAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Tenues au choix : Champa, masque de Doom caché. Seul l'affichage change, jamais l'armure.
 * Le choix est lu par les autres joueurs du mod dans les « parties de skin » du jeu, que le serveur transmet déjà à tous :
 * le bit 7, inutilisé par le jeu, dit que le mod parle ; les bits 1 à 5 (veste, manches, jambes) ne se voient pas sous une
 * armure et portent la tenue ; le bit 0 (cape du jeu) éteint cache le masque. Rien n'est envoyé tant que rien n'est choisi.
 */
public final class Skins {
    private Skins() {}

    static final int CHAMPA = 16;
    private static final int SPEAKS = 0x80, OUTFIT = 0x3E;
    private static final String TAG = "ZmpuSkin";
    private static final ResourceLocation HOOD = id("item/doom_hood"), QUARTZ_HOOD = id("item/doom_quartz_hood");
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
    /** Armures du serveur restées en basse définition dans son pack, redessinées dans son style HD. */
    private static final Set<String> HD = Set.of("a13", "a14", "a17super", "a18cell", "a18kame", "a18tournament", "a20", "capsule_corp", "chaoz", "cooler_soldier", "dragon_clan", "evil_buu", 
            "fighter", "fzamasu_gi", "gero", "gilgamesh", "goku_gi_damaged", "gokuwhis", "great_saiyaman_2", "kefla", "kibito", "king_vegeta", "majin21", "mighty_majin", 
            "mystic", "raditz", "saiyaman_gi_damaged", "slug", "subaru_natsuki", "subaru_natsuki_arc6", "super_buu", "thragg", "vegeta_saiyan_armor_damaged", 
            "vegetagt", "vegetawhis", "vergil", "videl", "warrior_clan", "whis", "wonder_majin", "xeno_goku", "xeno_goku_patreon");
    /** Tenues de /skins restées en 128 x 64 : mêmes feuilles, huit fois plus fines. */
    private static final Set<String> WORN_HD = Set.of("basickimono", "emperorkimono", "samuraikimono", "senseikimono", "samurai", "redsamurai", "richsamurai", "decoratesamurai",
            "japanwarrior", "halloween_candlelight_armor");
    private static final Map<String, String> WORN = new HashMap<>();
    private static final Map<Integer, ItemStack> PIECES = new HashMap<>();
    private static int ticks, sent = -1;
    private static Object link;

    private static ResourceLocation id(String path) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, path);
    }

    static void onModels(ModelEvent.RegisterAdditional event) {
        event.register(HOOD);
        event.register(QUARTZ_HOOD);
        event.register(CROWN);
        event.register(KANABO);
    }

    // ------------------------------------------------------------------ le choix du joueur

    static void tick(Minecraft mc) {
        if (mc.player == null) {
            sent = -1;
            return;
        }
        // Autre lobby : le serveur d'arrivée ne connaît pas encore le choix.
        if (link != mc.getConnection()) {
            link = mc.getConnection();
            sent = -1;
        }
        if (++ticks % 10 != 0 && !Looks.talking()) return;
        if (ticks % 40 == 0 && OutfitPack.ADDED != null) OutfitPack.ADDED.tick();
        int parts = parts(plain(mc));
        // Au premier passage, le jeu vient d'envoyer ses propres réglages.
        if (sent < 0) sent = plain(mc);
        if (parts != sent) {
            sent = parts;
            mc.options.broadcastOptions();
        }
    }

    private static int plain(Minecraft mc) {
        int parts = 0;
        for (var part : net.minecraft.world.entity.player.PlayerModelPart.values()) if (mc.options.isModelPartEnabled(part)) parts |= part.getMask();
        return parts;
    }

    /** Les parties de skin à envoyer, avec nos choix. Sans choix : celles du jeu, inchangées. */
    public static int parts(int plain) {
        Player me = Minecraft.getInstance().player;
        if (me == null) return plain;
        int outfit = chosen(me);
        // Les pièces choisies disent aussi Champa : leur message passe avant.
        boolean limbs = Limbs.mine() != 0;
        if (Looks.code() > 0 && (Looks.tellsLimbs() || !OutfitPack.known(outfit) && armored(me))) outfit = Looks.code();
        boolean noMask = Settings.get().doomNoMask;
        if (outfit == 0 && !noMask && !limbs) return plain;
        int parts = plain | SPEAKS | 1;
        if (noMask) parts &= ~1;
        if (outfit != 0) parts = parts & ~OUTFIT | outfit << 1;
        return parts;
    }

    private static int chosen(Player me) {
        Settings s = Settings.get();
        if (!armored(me)) return 0;
        int added = OutfitPack.worn();
        if (added > 0) return added;
        return s.champaSkin ? CHAMPA : 0;
    }

    /** Une tenue entière est réglée : elle passe avant les pièces choisies. */
    static boolean whole() {
        return Settings.get().champaSkin || OutfitPack.ADDED != null && OutfitPack.known(chosen(Minecraft.getInstance().player));
    }

    /** Sans plastron ni jambières, les bits de la tenue sont les vrais réglages de skin du joueur. */
    static boolean armored(Player player) {
        return !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
    }

    private static int heard(Player player) {
        return player.getEntityData().get(PlayerPartsAccess.zenkaismp$parts()) & 0xFF;
    }

    /** Code de tenue dit par un autre joueur, 0 : aucun. */
    static int said(Player player) {
        int parts = heard(player);
        return (parts & SPEAKS) != 0 && armored(player) ? (parts & OUTFIT) >> 1 : 0;
    }

    /** Ce joueur a le mod et dit quelque chose. */
    static boolean speaks(Player player) {
        return (heard(player) & SPEAKS) != 0;
    }

    /** Code dit par ce joueur, même sans armure : ce sont alors ses vrais réglages de skin, sauf pendant un message. */
    static int spoken(Player player) {
        int parts = heard(player);
        return (parts & SPEAKS) != 0 ? (parts & OUTFIT) >> 1 : 0;
    }

    private static int outfit(Player player) {
        if (player == Minecraft.getInstance().player) return chosen(player);
        return said(player);
    }

    // ------------------------------------------------------------------ le dessin

    /** Pièce à dessiner à la place de l'armure portée. shown : armure cosmétique, ou null. */
    public static ItemStack piece(Player player, EquipmentSlot slot, ItemStack shown) {
        player = MenuTwin.real(player);
        if (slot.isArmor() && Preview.dressed(player) && Preview.armor(slot) != null) return Preview.armor(slot);
        if (player == null || !slot.isArmor()) return shown;
        if (player == Minecraft.getInstance().player) MINE[slot.getIndex()] = shown;
        int outfit = outfit(player);
        if (!OutfitPack.known(outfit) && armored(player)) {
            ItemStack look = Looks.shown(player, slot, outfit);
            if (look != null) return look;
        }
        if (slot == EquipmentSlot.HEAD) return shown;
        if (OutfitPack.known(outfit)) return fake(outfit, slot, shown);
        if (outfit != CHAMPA) return shown;
        ItemStack worn = shown != null ? shown : player.getItemBySlot(slot);
        return !worn.isEmpty() && worn.getItem() == beerus(slot) ? fake(CHAMPA, slot, shown) : shown;
    }

    /** Armure cosmétique montrée sur moi, par emplacement. */
    private static final ItemStack[] MINE = new ItemStack[4];

    /** Vrai si je porte cette pièce de Beerus, ou si je la montre en armure cosmétique. */
    static boolean overBeerus(Player me, EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD) return false;
        ItemStack shown = MINE[slot.getIndex()];
        ItemStack worn = shown != null && !shown.isEmpty() ? shown : me.getItemBySlot(slot);
        return !worn.isEmpty() && worn.getItem() == beerus(slot);
    }

    /** Tenue entière pour l'aperçu : pieds, jambes, torse ; pas de tête. */
    static ItemStack[] pieces(int outfit) {
        return new ItemStack[]{fake(outfit, EquipmentSlot.FEET, ItemStack.EMPTY), fake(outfit, EquipmentSlot.LEGS, ItemStack.EMPTY),
                fake(outfit, EquipmentSlot.CHEST, ItemStack.EMPTY), ItemStack.EMPTY};
    }

    private static Item beerus(EquipmentSlot slot) {
        String piece = slot == EquipmentSlot.CHEST ? "chestplate" : slot == EquipmentSlot.LEGS ? "leggings" : "boots";
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation("dragonminez", "beerus_armor_" + piece));
    }

    private static ItemStack fake(int outfit, EquipmentSlot slot, ItemStack otherwise) {
        ItemStack made = PIECES.computeIfAbsent(outfit * 8 + slot.getIndex(), key -> {
            Item item = beerus(slot);
            if (item == null) return ItemStack.EMPTY;
            ItemStack stack = new ItemStack(item);
            stack.getOrCreateTag().putString(TAG, outfit == CHAMPA ? "champa" : OutfitPack.ADDED.key() + outfit);
            return stack;
        });
        return made.isEmpty() ? otherwise : made;
    }

    /** Texture d'une armure de DragonMineZ, ou null pour garder la sienne. */
    public static ResourceLocation texture(String item, EquipmentSlot slot, ItemStack stack) {
        String skin = stack != null && stack.hasTag() ? stack.getTag().getString(TAG) : "";
        if (skin.isEmpty()) {
            if (!"beerus".equals(item) || !Settings.get().beerusHd) return null;
            skin = "beerus";
        }
        return ours(skin, slot);
    }

    /** Collier plus court pour un torse en deux cubes (BigBody). Les images qui ne sont pas à nous restent telles quelles. */
    static ResourceLocation big(ResourceLocation texture) {
        if (!texture.getNamespace().equals(ZenkaiSMPUtilities.ID)) return texture;
        return texture.getPath().contains("/champa_") ? ours("champa_big", EquipmentSlot.CHEST) : ours("beerus_big", EquipmentSlot.CHEST);
    }

    /** Version HD de la texture choisie par DragonMineZ (abîmée ou non), ou null. */
    public static ResourceLocation sharper(ResourceLocation chosen, EquipmentSlot slot) {
        if (chosen == null || !Settings.get().armorsHd) return null;
        String path = chosen.getPath();
        int from = path.lastIndexOf('/') + 1, to = path.lastIndexOf("_layer");
        if (to <= from) return null;
        String name = path.substring(from, to);
        return HD.contains(name) ? ours(name, slot) : null;
    }

    /** Version HD de la texture d'une tenue de /skins (kimonos, samouraïs, bougies), ou null. */
    public static String sharperSkin(String chosen) {
        if (chosen == null || !Settings.get().armorsHd) return null;
        String ours = WORN.computeIfAbsent(chosen, path -> {
            String file = path.substring(path.lastIndexOf('/') + 1);
            int to = file.lastIndexOf("_layer_");
            return to > 0 && WORN_HD.contains(file.substring(0, to)) ? ZenkaiSMPUtilities.ID + ":textures/armor/skins/" + file : "";
        });
        return ours.isEmpty() ? null : ours;
    }

    private static ResourceLocation ours(String skin, EquipmentSlot slot) {
        return TEXTURES.computeIfAbsent(skin + (slot == EquipmentSlot.LEGS ? "_layer2" : "_layer1"), name -> id("textures/armor/" + name + ".png"));
    }

    /** Couronne ou kanabo redessinés, à la place du modèle du serveur ; sinon null. */
    public static BakedModel finer(ItemStack stack, BakedModel chosen) {
        if (!stack.hasTag() || !Settings.get().armorsHd) return null;
        int cmd = stack.getTag().getInt("CustomModelData");
        if (cmd != CROWN_CMD && cmd != KANABO_CMD) return null;
        // Le même numéro peut servir à un autre objet : l'image du modèle dit lequel c'est.
        String shown = chosen.getParticleIcon().contents().name().getPath();
        if (!shown.endsWith(cmd == CROWN_CMD ? "/dark_king_crown" : "/thunder_breaker_kanabo")) return null;
        var models = Minecraft.getInstance().getModelManager();
        BakedModel model = models.getModel(cmd == CROWN_CMD ? CROWN : KANABO);
        return model == models.getMissingModel() ? null : model;
    }

    /** Capuche seule, si ce joueur cache son masque de Doom ; sinon null. */
    public static BakedModel hood(Player player, ItemStack hat) {
        player = MenuTwin.real(player);
        int cmd = hat.hasTag() ? hat.getTag().getInt("CustomModelData") : 0;
        boolean quartz = cmd == QUARTZ_CMD;
        if (cmd != DOOM_CMD && !quartz) return null;
        if (player == Minecraft.getInstance().player) {
            if (!Settings.get().doomNoMask) return null;
        } else if ((heard(player) & (SPEAKS | 1)) != SPEAKS) return null;
        var models = Minecraft.getInstance().getModelManager();
        BakedModel model = models.getModel(quartz ? QUARTZ_HOOD : HOOD);
        return model == models.getMissingModel() ? null : model;
    }

    private static final ResourceLocation CROWN = id("item/dark_king_crown"), KANABO = id("item/thunder_kanabo");
    private static final int CROWN_CMD = 731252, KANABO_CMD = 731065;
    private static final int DOOM_CMD = 731350, QUARTZ_CMD = 731353;
}
