package fr.zenkaismputilities;

import fr.zenkaismputilities.mixin.PlayerPartsAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tenues au choix : Zeno, Champa, masque de Doom caché. Seul l'affichage change, jamais l'armure.
 * Le choix est lu par les autres joueurs du mod dans les « parties de skin » du jeu, que le serveur transmet déjà à tous :
 * le bit 7, inutilisé par le jeu, dit que le mod parle ; les bits 1 à 5 (veste, manches, jambes) ne se voient pas sous une
 * armure et portent la tenue ; le bit 0 (cape du jeu) éteint cache le masque. Rien n'est envoyé tant que rien n'est choisi.
 */
public final class Skins {
    private Skins() {}

    static final int ZENOS = 9;
    static final int CHAMPA = 16;
    private static final int SPEAKS = 0x80, OUTFIT = 0x3E;
    private static final String TAG = "ZmpuSkin";
    /** Les images du tag animé Zenoh dans la police du serveur. */
    private static final char TAG_FIRST = '\uE0C0', TAG_LAST = '\uE0F1';
    /** Tags du staff dans la même police : Owner, Admin, Mod, Helper, Creator, puis les anciens (dont Dev, gérant et stagiaire). */
    private static final String STAFF = "\uE216\uE217\uE218\uE219\uE21A\uE008\uE009\uE00A\uE057\uE05C\uE080\uE065\uB002";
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
    private static Method nametag;
    private static boolean noNametag;
    private static int ticks, sent = -1;
    private static Object link;

    private static ResourceLocation id(String path) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, path);
    }

    static void onModels(ModelEvent.RegisterAdditional event) {
        event.register(HOOD);
        event.register(QUARTZ_HOOD);
    }

    // ------------------------------------------------------------------ le choix du joueur

    /** Rang Zenoh ou staff, reconnu au tag affiché ; retenu par compte, pour pouvoir changer de tag ensuite. */
    static boolean zenoh() {
        Player me = Minecraft.getInstance().player;
        return me != null && Settings.get().zenohAccounts.contains(me.getUUID().toString());
    }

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
        if (++ticks % 10 != 0) return;
        if (ticks % 40 == 0 && !zenoh() && wearsTag(mc, mc.player)) {
            Settings.get().zenohAccounts.add(mc.player.getUUID().toString());
            Settings.get().save();
        }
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
        boolean noMask = Settings.get().doomNoMask;
        if (outfit == 0 && !noMask) return plain;
        int parts = plain | SPEAKS | 1;
        if (noMask) parts &= ~1;
        if (outfit != 0) parts = parts & ~OUTFIT | outfit << 1;
        return parts;
    }

    private static int chosen(Player me) {
        Settings s = Settings.get();
        if (!armored(me)) return 0;
        if (s.zenoSkin > 0 && zenoh()) return s.zenoSkin;
        return s.champaSkin ? CHAMPA : 0;
    }

    /** Sans plastron ni jambières, les bits de la tenue sont les vrais réglages de skin du joueur. */
    private static boolean armored(Player player) {
        return !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
    }

    private static int heard(Player player) {
        return player.getEntityData().get(PlayerPartsAccess.zenkaismp$parts()) & 0xFF;
    }

    private static int outfit(Player player) {
        if (player == Minecraft.getInstance().player) return chosen(player);
        int parts = heard(player);
        return (parts & SPEAKS) != 0 && armored(player) ? (parts & OUTFIT) >> 1 : 0;
    }

    // ------------------------------------------------------------------ le dessin

    /** Pièce à dessiner à la place de l'armure portée. shown : armure cosmétique, ou null. */
    public static ItemStack piece(Player player, EquipmentSlot slot, ItemStack shown) {
        if (slot.isArmor() && Preview.dressed(player)) return Preview.armor(slot);
        if (player == null || slot != EquipmentSlot.CHEST && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) return shown;
        int outfit = outfit(player);
        if (outfit >= 1 && outfit <= ZENOS) return fake(outfit, slot, shown);
        if (outfit != CHAMPA) return shown;
        ItemStack worn = shown != null ? shown : player.getItemBySlot(slot);
        return !worn.isEmpty() && worn.getItem() == beerus(slot) ? fake(CHAMPA, slot, shown) : shown;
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
            stack.getOrCreateTag().putString(TAG, outfit == CHAMPA ? "champa" : "zeno" + outfit);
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

    /** Capuche seule, si ce joueur cache son masque de Doom ; sinon null. */
    public static BakedModel hood(Player player, ItemStack hat) {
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

    private static final int DOOM_CMD = 731350, QUARTZ_CMD = 731353;

    // ------------------------------------------------------------------ le tag Zenoh

    private static boolean wearsTag(Minecraft mc, Player player) {
        if (tagged(player.getDisplayName())) return true;
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
        if (info != null && tagged(info.getTabListDisplayName())) return true;
        return aboveHead(player.getUUID());
    }

    private static boolean tagged(Component name) {
        if (name == null) return false;
        String text = name.getString();
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) >= TAG_FIRST && text.charAt(i) <= TAG_LAST || STAFF.indexOf(text.charAt(i)) >= 0) return true;
        return false;
    }

    /** Les lignes que ZenkaiExtra dessine au-dessus de la tête. */
    private static boolean aboveHead(UUID player) {
        if (noNametag) return false;
        try {
            if (nametag == null) {
                nametag = Class.forName("com.nonopichy.yggdrasilremake.client.nametags.ClientNametags").getDeclaredMethod("tag", UUID.class);
                nametag.setAccessible(true);
            }
            Object tag = nametag.invoke(null, player);
            if (tag == null) return false;
            for (Object row : (List<?>) tag.getClass().getMethod("rows").invoke(tag)) {
                if (tagged((Component) row.getClass().getMethod("text").invoke(row))) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            noNametag = true;
            ZenkaiSMPUtilities.LOGGER.warn("Tags of ZenkaiExtra not readable", e);
        }
        return false;
    }
}
