package fr.zenkaismputilities.compat.key;

import fr.zenkaismputilities.core.KeyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Training list: the help of each mini-game mentions its keys. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.treino.TreinoScreen", remap = false)
public abstract class TrainingTipMixin {
    @Inject(method = "dica", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$sentence(String id, CallbackInfoReturnable<String> cir) {
        String text = cir.getReturnValue(), real = KeyLabels.sentence(text);
        if (real != text) cir.setReturnValue(real);
    }
}
