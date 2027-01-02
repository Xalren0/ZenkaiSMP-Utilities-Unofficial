package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Photo mode: the chosen rain or snow falls everywhere, even where it never rains. */
@Mixin(Biome.class)
public abstract class PhotoRainMixin {
    @Inject(method = "hasPrecipitation", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$wet(CallbackInfoReturnable<Boolean> cir) {
        if (PhotoScene.sky()) cir.setReturnValue(true);
    }

    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$falls(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (PhotoScene.sky()) cir.setReturnValue(PhotoScene.falls());
    }
}
