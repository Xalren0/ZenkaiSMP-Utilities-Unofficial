package fr.zenkaismputilities.compat.shader;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.CapeLight;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cape light: with a shader, it waits for the end of the frame (CapeLight). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaDesenho", remap = false)
public abstract class CapeLightMixin {
    @Redirect(method = "desenhar", require = 0, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private static VertexConsumer zenkaismp$light(MultiBufferSource source, RenderType type) {
        return CapeLight.buffer(source, type);
    }
}
