package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Legendary form of ZenkaiExtra: its white eyes belong to its body, not to the one drawn instead. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.legendary.TransformacaoLendaria", remap = false)
public abstract class LookLegendaryMixin {
    @Inject(method = "formaVerdeAtiva", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$eyes(CallbackInfoReturnable<Boolean> cir) {
        if (FormLook.active()) cir.setReturnValue(false);
    }
}
