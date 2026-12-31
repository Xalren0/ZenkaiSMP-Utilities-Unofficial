package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.wardrobe.FinerItems;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items in HD: everything that draws an item asks for its model here (FinerItems, Senzuwarma). */
@Mixin(ItemRenderer.class)
public abstract class FinerItemMixin {
    @Inject(method = "getModel", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$finer(ItemStack stack, Level level, LivingEntity holder, int seed, CallbackInfoReturnable<BakedModel> cir) {
        BakedModel ours = FinerItems.of(cir.getReturnValue());
        if (ours == null) ours = Senzuwarma.of(cir.getReturnValue(), holder);
        if (ours != null) cir.setReturnValue(ours);
    }
}
