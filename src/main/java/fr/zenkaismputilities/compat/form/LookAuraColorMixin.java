package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Glow of the aura on the body, and colour of the ki weapons: those of the real form. */
@Pseudo
@Mixin(targets = {"com.dragonminez.client.render.layer.DMZSkinLayer", "com.dragonminez.client.render.layer.DMZRacePartsLayer",
        "com.dragonminez.client.render.layer.DMZWeaponsLayer"}, remap = false)
public abstract class LookAuraColorMixin {
    @Inject(method = {"getTopAuraColor", "getKiColor"}, at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$real(CallbackInfoReturnable<float[]> cir) {
        FormLook.pause();
    }

    @Inject(method = {"getTopAuraColor", "getKiColor"}, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$again(CallbackInfoReturnable<float[]> cir) {
        FormLook.resume();
    }
}
