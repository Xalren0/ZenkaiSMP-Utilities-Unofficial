package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** CompatPlugin y fait passer le mouvement et les faces des cheveux par HairWork. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZHairLayer", remap = false)
public abstract class HairLayerMixin {}
