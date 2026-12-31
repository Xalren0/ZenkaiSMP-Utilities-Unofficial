package fr.zenkaismputilities.compat.shader;

import fr.zenkaismputilities.render.CapeLight;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss effects (halos, charge, explosions...): with a shader, they wait for the end of the frame (CapeLight). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.bosses.BossFxClient", remap = false)
public abstract class BossLightMixin {
    @Shadow(remap = false)
    public static void onRenderLevel(RenderLevelStageEvent event) {}

    /** Placed after the "no effect in progress" test: the rest of the time, nothing is kept. */
    @Inject(method = "onRenderLevel", cancellable = true, require = 0, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/Minecraft;getInstance()Lnet/minecraft/client/Minecraft;"))
    private static void zenkaismp$later(RenderLevelStageEvent event, CallbackInfo ci) {
        if (CapeLight.later(event, BossLightMixin::onRenderLevel)) ci.cancel();
    }
}
