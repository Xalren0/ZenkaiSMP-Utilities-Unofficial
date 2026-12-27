package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;

/** Tri du jeu pour les ombres et les menus : CompatPlugin y ajoute DepthSort.over. */
@Mixin(VertexSorting.class)
public interface DepthOrderMixin {}
