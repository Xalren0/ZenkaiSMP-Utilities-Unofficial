package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** During a transformation, the body goes towards the chosen one. The next form itself is searched for from the real one. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.util.TransformationsHelper", remap = false)
public abstract class LookNextMixin {
    @Inject(method = {"getNextAvailableForm", "getNextAvailableStackForm"}, at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$real(CallbackInfoReturnable<Object> cir) {
        FormLook.pause();
    }

    @Inject(method = "getNextAvailableForm", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$next(CallbackInfoReturnable<Object> cir) {
        FormLook.resume();
        Object real = cir.getReturnValue(), shown = FormLook.next(real);
        if (shown != real) cir.setReturnValue(shown);
    }

    @Inject(method = "getNextAvailableStackForm", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$again(CallbackInfoReturnable<Object> cir) {
        FormLook.resume();
    }
}
