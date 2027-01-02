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

/** The Angel aura wrote the whole description of a render type as text for each piece drawn: kept after the first time. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel", remap = false)
public abstract class AngelNameMixin {
    @Unique
    private static final Map<RenderType, String> zenkaismp$names = new WeakHashMap<>();

    @Inject(method = "nome", at = @At("HEAD"), cancellable = true, require = 0)
    private static void zenkaismp$known(RenderType type, CallbackInfoReturnable<String> ci) {
        String name = zenkaismp$names.get(type);
        if (name != null) ci.setReturnValue(name);
    }

    @Inject(method = "nome", at = @At("RETURN"), require = 0)
    private static void zenkaismp$keep(RenderType type, CallbackInfoReturnable<String> ci) {
        zenkaismp$names.put(type, ci.getReturnValue());
    }
}
