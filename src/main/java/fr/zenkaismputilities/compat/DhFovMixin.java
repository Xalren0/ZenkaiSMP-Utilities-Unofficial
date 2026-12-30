package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CameraController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Notre caméra a son propre champ de vision : Distant Horizons le prenait pour un zoom permanent. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.minecraft.MinecraftRenderWrapper_forge", remap = false)
public abstract class DhFovMixin {
    @Inject(method = "getFovSetting", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$cameraFov(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(CameraController.chosenFov(cir.getReturnValueD()));
    }
}
