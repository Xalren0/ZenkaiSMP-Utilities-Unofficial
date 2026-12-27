package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.CrowdTargets;
import fr.zenkaismputilities.VertexGroup;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cheveux de DragonMineZ : chaque sommet passe par {@link VertexGroup}. CompatPlugin vérifie avant que les sept appels
 * attendus sont bien là, dans cet ordre ; sinon rien n'est changé.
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
