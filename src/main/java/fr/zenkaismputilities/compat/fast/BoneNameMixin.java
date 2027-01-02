package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * DragonMineZ looks for dozens of bones by name for each player, and GeckoLib walked through the whole model each time. Looked up again
 * every second, in case a mod adds one.
 */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.object.BakedGeoModel", remap = false)
public abstract class BoneNameMixin {
    @Unique
    private static final long KEPT = 1_000_000_000L;
    @Unique
    private Map<String, Optional<?>> zenkaismp$bones;
    @Unique
    private long zenkaismp$since;

    @Inject(method = "getBone", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$known(String name, CallbackInfoReturnable<Optional<?>> ci) {
        if (!RenderSystem.isOnRenderThread()) return;
        long now = System.nanoTime();
        if (zenkaismp$bones == null || now - zenkaismp$since > KEPT) {
            zenkaismp$bones = new HashMap<>();
            zenkaismp$since = now;
            return;
        }
        Optional<?> found = zenkaismp$bones.get(name);
        if (found != null) ci.setReturnValue(found);
    }

    @Inject(method = "getBone", at = @At("RETURN"), require = 0)
    private void zenkaismp$keep(String name, CallbackInfoReturnable<Optional<?>> ci) {
        if (zenkaismp$bones != null && RenderSystem.isOnRenderThread()) zenkaismp$bones.put(name, ci.getReturnValue());
    }
}
