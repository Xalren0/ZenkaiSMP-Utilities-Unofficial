package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** CompatPlugin y fait passer le tissu et les faces des capes par CapeWork. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaDesenho", remap = false)
public abstract class CapeDrawMixin {}
