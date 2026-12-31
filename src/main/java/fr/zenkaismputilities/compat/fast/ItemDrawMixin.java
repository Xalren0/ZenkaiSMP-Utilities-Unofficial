package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.fast.HiddenFaces;
import fr.zenkaismputilities.render.fast.ItemWork;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** After Embeddium: CompatPlugin routes the faces of items through ItemWork here. */
@Mixin(value = ItemRenderer.class, priority = 2000)
public abstract class ItemDrawMixin implements ItemWork.Ready {
    @Inject(method = {"getFoilBuffer", "getFoilBufferDirect"}, at = @At("RETURN"), require = 0)
    private static void zenkaismp$type(MultiBufferSource source, RenderType type, boolean item, boolean foil,
            CallbackInfoReturnable<VertexConsumer> cir) {
        HiddenFaces.buffer(cir.getReturnValue(), type);
    }
}
