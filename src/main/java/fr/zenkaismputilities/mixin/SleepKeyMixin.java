package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.session.SleepMode;
import net.minecraft.client.KeyboardHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Escape ends the sleep mode before any open window reads it. */
@Mixin(KeyboardHandler.class)
public abstract class SleepKeyMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$wake(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
        if (!SleepMode.asleep() || key != GLFW.GLFW_KEY_ESCAPE || action != GLFW.GLFW_PRESS) return;
        SleepMode.stop();
        ci.cancel();
    }
}
