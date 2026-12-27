package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Mixin ne sait pas modifier une méthode d'interface : CompatPlugin y remplace lui-même l'appel à isHidden(). */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoRenderer", remap = false)
public interface CrowdCubesMixin {}
