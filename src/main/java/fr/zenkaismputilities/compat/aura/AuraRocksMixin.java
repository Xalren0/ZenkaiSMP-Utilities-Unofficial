package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.AuraView;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the creation of the rocks and dust of an aura, so that AuraParticleMixin recognises them. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.ClientStatsEvents", remap = false)
public abstract class AuraRocksMixin {
    @Inject(method = "spawnFloatingRubble", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$rocks(Player player, float scale, CallbackInfo ci) {
        // Nothing to create for rocks that would not be seen: that much less work.
        if (AuraView.noRocks(player)) {
            ci.cancel();
            return;
        }
        AuraView.creating(player, true);
    }

    @Inject(method = "spawnGroundDust", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$dust(Player player, float scale, CallbackInfo ci) {
        if (AuraView.noDust(player)) {
            ci.cancel();
            return;
        }
        AuraView.creating(player, false);
    }

    @Inject(method = {"spawnFloatingRubble", "spawnGroundDust"}, at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$stop(Player player, float scale, CallbackInfo ci) {
        AuraView.created();
    }
}
