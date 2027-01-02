package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.FinerItems;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.UnbakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Links each baked model to its name, which the game forgets afterwards (FinerItems). Forge added this method: it has no other name. */
@Mixin(ItemOverrides.class)
public abstract class BakedItemMixin {
    @Inject(method = "bakeModel", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$baked(ModelBaker baker, UnbakedModel parent, ItemOverride override,
            Function<Material, TextureAtlasSprite> sprites,
                                 CallbackInfoReturnable<BakedModel> cir) {
        FinerItems.baked(override.getModel(), cir.getReturnValue());
    }
}
