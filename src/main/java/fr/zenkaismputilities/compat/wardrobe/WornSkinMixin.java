package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Skins;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** /skins outfits (kimonos, samurai, candles) in HD: ZenkaiExtra gives the address of their texture here. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ArmorSkinArt", remap = false)
public abstract class WornSkinMixin {
    @Inject(method = "texture", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sharper(CallbackInfoReturnable<String> cir) {
        String ours = Skins.sharperSkin(cir.getReturnValue());
        if (ours != null) cir.setReturnValue(ours);
    }
}
