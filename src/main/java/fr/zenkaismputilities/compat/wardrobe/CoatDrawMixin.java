package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.emote.Bends;
import fr.zenkaismputilities.wardrobe.Coat;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Coat under a cape: no collar or shoulder pads (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.Sobretudo", remap = false)
public abstract class CoatDrawMixin {
    @Inject(method = "desenha", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$begin(AbstractClientPlayer player, @Coerce Object entry, ItemStack stack, @Coerce Object body,
            MultiBufferSource buffers, int light, CallbackInfo ci) {
        Coat.begin(player);
    }

    @Redirect(method = "desenha", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFFIIZ)V"))
    private static void zenkaismp$face(VertexConsumer to, PoseStack.Pose pose, BakedQuad quad, float r, float g, float b, float a,
            int light, int overlay, boolean colored) {
        if (!Coat.hides(quad.getVertices())) Bends.coat(pose, to).putBulkData(pose, quad, r, g, b, a, light, overlay, colored);
    }
}
