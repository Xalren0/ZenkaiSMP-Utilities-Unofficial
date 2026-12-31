package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.StableFlight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Vol du mode combat de DragonMineZ : sa descente quand on ne touche ni saut ni accroupi. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.flight.CombatFlightHandler", remap = false)
public abstract class CombatHoverMixin {
    @ModifyConstant(method = "handle", constant = @Constant(doubleValue = -0.05), require = 0, remap = false)
    private static double zenkaismp$level(double descent) {
        return StableFlight.combat() ? 0 : descent;
    }
}
