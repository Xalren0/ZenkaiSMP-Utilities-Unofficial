package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Éclairs du Kaioken. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraFxState", remap = false)
public abstract class KaiokenSparkMixin {
    @Redirect(method = "formLightning", at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"), require = 0, remap = false)
    private static boolean zenkaismp$sparks(@Coerce Object sheet, @Coerce Object stats) {
        return KaiokenView.auraStack(sheet, stats);
    }
}
