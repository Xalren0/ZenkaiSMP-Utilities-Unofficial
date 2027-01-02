package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.session.SleepMode;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sleep mode: the pointer stays free for its Stop button, and neither turns the player nor hits. */
@Mixin(MouseHandler.class)
public abstract class SleepMouseMixin {
    @Shadow private boolean mouseGrabbed;

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$click(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && SleepMode.click()) ci.cancel();
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$still(CallbackInfo ci) {
        if (SleepMode.asleep()) ci.cancel();
    }

    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$free(CallbackInfo ci) {
        if (!SleepMode.asleep()) return;
        // The game only hits while it believes it holds the mouse.
        mouseGrabbed = true;
        ci.cancel();
    }
}
