package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.KnownFiles;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Couches de peau de DragonMineZ : une texture facultative n'est cherchée dans les packs qu'une fois. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.util.SkinGathererProvider", remap = false)
public abstract class SkinFilesMixin {
    @Redirect(method = {"tryLoadOptionalLayer", "tryLoadOptionalLayerWithFallback"}, require = 0, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/packs/resources/ResourceManager;getResource(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"))
    private Optional<Resource> zenkaismp$known(ResourceManager manager, ResourceLocation at) {
        return RenderSystem.isOnRenderThread() ? KnownFiles.get(manager, at) : manager.getResource(at);
    }
}
