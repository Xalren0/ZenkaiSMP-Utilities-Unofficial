package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Points du pan du manteau (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.SobretudoFisica", remap = false)
public abstract class CoatClothMixin implements Coat.Cloth {
    @Shadow @Final double[] p;

    @Override
    public double[] zenkaismp$points() {
        return p;
    }
}
