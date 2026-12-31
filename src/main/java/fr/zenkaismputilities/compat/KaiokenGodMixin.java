package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Formes divines de ZenkaiExtra : leur propre aura, à laquelle le Kaioken ajoutait la sienne ou changeait les couleurs. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ritual.RitualAuraClient", remap = false)
public abstract class KaiokenGodMixin {
    @Inject(method = "kaioken", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$kaioken(@Coerce Object sheet, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !KaiokenView.auraStack(sheet, null)) cir.setReturnValue(false);
    }
}
