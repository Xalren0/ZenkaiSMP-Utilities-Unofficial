package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CameraController;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Secousses de DragonMineZ (coup qui déséquilibre, charge de ki, explosions) : cette méthode ne fait que ça. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.EffectsEvents", remap = false)
public abstract class KiShakeMixin {
    @Inject(method = "onCameraSetup", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$steady(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (CameraController.steady()) ci.cancel();
    }
}
