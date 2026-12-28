package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.SolidType;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Éclairs des transformations légendaires avec un shader : même cause, même correction que {@link SparkDepthMixin}. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.ModRenderTypes", remap = false)
public abstract class SparkTypeMixin {
    @Inject(method = {"getCustomAuraCompat", "getCustomLightningCompat"}, at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$solid(CallbackInfoReturnable<RenderType> cir) {
        cir.setReturnValue(new SolidType(cir.getReturnValue()));
    }
}
