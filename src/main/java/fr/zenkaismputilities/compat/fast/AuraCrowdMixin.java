package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.AuraCrowd;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Players with an aura drawn in one go (AuraCrowd). The three changes go together: CompatPlugin checks their place. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZPlayerRenderer", remap = false)
public abstract class AuraCrowdMixin {
    @Unique private static final String WHOLE =
            "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique private static final String DRAW = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V";

    @Redirect(method = WHOLE, at = @At(value = "INVOKE", target = DRAW, ordinal = 0, remap = true), remap = false)
    private void zenkaismp$before(MultiBufferSource.BufferSource source) {
        AuraCrowd.before(source);
    }

    @ModifyVariable(method = WHOLE, at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/server/events/players/statuseffect/RelicItemsStatusHandler;isDemonEyeActive(Lcom/dragonminez/common/stats/StatsData;)Z"), argsOnly = true, remap = false)
    private MultiBufferSource zenkaismp$source(MultiBufferSource source) {
        return AuraCrowd.source(source);
    }

    @Redirect(method = WHOLE, at = @At(value = "INVOKE", target = DRAW, ordinal = 1, remap = true), remap = false)
    private void zenkaismp$after(MultiBufferSource.BufferSource source) {
        AuraCrowd.after(source);
    }
}
