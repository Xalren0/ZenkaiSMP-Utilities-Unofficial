package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.ItemWork;
import net.minecraft.client.renderer.entity.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** Après Embeddium : CompatPlugin y fait passer les faces des objets par ItemWork. */
@Mixin(value = ItemRenderer.class, priority = 2000)
public abstract class ItemDrawMixin implements ItemWork.Ready {}
