package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.SagaChain;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Refus du serveur à un démarrage de quête : s'il répond à un essai de la saga enchaînée, on réessaie sans remplir le chat. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.network.ClientPacketHandler", remap = false)
public abstract class SagaAnswerMixin {
    @Inject(method = "handleQuestActionFeedback", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$refused(Component message, CallbackInfo ci) {
        if (SagaChain.refused(message)) ci.cancel();
    }
}
