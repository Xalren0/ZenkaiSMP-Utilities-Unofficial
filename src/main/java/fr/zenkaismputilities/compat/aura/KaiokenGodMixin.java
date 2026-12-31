package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Divine forms of ZenkaiExtra: their own aura, to which the Kaioken added its own or changed the colours. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ritual.RitualAuraClient", remap = false)
public abstract class KaiokenGodMixin {
    @Inject(method = "kaioken", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$kaioken(@Coerce Object sheet, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !KaiokenView.auraStack(sheet, null)) cir.setReturnValue(false);
    }
}
