package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.AuraView;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Délimite la création des pierres et de la poussière d'une aura, pour qu'AuraParticleMixin les reconnaisse. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.ClientStatsEvents", remap = false)
public abstract class AuraRocksMixin {
    @Inject(method = "spawnFloatingRubble", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$rocks(Player player, float scale, CallbackInfo ci) {
        // Rien à créer pour des pierres qui ne se verraient pas : autant de calculs en moins.
        if (AuraView.noRocks()) {
            ci.cancel();
            return;
        }
        AuraView.making = player;
        AuraView.makingRocks = true;
    }

    @Inject(method = "spawnGroundDust", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$dust(Player player, float scale, CallbackInfo ci) {
        if (AuraView.noDust()) {
            ci.cancel();
            return;
        }
        AuraView.making = player;
    }

    @Inject(method = {"spawnFloatingRubble", "spawnGroundDust"}, at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$stop(Player player, float scale, CallbackInfo ci) {
        AuraView.making = null;
        AuraView.makingRocks = false;
    }
}
