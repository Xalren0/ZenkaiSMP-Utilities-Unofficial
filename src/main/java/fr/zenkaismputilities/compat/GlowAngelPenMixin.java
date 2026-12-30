package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.GlowMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Le tampon de la silhouette des Angel, reconnu par GlowMask : les effets des objets n'y entrent pas. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel$Chapado", remap = false)
public abstract class GlowAngelPenMixin implements GlowMask.Outline {
}
