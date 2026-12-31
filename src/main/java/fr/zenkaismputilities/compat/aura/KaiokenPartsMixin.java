package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ears, tail, antennae: same as the skin. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZRacePartsLayer", remap = false)
public abstract class KaiokenPartsMixin {
    @Redirect(method = "getTopAuraColor",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"),
            require = 0, remap = false)
    private boolean zenkaismp$glow(@Coerce Object sheet, @Coerce Object stats) {
        return KaiokenView.glowStack(sheet, stats);
    }
}
