package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultedVertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.zenkaismputilities.render.fast.CrowdBuffer;
import fr.zenkaismputilities.render.fast.FastVertex;
import fr.zenkaismputilities.render.fast.LateWork;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Direct vertex writing while a shader is active: see {@link FastVertex}. */
@Mixin(BufferBuilder.class)
public abstract class FastVertexMixin extends DefaultedVertexConsumer implements FastVertex.Ready {
    @Shadow private ByteBuffer buffer;
    @Shadow private int vertices;
    @Shadow private int nextElementByte;
    @Shadow private int elementIndex;
    @Shadow private VertexFormat format;
    @Shadow private VertexFormat.Mode mode;

    @Shadow private void ensureVertexCapacity() {}

    @Redirect(method = "vertex(FFFFFFFFFIIFFF)V", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/DefaultedVertexConsumer;vertex(FFFFFFFFFIIFFF)V"))
    private void zenkaismp$direct(DefaultedVertexConsumer self, float x, float y, float z, float r, float g, float b, float a,
                                  float u, float v, int overlay, int light, float nx, float ny, float nz) {
        BufferBuilder builder = (BufferBuilder) (Object) this;
        if (this instanceof CrowdBuffer crowd && !crowd.zenkaismp$late().isEmpty()) LateWork.flush(crowd.zenkaismp$late());
        if (elementIndex != 0 || nextElementByte + FastVertex.SIZE > buffer.capacity() || !FastVertex.handles(builder, format, mode)) {
            super.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
            return;
        }
        FastVertex.write(builder, MemoryUtil.memAddress0(buffer) + nextElementByte, x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
        nextElementByte += FastVertex.SIZE;
        vertices++;
        ensureVertexCapacity();
    }
}
