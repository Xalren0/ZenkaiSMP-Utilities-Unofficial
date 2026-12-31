package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Preview;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cape previewed in the wardrobe (Preview). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.ClientCapas", remap = false)
public abstract class CapeTryMixin {
    @Inject(method = "de", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tried(Player player, CallbackInfoReturnable<String> cir) {
        String tried = Preview.shown(player, "cape");
        if (tried != null) cir.setReturnValue(tried.isEmpty() ? null : tried);
    }
}
