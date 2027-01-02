package fr.zenkaismputilities.compat.body;

import fr.zenkaismputilities.body.BodyDraw;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ink with soft edges for the tattoos of the mod, with the type DragonMineZ already uses for the wounds, and the face above them. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.ModRenderTypes", remap = false)
public abstract class TattooInkMixin {
    @Shadow(remap = false)
    public static RenderType skinOverlayTranslucent(ResourceLocation image) {
        throw new AssertionError();
    }

    @Inject(method = "skinOverlayCutout", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$soft(ResourceLocation image, CallbackInfoReturnable<RenderType> cir) {
        if (BodyDraw.ours(image) || BodyDraw.overInk()) cir.setReturnValue(skinOverlayTranslucent(image));
    }
}
