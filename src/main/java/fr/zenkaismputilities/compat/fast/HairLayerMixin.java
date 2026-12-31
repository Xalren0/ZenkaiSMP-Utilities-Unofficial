package fr.zenkaismputilities.compat.fast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** CompatPlugin routes the motion and faces of the hair through HairWork here. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZHairLayer", remap = false)
public abstract class HairLayerMixin {}
