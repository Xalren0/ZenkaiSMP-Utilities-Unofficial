package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CameraController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Caméra du beam clash : elle tourne toujours autour du choc, sans trembler (force du tremblement en place et en angle). */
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
