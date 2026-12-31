package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Preview;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Accessories previewed in the wardrobe (Preview). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ClientWearables", remap = false)
public abstract class WearTryMixin {
    @Inject(method = "id", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tried(Player player, String slot, CallbackInfoReturnable<String> cir) {
        String tried = Preview.shown(player, slot);
        if (tried != null) cir.setReturnValue(tried.isEmpty() ? null : tried);
    }
}
