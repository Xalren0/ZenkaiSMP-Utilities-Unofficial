package fr.zenkaismputilities.compat.glow;

import fr.zenkaismputilities.render.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** The buffer of the Angel silhouette, recognised by GlowMask: item effects do not go into it. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel$Chapado", remap = false)
public abstract class GlowAngelPenMixin implements GlowMask.Outline {
}
