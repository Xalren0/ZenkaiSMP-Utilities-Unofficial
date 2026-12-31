package fr.zenkaismputilities.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Mouse grabbed by the game or not: the game never grabs it again while its window is behind. */
@Mixin(MouseHandler.class)
public interface MouseAccess {
    @Accessor("mouseGrabbed")
    void zenkaismp$grabbed(boolean grabbed);
}
