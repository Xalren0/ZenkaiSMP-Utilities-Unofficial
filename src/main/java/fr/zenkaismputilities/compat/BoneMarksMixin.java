package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.PoseMemory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Donne accès aux marques d'un os (PoseTickMixin). */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.object.GeoBone", remap = false)
public abstract class BoneMarksMixin implements PoseMemory.Bone {
    @Shadow public abstract void resetStateChanges();

    @Override
    public void zenkaismp$clean() {
        resetStateChanges();
    }
}
