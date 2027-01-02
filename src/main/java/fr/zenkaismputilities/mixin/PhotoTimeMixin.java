package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Photo mode: hour of the day shown, for the sky, the light and the shaders. */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class PhotoTimeMixin {
    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$hour(CallbackInfoReturnable<Long> cir) {
        long real = cir.getReturnValue(), shown = PhotoScene.dayTime(real);
        if (shown != real) cir.setReturnValue(shown);
    }
}
