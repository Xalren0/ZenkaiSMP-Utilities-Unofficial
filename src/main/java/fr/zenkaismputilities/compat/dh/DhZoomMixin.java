package fr.zenkaismputilities.compat.dh;

import fr.zenkaismputilities.render.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Distant Horizons measures the zoom at each draw. Shader shadows have their own view: they cancelled the zoom on every frame. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.CameraZoom", remap = false)
public abstract class DhZoomMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$notInShadows(CallbackInfo ci) {
        if (ShaderView.shadows()) ci.cancel();
    }
}
