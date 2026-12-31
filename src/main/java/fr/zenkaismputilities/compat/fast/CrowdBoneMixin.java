package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.CubeShape;
import fr.zenkaismputilities.render.fast.FastCubes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Each GeckoLib bone keeps the fixed copy of its cubes. */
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
