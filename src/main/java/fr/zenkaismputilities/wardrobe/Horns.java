package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;

/** Darkness Crown without its circlet: only the two horns and their red light stay, for everyone who has the mod (Traits). */
public final class Horns {
    private Horns() {}

    private static final int CROWN = 731303;
    private static final ResourceLocation PLAIN = new ResourceLocation(ZenkaiSMPUtilities.ID, "item/darkness_horns"),
            HD = new ResourceLocation(ZenkaiSMPUtilities.ID, "item/hd/darkness_horns");

    public static void onModels(ModelEvent.RegisterAdditional event) {
        event.register(PLAIN);
        event.register(HD);
    }

    /** What to draw in place of this hat, or null. */
    public static BakedModel head(Player player, ItemStack hat) {
        if (!hat.hasTag() || hat.getTag().getInt("CustomModelData") != CROWN || !Traits.any(player, Traits.HORNS_ONLY)) return null;
        var models = Minecraft.getInstance().getModelManager();
        BakedModel model = models.getModel(Settings.get().wardrobe.armorsHd ? HD : PLAIN);
        return model == models.getMissingModel() ? null : model;
    }
}
