package fr.zenkaismputilities.compat.fast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Swinging hats: CompatPlugin routes their faces through ItemWork here. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ChapeuFisica", remap = false)
public abstract class HatDrawMixin {}
