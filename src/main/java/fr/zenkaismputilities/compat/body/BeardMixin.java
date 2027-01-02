package fr.zenkaismputilities.compat.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.body.BodyDraw;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Beard, where DragonMineZ places the hair: bald characters go through here too. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZHairLayer", remap = false)
public abstract class BeardMixin {
    @Inject(method = "renderForBone(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/util/RenderUtils;translateToPivotPoint", shift = At.Shift.AFTER),
            require = 0, remap = false)
    private void zenkaismp$head(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, float partialTick, int light, int overlay, CallbackInfo ci) {
        BodyDraw.head(player, pose);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
            at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$beard(PoseStack pose, AbstractClientPlayer player, @Coerce Object model, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, float partialTick, int light, int overlay, CallbackInfo ci) {
        BodyDraw.beard(this, player, buffers, type, light, overlay);
    }
}
