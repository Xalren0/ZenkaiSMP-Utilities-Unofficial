package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.DepthSort;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sort of transparent faces: same order, without comparing faces two by two. Small sorts keep Embeddium's own. */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.util.sorting.MergeSort", remap = false)
public abstract class DepthSortMixin {
    @Inject(method = "mergeSort([F)[I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sort(float[] keys, CallbackInfoReturnable<int[]> cir) {
        int[] order = keys.length < 256 ? null : DepthSort.far(keys);
        if (order != null) cir.setReturnValue(order);
    }
}
