package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Traînée que l'aura laisse en vol rapide : son opacité. À 0, DragonMineZ ne la dessine pas du tout. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraTrailRenderer", remap = false)
public abstract class TrailMixin {
    @ModifyVariable(method = "drawPlayerTrail", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0, remap = false)
    private static float zenkaismp$trail(float alpha) {
        return alpha * Settings.get().flightTrail / 100f;
    }
}
