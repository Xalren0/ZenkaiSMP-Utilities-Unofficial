package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Photo mode: weather shown. The server side of a solo world keeps its own. */
@Mixin(Level.class)
public abstract class PhotoWeatherMixin {
    @Shadow @Final public boolean isClientSide;

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$rain(float partial, CallbackInfoReturnable<Float> cir) {
        if (isClientSide && PhotoScene.sky()) cir.setReturnValue(PhotoScene.rain());
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$thunder(float partial, CallbackInfoReturnable<Float> cir) {
        if (isClientSide && PhotoScene.sky()) cir.setReturnValue(PhotoScene.thunder());
    }
}
