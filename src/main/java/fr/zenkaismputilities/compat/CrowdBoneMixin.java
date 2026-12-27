package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CubeShape;
import fr.zenkaismputilities.FastCubes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Chaque os de GeckoLib garde la copie fixe de ses cubes. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.object.GeoBone", remap = false)
public abstract class CrowdBoneMixin implements FastCubes.Bone {
    @Unique private CubeShape zenkaismp$kept;

    @Override
    public CubeShape zenkaismp$shape() {
        return zenkaismp$kept;
    }

    @Override
    public void zenkaismp$shape(CubeShape shape) {
        zenkaismp$kept = shape;
    }
}
