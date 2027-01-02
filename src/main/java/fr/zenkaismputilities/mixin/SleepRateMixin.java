package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.session.SleepMode;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sleep mode: the game waits between two frames instead of running without a stop. */
@Mixin(Minecraft.class)
public abstract class SleepRateMixin {
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$rest(CallbackInfoReturnable<Integer> cir) {
        if (SleepMode.asleep()) cir.setReturnValue(SleepMode.RATE);
    }
}
