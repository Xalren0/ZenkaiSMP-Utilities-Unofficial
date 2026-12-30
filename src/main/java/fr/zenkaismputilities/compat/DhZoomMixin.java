package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Distant Horizons mesure le zoom à chaque dessin. Les ombres du shader ont leur propre vue : elles annulaient le zoom à chaque image. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.CameraZoom", remap = false)
public abstract class DhZoomMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$notInShadows(CallbackInfo ci) {
        if (ShaderView.shadows()) ci.cancel();
    }
}
