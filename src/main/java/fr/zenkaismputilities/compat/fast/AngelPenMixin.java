package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.fast.AngelMask;
import fr.zenkaismputilities.render.fast.CrowdTargets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Buffer of the Angel silhouette: known to the fast rendering, and a vertex sent at once instead of seven calls. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel$Chapado", remap = false)
public abstract class AngelPenMixin implements VertexConsumer, CrowdTargets.Mask {
    @Shadow @Final private VertexConsumer d;

    @Override
    public VertexConsumer zenkaismp$target() {
        return d;
    }

    @Override
    public int zenkaismp$color() {
        return AngelMask.color();
    }

    @Override
    public int zenkaismp$overlay() {
        return AngelMask.OVERLAY;
    }

    @Override
    public int zenkaismp$light() {
        return AngelMask.LIGHT;
    }

    @Override
    public boolean zenkaismp$up() {
        return false;
    }

    @Override
    public boolean zenkaismp$open() {
        return AngelMask.open();
    }

    @Override
    public float[] zenkaismp$place() {
        return AngelMask.place();
    }

    @Override
    public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light, float nx,
            float ny, float nz) {
        if (d instanceof BufferBuilder && AngelMask.open()) {
            int color = zenkaismp$color();
            AngelMask.point(x, y, z);
            // The half point keeps the same value once multiplied by 255 again.
            d.vertex(x, y, z, ((color & 255) + 0.5f) / 255, ((color >> 8 & 255) + 0.5f) / 255, 0.5f / 255, 255.5f / 255, u, v,
                    AngelMask.OVERLAY, AngelMask.LIGHT, nx, ny, nz);
            return;
        }
        vertex(x, y, z);
        color(r, g, b, a);
        uv(u, v);
        overlayCoords(overlay);
        uv2(light);
        normal(nx, ny, nz);
        endVertex();
    }
}
