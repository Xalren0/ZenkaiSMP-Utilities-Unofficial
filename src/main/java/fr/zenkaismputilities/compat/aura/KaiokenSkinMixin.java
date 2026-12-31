package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Skin: the red tint of the Kaioken, and the glow of its aura. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZSkinLayer", remap = false)
public abstract class KaiokenSkinMixin {
    @Redirect(method = "resolveTintForm",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"),
            require = 0, remap = false)
    private static boolean zenkaismp$tint(@Coerce Object sheet, @Coerce Object stats) {
        return KaiokenView.tintStack(sheet, stats);
    }

    @Redirect(method = "getTopAuraColor",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"),
            require = 0, remap = false)
    private boolean zenkaismp$glow(@Coerce Object sheet, @Coerce Object stats) {
        return KaiokenView.glowStack(sheet, stats);
    }
}
