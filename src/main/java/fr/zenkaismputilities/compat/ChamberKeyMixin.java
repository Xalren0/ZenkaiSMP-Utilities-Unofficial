package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KeyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Mini-jeux de la salle du temps : seules leurs consignes citent des lettres. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.saladotempo.TelaMinigameSala", remap = false)
public abstract class ChamberKeyMixin {
    @ModifyArg(method = "instrucoes", at = @At(value = "INVOKE", target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/kit/Kit;textoCentro(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V", remap = false),
            index = 2, require = 0, remap = false)
    private String zenkaismp$sentence(String text) {
        return KeyLabels.sentence(text);
    }
}
