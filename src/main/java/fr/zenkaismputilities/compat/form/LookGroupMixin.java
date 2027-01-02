package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ultimate chosen as a body: DragonMineZ looks for its hair among the forms of the race, where it is not. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.config.ConfigManager", remap = false)
public abstract class LookGroupMixin {
    @Inject(method = "getFormGroup", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$stacked(String race, String group, CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() != null) return;
        Object found = FormLook.group(group);
        if (found != null) cir.setReturnValue(found);
    }
}
