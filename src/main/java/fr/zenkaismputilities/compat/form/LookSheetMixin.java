package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Character sheet: while the body is drawn, its form is the chosen one. The size and the aura keep the real form. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.character.Character", remap = false)
public abstract class LookSheetMixin implements FormLook.Sheet {
    @Shadow(remap = false) private String activeFormGroup;
    @Shadow(remap = false) private String activeForm;

    @Shadow(remap = false)
    public abstract String getRaceName();

    @Shadow(remap = false)
    public abstract String getSelectedFormGroup();

    @Override
    public String zenkaismp$race() {
        return getRaceName();
    }

    @Override
    public String zenkaismp$formGroup() {
        return activeFormGroup;
    }

    @Override
    public String zenkaismp$form() {
        return activeForm;
    }

    @Override
    public String zenkaismp$pickedGroup() {
        return getSelectedFormGroup();
    }

    @Inject(method = "hasActiveForm", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$has(CallbackInfoReturnable<Boolean> cir) {
        if (FormLook.on(this)) cir.setReturnValue(!FormLook.form().isEmpty());
    }

    @Inject(method = "getActiveForm", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$name(CallbackInfoReturnable<String> cir) {
        if (FormLook.on(this)) cir.setReturnValue(FormLook.form());
    }

    @Inject(method = "getActiveFormGroup", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$groupName(CallbackInfoReturnable<String> cir) {
        if (FormLook.on(this)) cir.setReturnValue(FormLook.group());
    }

    @Inject(method = "getActiveFormData", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$data(CallbackInfoReturnable<Object> cir) {
        if (FormLook.on(this)) cir.setReturnValue(FormLook.data());
    }

    @Inject(method = {"getResolvedModelScaling", "getActiveAuraColor"}, at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$real(CallbackInfoReturnable<Object> cir) {
        FormLook.pause();
    }

    @Inject(method = {"getResolvedModelScaling", "getActiveAuraColor"}, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$again(CallbackInfoReturnable<Object> cir) {
        FormLook.resume();
    }
}
