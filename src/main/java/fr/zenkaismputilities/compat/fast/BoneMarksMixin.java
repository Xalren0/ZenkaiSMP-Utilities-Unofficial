package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.PoseMemory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Gives access to the marks of a bone (PoseTickMixin). */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.object.GeoBone", remap = false)
public abstract class BoneMarksMixin implements PoseMemory.Bone {
    @Shadow public abstract void resetStateChanges();

    @Override
    public void zenkaismp$clean() {
        resetStateChanges();
    }
}
