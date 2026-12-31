package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.fast.CrowdTargets;
import fr.zenkaismputilities.render.fast.VertexGroup;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * DragonMineZ hair: each vertex goes through {@link VertexGroup}. CompatPlugin first checks that the seven expected calls are there, in
 * this order; otherwise nothing is changed.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.hair.HairMeshBuilder", remap = false)
public abstract class HairMixin {
    @Unique private final VertexGroup zenkaismp$group = new VertexGroup();

    @Redirect(method = "vertex", require = 0, at = @At(value = "INVOKE", remap = true,
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;vertex(Lorg/joml/Matrix4f;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer zenkaismp$together(VertexConsumer to, Matrix4f pose, float x, float y, float z) {
        return (CrowdTargets.whole(to) ? zenkaismp$group.into(to) : to).vertex(pose, x, y, z);
    }
}
