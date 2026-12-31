package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.fast.CrowdTargets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Gives access to both halves of a double buffer. */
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
