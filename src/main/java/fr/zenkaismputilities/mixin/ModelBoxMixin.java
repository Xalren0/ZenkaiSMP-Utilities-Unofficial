package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.wardrobe.LimbBox;
import fr.zenkaismputilities.wardrobe.Limbs;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers what a model box is made of, to build a cut one from it (Limbs). */
@Mixin(ModelPart.Cube.class)
public abstract class ModelBoxMixin implements Limbs.Box {
    @Unique private LimbBox zenkaismp$box;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void zenkaismp$keep(int u, int v, float x, float y, float z, float dx, float dy, float dz, float gx, float gy, float gz,
            boolean mirror, float wide, float high,
                                Set<Direction> faces, CallbackInfo ci) {
        zenkaismp$box = new LimbBox(u, v, x, y, z, dx, dy, dz, gx, gy, gz, mirror, wide, high, faces);
    }

    @Override
    public ModelPart.Cube zenkaismp$shorter(float cut) {
        return zenkaismp$box.shorter((ModelPart.Cube) (Object) this, cut);
    }
}
