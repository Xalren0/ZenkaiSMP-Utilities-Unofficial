package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hair: that of the chosen body, lit by the aura of the real form. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.hair.HairStyleResolver", remap = false)
public abstract class LookHairMixin {
    @Redirect(method = "resolve", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getSelectedFormGroup()Ljava/lang/String;"), require = 0, remap = false)
    private String zenkaismp$next(@Coerce Object sheet) {
        return FormLook.nextGroup(sheet, ((FormLook.Sheet) sheet).zenkaismp$pickedGroup());
    }

    @Inject(method = "resolveAuraRgb", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$light(@Coerce Object sheet, @Coerce Object form, @Coerce Object stack,
            CallbackInfoReturnable<float[]> cir) {
        if (FormLook.active()) cir.setReturnValue(FormLook.aura(sheet, stack, cir.getReturnValue()));
    }
}
