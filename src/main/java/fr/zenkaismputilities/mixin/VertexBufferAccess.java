package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Forme gardée par la carte graphique (AuraMesh). */
@Mixin(VertexBuffer.class)
public interface VertexBufferAccess {
    @Accessor("vertexBufferId") int zenkaismp$points();
    @Accessor("indexBufferId") int zenkaismp$order();
    @Accessor("indexType") void zenkaismp$type(VertexFormat.IndexType type);
    @Accessor("sequentialIndices") void zenkaismp$shared(RenderSystem.AutoStorageIndexBuffer shared);
}
