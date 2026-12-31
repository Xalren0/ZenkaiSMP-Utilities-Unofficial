package fr.zenkaismputilities.compat.shader;

import fr.zenkaismputilities.render.SolidType;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sparks of legendary transformations with a shader: same cause, same correction as {@link SparkDepthMixin}. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.ModRenderTypes", remap = false)
public abstract class SparkTypeMixin {
    @Inject(method = {"getCustomAuraCompat", "getCustomLightningCompat"}, at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$solid(CallbackInfoReturnable<RenderType> cir) {
        cir.setReturnValue(new SolidType(cir.getReturnValue()));
    }
}
