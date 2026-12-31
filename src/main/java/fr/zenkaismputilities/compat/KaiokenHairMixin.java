package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KaiokenView;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cheveux : le reflet de l'aura du Kaioken. Premier appel seulement, les suivants choisissent la coiffure. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.hair.HairStyleResolver", remap = false)
public abstract class KaiokenHairMixin {
    @Redirect(method = "resolve", at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z", ordinal = 0), require = 0, remap = false)
    private boolean zenkaismp$glow(@Coerce Object sheet, Player player, @Coerce Object stats, @Coerce Object out) {
        return KaiokenView.glowStack(sheet, stats);
    }
}
