package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.PoseMemory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.ref.WeakReference;

/** Pose d'un joueur, oubliée quand son modèle change. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.core.animation.AnimatableManager", remap = false)
public abstract class PoseMemoryMixin implements PoseMemory {
    @Unique private WeakReference<Object> zenkaismp$head;
    @Unique private double zenkaismp$time;

    @Shadow public abstract void clearSnapshotCache();

    @Override
    public void zenkaismp$follow(Object head, double time) {
        Object before = zenkaismp$head == null ? null : zenkaismp$head.get();
        if (before != head) {
            if (zenkaismp$head != null) clearSnapshotCache();
            zenkaismp$head = new WeakReference<>(head);
        } else if (time < zenkaismp$time - 1) clearSnapshotCache();
        zenkaismp$time = time;
    }
}
