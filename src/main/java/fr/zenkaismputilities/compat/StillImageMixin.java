package fr.zenkaismputilities.compat;

import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.util.Optional;

/** GeckoLib lit chaque image deux fois, dont une pour voir si elle est animée. Une image fixe n'est plus lue qu'une fois. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.texture.AnimatableTexture", remap = false)
public abstract class StillImageMixin extends SimpleTexture {
    private StillImageMixin(ResourceLocation at) {
        super(at);
    }

    @Inject(method = "m_6704_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void zenkaismp$still(ResourceManager manager, CallbackInfo ci) throws IOException {
        Optional<Resource> found = manager.getResource(location);
        if (found.isEmpty() || found.get().metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent()) return;
        super.load(manager);
        ci.cancel();
    }
}
