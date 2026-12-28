package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KeyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Suite de touches envoyée par le serveur (timerifts) : lettre écrite au milieu de l'écran. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.rift.RiftQteHud", remap = false)
public abstract class RiftKeyMixin {
    @ModifyVariable(method = "drawLetter", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0, remap = false)
    private static String zenkaismp$letter(String key) {
        return KeyLabels.letter(key);
    }
}
