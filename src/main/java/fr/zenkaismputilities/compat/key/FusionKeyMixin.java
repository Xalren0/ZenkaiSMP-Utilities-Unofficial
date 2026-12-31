package fr.zenkaismputilities.compat.key;

import fr.zenkaismputilities.core.KeyLabels;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keys of the fusion dance. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.fusao.FusaoQteHud", remap = false)
public abstract class FusionKeyMixin {
    @Inject(method = "rotulo", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$letter(Minecraft mc, byte key, CallbackInfoReturnable<String> cir) {
        String shown = cir.getReturnValue(), real = KeyLabels.move(key, shown);
        if (!real.equals(shown)) cir.setReturnValue(real);
    }
}
