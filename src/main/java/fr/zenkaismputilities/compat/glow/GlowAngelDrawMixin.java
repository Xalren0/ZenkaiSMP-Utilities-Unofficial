package fr.zenkaismputilities.compat.glow;

import fr.zenkaismputilities.render.GlowHoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Angel silhouette kept for the end of the frame, with a shader: see GlowAngelMixin. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel", remap = false)
public abstract class GlowAngelDrawMixin {
    /** The matrices of the capture have just been restored. */
    @Inject(method = "desenharAdiada",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enablePolygonOffset()V"), require = 0, remap = false)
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
