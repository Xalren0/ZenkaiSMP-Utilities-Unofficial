package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CrowdWork;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Les calculs ne sont répartis que pendant le rendu du monde. */
@Mixin(LevelRenderer.class)
public abstract class CrowdWorldMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void zenkaismp$start(CallbackInfo ci) {
        CrowdWork.world(true);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void zenkaismp$stop(CallbackInfo ci) {
        CrowdWork.world(false);
    }
}
