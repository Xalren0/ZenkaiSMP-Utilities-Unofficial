package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.core.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Trail left by the aura in fast flight: its opacity. At 0, DragonMineZ does not draw it at all. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraTrailRenderer", remap = false)
public abstract class TrailMixin {
    @ModifyVariable(method = "drawPlayerTrail", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0, remap = false)
    private static float zenkaismp$trail(float alpha) {
        return alpha * Settings.get().effects.flightTrail / 100f;
    }
}
