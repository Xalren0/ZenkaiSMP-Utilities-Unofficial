package fr.zenkaismputilities.compat.shader;

import fr.zenkaismputilities.render.GalaxyView;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Planets and explosions of the galaxy: with a shader, they wait for the end of the frame (GalaxyView). */
@Pseudo
@Mixin(targets = {"com.nonopichy.yggdrasilremake.client.zenkai.galaxy.GalaxyPlanetsRenderer",
        "com.nonopichy.yggdrasilremake.client.zenkai.galaxy.GalaxyExplosions"}, remap = false)
public abstract class GalaxyViewMixin {
    @Shadow(remap = false)
    public static void onRenderLevel(RenderLevelStageEvent event) {}

    @Inject(method = "onRenderLevel", require = 0, remap = false, cancellable = true, at = @At("HEAD"))
    private static void zenkaismp$later(RenderLevelStageEvent event, CallbackInfo ci) {
        if (GalaxyView.later(event, GalaxyViewMixin::onRenderLevel)) ci.cancel();
    }
}
