package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.GlowHoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Silhouette des Angel gardée pour la fin de l'image, avec un shader : voir GlowAngelMixin. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel", remap = false)
public abstract class GlowAngelDrawMixin {
    /** Les matrices de la capture viennent d'être remises. */
    @Inject(method = "desenharAdiada", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enablePolygonOffset()V"), require = 0, remap = false)
    private static void zenkaismp$open(CallbackInfo ci) {
        GlowHoles.lend();
    }

    @Inject(method = "descarregar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$openNow(CallbackInfo ci) {
        GlowHoles.lend();
    }

    @Inject(method = {"desenharAdiada", "descarregar"}, at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$close(CallbackInfo ci) {
        GlowHoles.giveBack();
    }
}
