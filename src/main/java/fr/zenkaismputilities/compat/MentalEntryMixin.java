package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.MentalTimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Entrée dans le vide noir du mental training : son délai commence là. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.ClientTreinoImagem", remap = false)
public abstract class MentalEntryMixin {
    @Inject(method = "espaco", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$entered(CallbackInfo ci) {
        MentalTimer.entered();
    }

    /** Choix du joueur, repris quand l'entraînement est relancé tout seul. */
    @Inject(method = "comecar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$chosen(List<String> foes, String level, CallbackInfo ci) {
        MentalTimer.chosen(foes, level);
    }
}
