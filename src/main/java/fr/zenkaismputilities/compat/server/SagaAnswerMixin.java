package fr.zenkaismputilities.compat.server;

import fr.zenkaismputilities.world.SagaChain;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server refusal of a quest start: when it answers an attempt of the chained saga, we retry without filling the chat. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.network.ClientPacketHandler", remap = false)
public abstract class SagaAnswerMixin {
    @Inject(method = "handleQuestActionFeedback", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$refused(Component message, CallbackInfo ci) {
        if (SagaChain.refused(message)) ci.cancel();
    }
}
