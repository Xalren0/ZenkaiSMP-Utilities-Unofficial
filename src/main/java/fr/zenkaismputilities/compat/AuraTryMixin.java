package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Preview;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Aura du serveur essayée dans la garde-robe (Preview). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ClientAuras", remap = false)
public abstract class AuraTryMixin {
    @Inject(method = "auraFor", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tried(Player player, CallbackInfoReturnable<String> cir) {
        String tried = Preview.shown(player, "aura");
        if (tried != null) cir.setReturnValue(tried.isEmpty() || tried.startsWith("3d:") ? null : tried);
    }
}
