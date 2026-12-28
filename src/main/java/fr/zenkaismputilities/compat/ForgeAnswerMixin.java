package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KeyForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Réponse à /keyforge : lue par Keycraft, qui garde la page du serveur fermée quand c'est lui qui l'a demandée. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ClientMenuHandler", remap = false)
public abstract class ForgeAnswerMixin {
    @Inject(method = "openKeyForge", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$read(@Coerce Object message, CallbackInfo ci) {
        if (KeyForge.received(message)) ci.cancel();
    }
}
