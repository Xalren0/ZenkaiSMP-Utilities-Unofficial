package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import fr.zenkaismputilities.render.Warm;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Image already read ahead (Warm): the game does not read it again. */
@Mixin(targets = "net.minecraft.client.renderer.texture.SimpleTexture$TextureImage")
public abstract class TextureImageMixin {
    @Redirect(method = "load", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/NativeImage;read(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;"), require = 0)
    private static NativeImage zenkaismp$ready(InputStream in, ResourceManager manager, ResourceLocation at) throws IOException {
        NativeImage ready = Warm.take(at);
        return ready != null ? ready : NativeImage.read(in);
    }
}
