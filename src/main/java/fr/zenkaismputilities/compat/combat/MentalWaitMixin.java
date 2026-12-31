package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.combat.MentalTimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remaining mental training cooldown sent by the server: menu, final grade and summary. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.TreinoResumo", remap = false)
public abstract class MentalWaitMixin {
    @Shadow(remap = false)
    private static long recargaAte;

    @Inject(method = {"recargaAte", "aceitar"}, at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$wait(CallbackInfo ci) {
        MentalTimer.server(recargaAte);
    }
}
