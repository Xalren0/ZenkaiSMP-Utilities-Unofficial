package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aura and sparks asked for during the drawing of the body: those of the real form. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZAuraLayer", remap = false)
public abstract class LookAuraMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$real(CallbackInfo ci) {
        FormLook.pause();
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$again(CallbackInfo ci) {
        FormLook.resume();
    }
}
