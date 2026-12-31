package fr.zenkaismputilities.compat.server;

import fr.zenkaismputilities.travel.RiftTicket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Requests sent by ZenkaiExtra: the one that spends a time rift ticket waits for the player's confirmation. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.common.zenkai.net.ZenkaiNet", remap = false)
public abstract class RiftTicketMixin {
    @Inject(method = "sendToServer(Ljava/lang/Object;)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$ticket(Object message, CallbackInfo ci) {
        if (RiftTicket.holds(message)) ci.cancel();
    }
}
