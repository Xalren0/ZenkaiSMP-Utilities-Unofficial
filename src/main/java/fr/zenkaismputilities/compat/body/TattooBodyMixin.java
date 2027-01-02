package fr.zenkaismputilities.compat.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.body.BodyDraw;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body under the tattoos: the races and forms of the server do not share one layout. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZSkinLayer", remap = false)
public abstract class TattooBodyMixin {
    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V";

    @Unique
    private AbstractClientPlayer zenkaismp$player;

    @Inject(method = RENDER, at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$body(PoseStack pose, AbstractClientPlayer player, @Coerce Object model, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, float partialTick, int light, int overlay, CallbackInfo ci) {
        BodyDraw.body(model);
        zenkaismp$player = player;
    }

    @Inject(method = RENDER, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$over(CallbackInfo ci) {
        BodyDraw.body(null);
        zenkaismp$player = null;
        BodyDraw.face(null);
    }

    @Inject(method = "renderFace", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$face(CallbackInfo ci) {
        BodyDraw.face(zenkaismp$player);
    }

    @Inject(method = "renderFace", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$faceDone(CallbackInfo ci) {
        BodyDraw.face(null);
    }
}
