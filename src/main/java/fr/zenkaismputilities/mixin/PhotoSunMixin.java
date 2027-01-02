package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Photo mode: the hour also changes in the worlds where the sun never moves. */
@Mixin(DimensionType.class)
public abstract class PhotoSunMixin {
    @Inject(method = "timeOfDay", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$sun(long time, CallbackInfoReturnable<Float> cir) {
        if (PhotoScene.moves()) cir.setReturnValue(PhotoScene.sun());
    }
}
