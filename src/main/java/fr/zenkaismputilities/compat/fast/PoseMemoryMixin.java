package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.PoseMemory;
import java.lang.ref.WeakReference;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Pose of a player, forgotten when their model changes. */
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
