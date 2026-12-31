package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.GlowHoles;
import fr.zenkaismputilities.GlowMask;
import fr.zenkaismputilities.ItemWork;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Objet tenu par un joueur transformé : ses effets se dessinent sans entrer dans le contour lumineux (GlowMask). */
@Mixin(ItemRenderer.class)
public abstract class GlowItemMixin {
    @Shadow
    public abstract void renderQuadList(PoseStack pose, VertexConsumer consumer, List<BakedQuad> quads, ItemStack stack, int light, int overlay);

    @Inject(method = "renderQuadList", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$split(PoseStack pose, VertexConsumer consumer, List<BakedQuad> quads, ItemStack stack, int light, int overlay, CallbackInfo ci) {
        List<BakedQuad> effects = GlowMask.split(consumer, quads, true);
        if (effects == null) {
            VertexConsumer notes = (Object) this instanceof ItemWork.Ready ? ItemWork.note(consumer, quads.size()) : null;
            if (notes == null) return;
            ci.cancel();
            boolean drawn = false;
            try {
                renderQuadList(pose, notes, quads, stack, light, overlay);
                drawn = true;
            } finally {
                ItemWork.noted(consumer, drawn);
            }
            return;
        }
        ci.cancel();
        // L'objet seul ne contient plus d'effet, et l'effet n'a plus de masque : chaque appel suivant va jusqu'au bout.
        List<BakedQuad> solid = GlowMask.split(consumer, quads, false);
        if (!solid.isEmpty()) renderQuadList(pose, consumer, solid, stack, light, overlay);
        GlowHoles.add(pose.last(), effects);
        VertexConsumer plain = GlowMask.bare(consumer);
        if (plain != null) renderQuadList(pose, plain, effects, stack, light, overlay);
    }
}
