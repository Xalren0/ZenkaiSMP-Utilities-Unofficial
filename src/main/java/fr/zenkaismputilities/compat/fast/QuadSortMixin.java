package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.zenkaismputilities.render.fast.CrowdBuffer;
import fr.zenkaismputilities.render.fast.FastVertex;
import fr.zenkaismputilities.render.fast.QuadSort;
import java.nio.ByteBuffer;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After Embeddium, which replaces these methods: the sort of transparent faces of entities goes to another core (QuadSort). */
@Mixin(value = BufferBuilder.class, priority = 2000)
public abstract class QuadSortMixin {
    @Shadow private ByteBuffer buffer;
    @Shadow private int vertices;
    @Shadow private int nextElementByte;
    @Shadow private int renderedBufferPointer;
    @Shadow private boolean indexOnly;
    @Shadow private VertexFormat format;
    @Shadow private VertexFormat.Mode mode;
    @Shadow private VertexSorting sorting;
    @Shadow private Vector3f[] sortingPoints;

    /** Once the faces are complete (CrowdBufferMixin). */
    @Inject(method = "setQuadSorting", at = @At(value = "FIELD",
            target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;sortingPoints:[Lorg/joml/Vector3f;",
            ordinal = 0), require = 0)
    private void zenkaismp$later(VertexSorting sorting, CallbackInfo ci) {
        if (sortingPoints == null && !indexOnly && mode == VertexFormat.Mode.QUADS && QuadSort.takes(sorting, vertices / 4)
                && (format == DefaultVertexFormat.NEW_ENTITY || FastVertex.handles((BufferBuilder) (Object) this, format, mode)))
            sortingPoints = QuadSort.LATER;
    }

    @Inject(method = "putSortedQuadIndices", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$start(VertexFormat.IndexType type, CallbackInfo ci) {
        if (sortingPoints != QuadSort.LATER) return;
        long start = MemoryUtil.memAddress0(buffer);
        QuadSort.start(((CrowdBuffer) this).zenkaismp$sorts(), sorting, start + renderedBufferPointer, vertices / 4, format.getVertexSize(),
                start + nextElementByte, type == VertexFormat.IndexType.SHORT);
        ci.cancel();
    }
}
