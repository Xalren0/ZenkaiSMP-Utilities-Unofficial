package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.combat.MentalTimer;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Entry into the black void of the mental training: its cooldown starts there. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.ClientTreinoImagem", remap = false)
public abstract class MentalEntryMixin {
    @Inject(method = "espaco", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$entered(CallbackInfo ci) {
        MentalTimer.entered();
    }

    /** The player's choice, used again when the training restarts by itself. */
    @Inject(method = "comecar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$chosen(List<String> foes, String level, CallbackInfo ci) {
        MentalTimer.chosen(foes, level);
    }
}
