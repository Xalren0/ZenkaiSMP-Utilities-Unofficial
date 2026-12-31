package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Points of the coat tail (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.SobretudoFisica", remap = false)
public abstract class CoatClothMixin implements Coat.Cloth {
    @Shadow @Final double[] p;

    @Override
    public double[] zenkaismp$points() {
        return p;
    }
}
