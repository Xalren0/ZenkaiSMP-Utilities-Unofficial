package fr.zenkaismputilities.compat.glow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import fr.zenkaismputilities.render.GlowHoles;
import fr.zenkaismputilities.render.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silhouette of the Angel aura: ZenkaiExtra has its own mask, apart from DragonMineZ's. The game draws armour slightly closer to the
 * camera; this mask does not, so an outfit seen from the front or the back was missing in places.
 */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.AlvoSilhueta", remap = false)
public abstract class GlowAngelMixin {
    @Inject(method = "ligarEscrita", at = @At("TAIL"), require = 0, remap = false)
    private static void zenkaismp$closer(CallbackInfo ci) {
        GlowMask.closer();
    }

    @Inject(method = "voltarParaTela", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$normal(CallbackInfo ci) {
        GlowMask.normal();
    }

    /** The mask tests the depth of the frame itself: it is lent a copy, where the effects in front of the body are erased. */
    @Redirect(method = "garantir", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;m_83980_()I"),
            require = 0, remap = false)
    private static int zenkaismp$depth(RenderTarget main) {
        return GlowHoles.depth(main);
    }
}
