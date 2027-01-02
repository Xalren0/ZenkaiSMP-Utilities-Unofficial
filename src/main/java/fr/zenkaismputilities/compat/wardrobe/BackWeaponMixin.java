package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.wardrobe.BackWeapon;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Weapon on the back with its skin: see BackWeapon. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZRacePartsLayer", remap = false)
public abstract class BackWeaponMixin {
    @Inject(method = "renderSword", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$start(PoseStack pose, AbstractClientPlayer player, @Coerce Object body, MultiBufferSource buffers,
            float partialTick, int light, CallbackInfo ci) {
        BackWeapon.start(player, pose);
    }

    @Inject(method = "renderSword", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$end(PoseStack pose, AbstractClientPlayer player, @Coerce Object body, MultiBufferSource buffers,
            float partialTick, int light, CallbackInfo ci) {
        BackWeapon.end(buffers, light);
    }

    @Inject(method = "renderWeaponFromBodyAnchor", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$skin(@Coerce Object model, String anchor, @Coerce Object body, PoseStack pose,
            MultiBufferSource buffers, AbstractClientPlayer player,
                                RenderType type, float partialTick, int light, float scale, CallbackInfo ci) {
        if (BackWeapon.replace(player, anchor, pose, buffers, light)) ci.cancel();
    }
}
