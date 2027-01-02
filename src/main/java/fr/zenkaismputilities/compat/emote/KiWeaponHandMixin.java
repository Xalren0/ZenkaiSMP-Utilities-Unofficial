package fr.zenkaismputilities.compat.emote;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.emote.Bends;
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

/** Weapon of ki: DragonMineZ remembers the place of the arm and draws it later. It follows a bent elbow (Bends). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZWeaponsLayer", remap = false)
public abstract class KiWeaponHandMixin {
    @Unique private static final String DRAW =
            "renderForBone(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/GeoBone;"
            + "Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V";
    @Unique private boolean zenkaismp$bent;

    @Inject(method = DRAW, at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$follow(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer buffer, float partial, int light, int overlay, CallbackInfo ci) {
        zenkaismp$bent = Bends.follow(bone, pose);
    }

    @Inject(method = DRAW, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$over(PoseStack pose, AbstractClientPlayer player, @Coerce Object bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer buffer, float partial, int light, int overlay, CallbackInfo ci) {
        if (zenkaismp$bent) pose.popPose();
        zenkaismp$bent = false;
    }
}
