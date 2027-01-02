package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: water, lava and fire keep their image. */
@Mixin(TextureManager.class)
public abstract class PhotoWaterMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$still(CallbackInfo ci) {
        if (PhotoScene.frozen()) ci.cancel();
    }
}
