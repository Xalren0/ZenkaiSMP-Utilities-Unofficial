package fr.zenkaismputilities.compat.fast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Mixin cannot modify an interface method: CompatPlugin replaces the isHidden() call itself. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoRenderer", remap = false)
public interface CrowdCubesMixin {}
