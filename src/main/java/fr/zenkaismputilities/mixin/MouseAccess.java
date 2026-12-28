package fr.zenkaismputilities.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Souris tenue par le jeu ou non : le jeu ne la reprend jamais quand sa fenêtre est derrière. */
@Mixin(MouseHandler.class)
public interface MouseAccess {
    @Accessor("mouseGrabbed")
    void zenkaismp$grabbed(boolean grabbed);
}
