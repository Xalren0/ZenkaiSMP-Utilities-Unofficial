package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.CrowdTargets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Donne accès aux deux moitiés d'un double tampon. */
@Mixin(targets = "com.mojang.blaze3d.vertex.VertexMultiConsumer$Double")
public abstract class TwinMixin implements CrowdTargets.Twin {
    @Shadow @Final private VertexConsumer first;
    @Shadow @Final private VertexConsumer second;

    @Override
    public VertexConsumer zenkaismp$first() {
        return first;
    }

    @Override
    public VertexConsumer zenkaismp$second() {
        return second;
    }
}
