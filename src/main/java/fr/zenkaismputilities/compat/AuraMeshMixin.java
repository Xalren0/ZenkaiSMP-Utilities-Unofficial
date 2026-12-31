package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import fr.zenkaismputilities.AuraMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Formes des auras 3D, chaque point gardé une seule fois (AuraMesh). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.AuraMeshFactory", remap = false)
public abstract class AuraMeshMixin {
    @Redirect(method = {"buildFlameMesh", "buildDropletMesh", "getGodFlameMesh", "getTornadoMesh"}, require = 0, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;upload(Lcom/mojang/blaze3d/vertex/BufferBuilder$RenderedBuffer;)V"))
    private static void zenkaismp$once(VertexBuffer mesh, BufferBuilder.RenderedBuffer built) {
        AuraMesh.upload(mesh, built);
    }
}
