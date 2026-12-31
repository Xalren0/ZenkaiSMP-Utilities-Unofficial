package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CameraController;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tremblements demandés par le serveur (mental training, boss, finishers) : cette méthode ne fait que ça, le cadrage vient d'ailleurs. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.palco.ClientCinema", remap = false)
public abstract class SceneShakeMixin {
    @Inject(method = "onCamera", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$steady(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (CameraController.calm()) ci.cancel();
    }
}
