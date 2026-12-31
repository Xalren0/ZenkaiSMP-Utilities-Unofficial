package fr.zenkaismputilities.compat.key;

import fr.zenkaismputilities.core.KeyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Whis and Beerus training mini-games: requested key, sequence to remember, instructions. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.treino.TreinoMinigameScreen", remap = false)
public abstract class TrainingKeyMixin {
    @ModifyArg(method = {"desenharReflexo", "desenharMemoria"},
            at = @At(value = "INVOKE",
            target = "Lcom/nonopichy/yggdrasilremake/client/kit/KitUi;strC(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V", remap = false),
            index = 2, require = 0, remap = false)
    private String zenkaismp$letter(String key) {
        return KeyLabels.letter(key);
    }

    @ModifyArg(method = "instrucoes",
            at = @At(value = "INVOKE",
            target = "Lcom/nonopichy/yggdrasilremake/client/kit/KitUi;strC(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V", remap = false),
            index = 2, require = 0, remap = false)
    private String zenkaismp$sentence(String text) {
        return KeyLabels.sentence(text);
    }
}
