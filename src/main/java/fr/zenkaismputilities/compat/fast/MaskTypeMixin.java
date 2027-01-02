package fr.zenkaismputilities.compat.fast;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The mask of a transformed player depends only on the render type, and DragonMineZ wrote that type as text each time to choose it. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.ModRenderTypes", remap = false)
public abstract class MaskTypeMixin {
    @Unique
    private static final String MASK =
            "transformationMask(Lnet/minecraft/client/renderer/RenderType;)Lnet/minecraft/client/renderer/RenderType;";
    @Unique
    private static final Map<RenderType, RenderType> zenkaismp$masks = new WeakHashMap<>();

    @Inject(method = MASK, at = @At("HEAD"), cancellable = true, require = 0)
    private static void zenkaismp$known(RenderType type, CallbackInfoReturnable<RenderType> ci) {
        RenderType mask = type == null ? null : zenkaismp$masks.get(type);
        if (mask != null) ci.setReturnValue(mask);
    }

    @Inject(method = MASK, at = @At("RETURN"), require = 0)
    private static void zenkaismp$keep(RenderType type, CallbackInfoReturnable<RenderType> ci) {
        if (type != null) zenkaismp$masks.put(type, ci.getReturnValue());
    }
}
