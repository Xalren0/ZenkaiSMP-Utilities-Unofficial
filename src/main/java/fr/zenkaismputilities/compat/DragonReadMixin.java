package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DragonBalls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Réponse à /dragonballs : lue pour notre menu, et son écran reste fermé si c'est nous qui l'avons demandée. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ClientMenuHandler", remap = false)
public abstract class DragonReadMixin {
    @Inject(method = "openDballs", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$read(@Coerce Object message, CallbackInfo ci) {
        if (DragonBalls.answer(message)) ci.cancel();
    }
}
