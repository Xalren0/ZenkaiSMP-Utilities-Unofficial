package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MenuTwin;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;

/**
 * Capes of the server: finer images, and for the Doom capes a hood that can be lowered and a mask that can be hidden. Both Doom choices
 * follow the player who made them (Traits, Skins).
 */
public final class Capes {
    private Capes() {}

    /** Same cape for every armour that has one, but with a thickness: two sides at the same place flicker. */
    public static final ResourceLocation THICK = id("geo/armor/armorcape.geo.json");
    private static final Set<String> FINER = Set.of("celestial_cape", "celestial_cape_aura", "celestial_cape_glow", "midnight_cape",
            "dr_doom_cape", "dr_doom_quartz_cape");
    private static final Map<ResourceLocation, ResourceLocation> IMAGES = new HashMap<>();
    /** Hat numbers of the two Doom sets, and what starts the name of their files. */
    private static final int DOOM_CMD = 731350, QUARTZ_CMD = 731353;
    private static final String DOOM = "dr_doom", QUARTZ = "dr_doom_quartz";
    private static final ResourceLocation HOOD = id("item/doom_hood"), QUARTZ_HOOD = id("item/doom_quartz_hood");
    private static final ResourceLocation HOOD_HD = finer(DOOM, "hood"), QUARTZ_HOOD_HD = finer(QUARTZ, "hood");
    private static final ResourceLocation MASK = finer(DOOM, "mask_open"), QUARTZ_MASK = finer(QUARTZ, "mask_open");

    private static ResourceLocation id(String path) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, path);
    }

    private static ResourceLocation finer(String set, String part) {
        return id("item/hd/" + set + "_" + part);
    }

    public static void onModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation model : new ResourceLocation[]{HOOD, QUARTZ_HOOD, HOOD_HD, QUARTZ_HOOD_HD, MASK, QUARTZ_MASK})
            event.register(model);
    }

    /** Our image of this cape, or the one received. */
    public static ResourceLocation image(ResourceLocation server) {
        if (!Settings.get().wardrobe.armorsHd) return server;
        return IMAGES.computeIfAbsent(server, image -> {
            String path = image.getPath(), name = path.substring(path.lastIndexOf('/') + 1).replace(".png", "");
            return FINER.contains(name) ? id("textures/cape/" + name + ".png") : image;
        });
    }

    public static boolean hoodDown(Player player) {
        return Traits.any(player, Traits.HOOD_DOWN);
    }

    /** Cloth of this cape: with the hood lowered, the Doom ones have their own. */
    public static String cloth(Player player, String cape, String cloth) {
        if (cape == null || !cape.startsWith(DOOM) || !hoodDown(player)) return cloth;
        return "zmpu_" + (cape.startsWith(QUARTZ) ? QUARTZ : DOOM) + "_hood_down";
    }

    /** Head accessory worn with the last Doom hood asked for, or null. */
    private static String under;
    /** The accessory is being drawn, before the hood or the mask. */
    private static boolean second;

    /**
     * What goes on the head. ZenkaiExtra lets the hood of a Doom cape replace the head accessory: with nothing left of the hood, the
     * accessory takes its place; otherwise it is drawn in a second pass.
     */
    public static String hat(Player player, String shown, String worn) {
        if (shown == null || !shown.startsWith(DOOM)) return second ? null : shown;
        under = worn == null || worn.isEmpty() || worn.startsWith(DOOM) ? null : worn;
        return second == bare(player) ? second ? null : shown : under;
    }

    /** Draws the head once more, for the accessory. */
    public static void again(Runnable drawing) {
        if (second) return;
        second = true;
        try {
            drawing.run();
        } finally {
            second = false;
        }
    }

    /** Hat to look for when the game asks whether the hair is hidden: under a lowered hood, only the accessory can cover it. */
    public static String covering(Player player, String hat) {
        return hat != null && hat.startsWith(DOOM) && hoodDown(player) ? under == null ? "" : under : hat;
    }

    /** Hood lowered and mask hidden: nothing is left on the head. */
    private static boolean bare(Player player) {
        return hoodDown(player) && Skins.noMask(MenuTwin.real(player));
    }

    private static int set(ItemStack hat) {
        int number = hat.hasTag() ? hat.getTag().getInt("CustomModelData") : 0;
        return number == DOOM_CMD || number == QUARTZ_CMD ? number : 0;
    }

    public static boolean bare(Player player, ItemStack hat) {
        return set(hat) != 0 && bare(player);
    }

    /** Hood alone or mask alone, as this player chose; null: the whole hat of the server. */
    public static BakedModel head(Player player, ItemStack hat) {
        int set = set(hat);
        if (set == 0) return null;
        boolean quartz = set == QUARTZ_CMD;
        ResourceLocation name;
        if (hoodDown(player)) name = quartz ? QUARTZ_MASK : MASK;
        else if (!Skins.noMask(MenuTwin.real(player))) return null;
        else if (Settings.get().wardrobe.armorsHd) name = quartz ? QUARTZ_HOOD_HD : HOOD_HD;
        else name = quartz ? QUARTZ_HOOD : HOOD;
        var models = Minecraft.getInstance().getModelManager();
        BakedModel model = models.getModel(name);
        return model == models.getMissingModel() ? null : model;
    }
}
