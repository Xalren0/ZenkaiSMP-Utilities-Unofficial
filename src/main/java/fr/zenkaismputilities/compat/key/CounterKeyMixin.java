package fr.zenkaismputilities.compat.key;

import fr.zenkaismputilities.core.KeyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Counter during Janemba's grab: the randomly drawn key. The other calls to drawKeycap already have the right letter. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.transform.JanembaAgarrao", remap = false)
public abstract class CounterKeyMixin {
    @ModifyArg(method = "quickTime", at = @At(value = "INVOKE",
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/hud/ZenkaiTrackerHud;drawKeycap(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IILjava/lang/String;)V", remap = false),
            index = 4, require = 0, remap = false)
    private static String zenkaismp$letter(String key) {
        return KeyLabels.letter(key);
    }
}
