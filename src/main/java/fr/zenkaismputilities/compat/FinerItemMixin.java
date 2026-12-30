package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Skins;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dark King Crown et Thunder Kanabo redessinés : tout ce qui dessine un objet demande son modèle ici (Skins.finer). */
@Mixin(ItemRenderer.class)
public abstract class FinerItemMixin {
    @Inject(method = "getModel", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$finer(ItemStack stack, Level level, LivingEntity holder, int seed, CallbackInfoReturnable<BakedModel> cir) {
        BakedModel ours = Skins.finer(stack, cir.getReturnValue());
        if (ours != null) cir.setReturnValue(ours);
    }
}
