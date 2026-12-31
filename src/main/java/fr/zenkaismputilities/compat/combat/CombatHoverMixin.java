package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.combat.StableFlight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** DragonMineZ combat flight: its descent when neither jump nor sneak is pressed. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.flight.CombatFlightHandler", remap = false)
public abstract class CombatHoverMixin {
    @ModifyConstant(method = "handle", constant = @Constant(doubleValue = -0.05), require = 0, remap = false)
    private static double zenkaismp$level(double descent) {
        return StableFlight.combat() ? 0 : descent;
    }
}
