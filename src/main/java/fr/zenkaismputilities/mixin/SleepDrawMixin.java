package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.session.SleepMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sleep mode: our screen in place of the world, or over the real frame drawn from time to time. */
@Mixin(GameRenderer.class)
public abstract class SleepDrawMixin {
    @Shadow @Final Minecraft minecraft;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$sleep(float partialTick, long nanos, boolean level, CallbackInfo ci) {
        if (!SleepMode.frame(minecraft)) return;
        SleepMode.draw(minecraft, partialTick);
        ci.cancel();
    }

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void zenkaismp$cover(float partialTick, long nanos, boolean level, CallbackInfo ci) {
        SleepMode.draw(minecraft, partialTick);
    }
}
