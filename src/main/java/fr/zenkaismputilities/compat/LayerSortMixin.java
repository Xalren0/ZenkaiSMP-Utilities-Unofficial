package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.LayerSort;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tri des calques transparents d'Oculus : même réponse, calculée bien plus vite. */
@Pseudo
@Mixin(targets = "de.odysseus.ithaka.digraph.util.fas.SimpleFeedbackArcSetProvider", remap = false)
public abstract class LayerSortMixin {
    @Inject(method = "lfas", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$fast(@Coerce Object graph, @Coerce Object weights, CallbackInfoReturnable<Object> cir) {
        Object cut = LayerSort.cut(graph, weights);
        if (cut != null) cir.setReturnValue(cut);
    }
}
