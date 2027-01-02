package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.camera.CameraController;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shaking requested by the server (mental training, bosses, finishers): this method does nothing else, the framing comes from
 * elsewhere.
 */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.palco.ClientCinema", remap = false)
public abstract class SceneShakeMixin {
    @Inject(method = "onCamera", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$steady(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (CameraController.calm()) ci.cancel();
    }
}
