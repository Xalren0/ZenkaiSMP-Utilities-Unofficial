package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Chapeaux qui se balancent : CompatPlugin y fait passer leurs faces par ItemWork. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ChapeuFisica", remap = false)
public abstract class HatDrawMixin {}
