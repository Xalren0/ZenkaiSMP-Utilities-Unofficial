package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.MajinHair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hair of male Majins: DragonMineZ asks this question for its menus and for every head it draws. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.hair.HairManager", remap = false)
public abstract class MajinHairMixin {
    @Inject(method = "canUseHair", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$majin(@Coerce Object sheet, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && MajinHair.allowed(sheet)) cir.setReturnValue(true);
    }
}
