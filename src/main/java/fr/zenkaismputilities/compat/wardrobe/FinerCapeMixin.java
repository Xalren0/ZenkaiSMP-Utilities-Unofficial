package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Capes;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Capes in HD, and Doom hood lowered (Capes). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaDesenho", remap = false)
public abstract class FinerCapeMixin {
    /** Player whose cape is being drawn, then its cloth: capes are drawn one after the other, on the game thread. */
    @Unique private static AbstractClientPlayer zenkaismp$wearer;
    @Unique private static String zenkaismp$cape, zenkaismp$own, zenkaismp$cloth;

    @Inject(method = "desenhar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$begin(AbstractClientPlayer player, String cape, @Coerce Object pose, MultiBufferSource buffers, int light,
            int overlay, float partial, boolean aura, @Coerce Object mask, CallbackInfo ci) {
        zenkaismp$wearer = player;
        zenkaismp$cape = cape;
    }

    @ModifyVariable(method = "desenhar", at = @At("STORE"), ordinal = 1, require = 0, remap = false)
    private static String zenkaismp$cloth(String cloth) {
        zenkaismp$own = cloth;
        return zenkaismp$cloth = Capes.cloth(zenkaismp$wearer, zenkaismp$cape, cloth);
    }

    /** The movement of a cape is remembered per name: another cloth starts again from its own shape. */
    @ModifyArg(method = "desenhar", index = 2, require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/capas/CapaDesenho$Chave;<init>(IZLjava/lang/String;)V"))
    private static String zenkaismp$memory(String cape) {
        return zenkaismp$cloth.equals(zenkaismp$own) ? cape : zenkaismp$cloth;
    }

    @ModifyArg(method = "desenhar", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/capas/CapaTipos;pano(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
    private static ResourceLocation zenkaismp$image(ResourceLocation image) {
        return Capes.image(image);
    }

    @ModifyArg(method = "desenhar", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/capas/CapaTipos;luz(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
    private static ResourceLocation zenkaismp$light(ResourceLocation image) {
        return Capes.image(image);
    }
}
