package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.wardrobe.BigBody;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chest of an armour on a large body: no bar under the collar of Champa or Beerus (BigBody). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZCustomArmorLayer", remap = false)
public abstract class BigBodyMixin {
    @Inject(method = "renderRootBoneInflated", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$begin(@Coerce Object bone, PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player,
            ResourceLocation texture, float partial, int light, float inflation, CallbackInfo ci) {
        BigBody.begin(bone, texture);
    }

    /** After the start above, before the texture is used. */
    @ModifyVariable(method = "renderRootBoneInflated",
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/cache/object/GeoBone;setRotX(F)V", ordinal = 0),
            argsOnly = true, require = 0, remap = false)
    private ResourceLocation zenkaismp$texture(ResourceLocation texture) {
        return BigBody.texture(texture);
    }

    @Inject(method = "renderRootBoneInflated", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$end(CallbackInfo ci) {
        BigBody.end();
    }
}
