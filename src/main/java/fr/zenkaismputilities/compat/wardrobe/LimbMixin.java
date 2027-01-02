package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.emote.Bends;
import fr.zenkaismputilities.wardrobe.Limbs;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DragonMineZ player bodies: hidden parts (Limbs). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZPlayerRenderer", remap = false)
public abstract class LimbMixin {
    @Unique private static final String BONE =
            "renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/GeoBone;"
            + "Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIIFFFF)V";
    @Unique private static final String LAYERS =
            "applyRenderLayersForBone(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/GeoBone;"
            + "Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V";
    @Unique private static final String WHOLE =
            "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique private int zenkaismp$before;
    @Unique private Bends.Before zenkaismp$bends;
    /** The bone of a held item has no child: one flag is enough. */
    @Unique private boolean zenkaismp$held;

    @Inject(method = WHOLE, at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$player(AbstractClientPlayer player, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        zenkaismp$before = Limbs.player(player, this);
        zenkaismp$bends = Bends.player(player);
    }

    @Inject(method = WHOLE, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$over(AbstractClientPlayer player, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        Limbs.restore(zenkaismp$before);
        Bends.restore(zenkaismp$bends);
    }

    @Inject(method = BONE, at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$bone(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer, boolean again, float partial,
                                int light, int overlay, float r, float g, float b, float a, CallbackInfo ci) {
        if (Limbs.begin(bone)) ci.cancel();
        else if (Bends.hold(bone, pose)) zenkaismp$held = true;
    }

    @Inject(method = BONE, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$boneOver(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer, boolean again, float partial,
                                    int light, int overlay, float r, float g, float b, float a, CallbackInfo ci) {
        if (zenkaismp$held) {
            zenkaismp$held = false;
            pose.popPose();
        }
        Limbs.end(bone);
    }

    @Inject(method = LAYERS, at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$layers(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer, float partial, int light, int overlay,
                                  CallbackInfo ci) {
        if (Limbs.hidden() && Limbs.layers(this, pose, player, bone, type, buffers, buffer, partial, light, overlay)) ci.cancel();
    }

    @ModifyVariable(method = LAYERS, at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private MultiBufferSource zenkaismp$worn(MultiBufferSource buffers, PoseStack pose, AbstractClientPlayer player, @Coerce Object bone) {
        return Bends.worn(bone, pose, buffers);
    }
}
