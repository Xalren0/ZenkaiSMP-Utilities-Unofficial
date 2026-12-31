package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.camera.CameraController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Beam clash camera: it still orbits the clash, without shaking (strength of the position and angle shake). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.clash.BeamClashCinematicCamera", remap = false)
public abstract class ClashShakeMixin {
    @ModifyConstant(method = "computeShot", constant = @Constant(doubleValue = 0.16), require = 0, remap = false)
    private static double zenkaismp$place(double shake) {
        return CameraController.calm() ? 0 : shake;
    }

    @ModifyConstant(method = "computeShot", constant = @Constant(floatValue = 0.9f), require = 0, remap = false)
    private static float zenkaismp$angle(float shake) {
        return CameraController.calm() ? 0 : shake;
    }
}
