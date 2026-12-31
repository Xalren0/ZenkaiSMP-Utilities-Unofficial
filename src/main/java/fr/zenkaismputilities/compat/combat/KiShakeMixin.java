package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.camera.CameraController;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DragonMineZ shaking (staggering hit, ki charge, explosions): this method does nothing else. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.EffectsEvents", remap = false)
public abstract class KiShakeMixin {
    @Inject(method = "onCameraSetup", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$steady(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (CameraController.calm()) ci.cancel();
    }
}
