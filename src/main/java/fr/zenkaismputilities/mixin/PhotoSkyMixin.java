package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: the clouds and the drops of rain wait too. */
@Mixin(LevelRenderer.class)
public abstract class PhotoSkyMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$wait(CallbackInfo ci) {
        if (PhotoScene.frozen()) ci.cancel();
    }
}
