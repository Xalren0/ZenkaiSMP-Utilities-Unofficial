package fr.zenkaismputilities.compat.shader;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.CapeLight;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Mahoraga wheel: with a shader, it waits for the end of the frame (CapeLight). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.halloween.HaloRendering", remap = false)
public abstract class HaloLightMixin {
    @ModifyVariable(method = "render(Ljava/lang/String;ILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IFF)V",
            at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private static MultiBufferSource zenkaismp$light(MultiBufferSource source, String id, int entity, PoseStack pose,
    MultiBufferSource same,
            int light, float top, float scale) {
        return CapeLight.halo(id, source);
    }

    @ModifyArg(method = "render(Ljava/lang/String;ILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IFF)V",
            index = 4, require = 0, remap = false,
            at = @At(value = "INVOKE",
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/halloween/HaloRendering$Renderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lsoftware/bernie/geckolib/core/animatable/GeoAnimatable;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;Lcom/mojang/blaze3d/vertex/VertexConsumer;I)V"))
    private static VertexConsumer zenkaismp$buffer(VertexConsumer none) {
        return none != null ? none : CapeLight.haloBuffer();
    }
}
