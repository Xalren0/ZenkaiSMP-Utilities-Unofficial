package fr.zenkaismputilities.compat.server;

import fr.zenkaismputilities.craft.KeyForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Answer to /keyforge: read by Keycraft, which keeps the server page closed when it asked for it. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ClientMenuHandler", remap = false)
public abstract class ForgeAnswerMixin {
    @Inject(method = "openKeyForge", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$read(@Coerce Object message, CallbackInfo ci) {
        if (KeyForge.received(message)) ci.cancel();
    }
}
