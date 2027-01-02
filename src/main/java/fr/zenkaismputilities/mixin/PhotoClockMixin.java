package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.camera.PhotoScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: the clock of the game shaders (glints, auras) stops. */
@Mixin(RenderSystem.class)
public abstract class PhotoClockMixin {
    @Inject(method = "setShaderGameTime", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$stop(long time, float partial, CallbackInfo ci) {
        if (PhotoScene.frozen()) ci.cancel();
    }
}
