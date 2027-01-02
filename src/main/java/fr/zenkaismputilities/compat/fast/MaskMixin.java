package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.fast.CrowdTargets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DragonMineZ transformation mask: the same vertex, sent at once instead of seven calls. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.shader.TransformationMaskVertexConsumer", remap = false)
public abstract class MaskMixin implements CrowdTargets.Mask {
    @Shadow @Final private VertexConsumer delegate;
    @Shadow @Final private int packedR;
    @Shadow @Final private int packedG;
    @Shadow @Final private int packedB;
    @Shadow @Final private int packedA;
    @Shadow private double x;
    @Shadow private double y;
    @Shadow private double z;
    @Shadow private float u;
    @Shadow private float v;

    @Override
    public VertexConsumer zenkaismp$target() {
        return delegate;
    }

    @Override
    public int zenkaismp$color() {
        return packedR & 255 | (packedG & 255) << 8 | (packedB & 255) << 16 | packedA << 24;
    }

    @Unique
    private boolean zenkaismp$send(float x, float y, float z, float u, float v) {
        if (!(delegate instanceof BufferBuilder) || ((packedR | packedG | packedB | packedA) & ~255) != 0) return false;
        // The half point keeps the same value once multiplied by 255 again.
        delegate.vertex(x, y, z, (packedR + 0.5f) / 255, (packedG + 0.5f) / 255, (packedB + 0.5f) / 255, (packedA + 0.5f) / 255, u,
                v, 0, 0, 0f,
                1f, 0f);
        return true;
    }

    @Inject(method = "m_5954_", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$bulk(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light,
                                float nx, float ny, float nz, CallbackInfo ci) {
        if (zenkaismp$send(x, y, z, u, v)) ci.cancel();
    }

    @Inject(method = "m_5752_", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$end(CallbackInfo ci) {
        if (zenkaismp$send((float) x, (float) y, (float) z, u, v)) ci.cancel();
    }
}
