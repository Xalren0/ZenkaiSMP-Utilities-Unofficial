package fr.zenkaismputilities.compat.glow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import fr.zenkaismputilities.render.GlowHoles;
import fr.zenkaismputilities.render.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mask of the glowing outline: outfits go into it entirely, even when a shader computes their depth differently (GlowMask). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.shader.TransformationMaskRenderState", remap = false)
public abstract class GlowDepthMixin {
    @Inject(method = "setCurrentTargets", at = @At("TAIL"), require = 0, remap = false)
    private static void zenkaismp$holes(RenderTarget mask, CallbackInfo ci) {
        GlowHoles.open(mask);
    }

    @Inject(method = "bindMaskTarget", at = @At("TAIL"), require = 0, remap = false)
    private static void zenkaismp$closer(CallbackInfo ci) {
        GlowMask.closer();
    }

    @Inject(method = "bindMainTarget", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$normal(CallbackInfo ci) {
        GlowMask.normal();
    }
}
