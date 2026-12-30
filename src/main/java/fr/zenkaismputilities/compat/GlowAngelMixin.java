package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import fr.zenkaismputilities.GlowHoles;
import fr.zenkaismputilities.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silhouette de l'aura des Angel : ZenkaiExtra a son propre masque, à part de celui de DragonMineZ. Le jeu dessine les armures un peu
 * plus près de la caméra ; ce masque ne le fait pas, donc une tenue vue de face ou de dos y manquait par endroits.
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

    /** Le masque teste la profondeur de l'image elle-même : on lui prête une copie, où les effets devant le corps sont effacés. */
    @Redirect(method = "garantir", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;m_83980_()I"), require = 0, remap = false)
    private static int zenkaismp$depth(RenderTarget main) {
        return GlowHoles.depth(main);
    }
}
