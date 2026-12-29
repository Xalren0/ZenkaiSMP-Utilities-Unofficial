package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Distant Horizons répond toujours « shader actif » avec Oculus ; on lui donne le vrai état. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.forge.wrappers.modAccessor.OculusAccessor", remap = false)
public abstract class DhShaderMixin {
    @Inject(method = "isShaderPackInUse", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$shaders(CallbackInfoReturnable<Boolean> cir) {
        if (DhLimit.active()) cir.setReturnValue(DhLimit.shaders());
    }
}
