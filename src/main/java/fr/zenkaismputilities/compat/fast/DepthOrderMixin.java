package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;

/** Game sort for shadows and menus: CompatPlugin adds DepthSort.over to it. */
@Mixin(VertexSorting.class)
public interface DepthOrderMixin {}
