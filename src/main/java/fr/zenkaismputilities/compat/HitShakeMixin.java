package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CameraController;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Secousses de ZenkaiExtra quand un coup touche ou est paré : cette méthode ne fait que ça. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.reacoes.ReacoesClient", remap = false)
public abstract class HitShakeMixin {
    @Inject(method = "camera", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$steady(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (CameraController.steady()) ci.cancel();
    }
}
