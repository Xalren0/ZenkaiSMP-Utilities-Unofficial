package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import fr.zenkaismputilities.GlowHoles;
import fr.zenkaismputilities.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Masque du contour lumineux : les tenues y entrent en entier, même quand un shader calcule leur profondeur autrement (GlowMask). */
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
