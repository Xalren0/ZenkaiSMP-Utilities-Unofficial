package fr.zenkaismputilities.compat.aura;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.KiView;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ki weapon of animated first person (whole body): DragonMineZ copies the arm position here to draw the weapon later. Other players go
 * through here too, KiView.own rules them out.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.util.PlayerEffectQueue", remap = false)
public abstract class KiQueueMixin {
    @Inject(method = "addWeapon", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$kiWeapon(AbstractClientPlayer player, @Coerce Object model, PoseStack pose, String type,
                                           float[] color, float partialTick, int light, CallbackInfo ci) {
        float view = KiView.scale();
        if (view >= 1 || !KiView.own(player)) return;
        if (view <= 0) {
            ci.cancel();
            return;
        }
        pose.pushPose();
        // The claw lance is turned and moved forward afterwards by DragonMineZ: its hand is not in the same place.
        if ("clawlance".equalsIgnoreCase(type)) KiView.shrink(pose, 0.092f, 1.209f, -0.522f);
        else KiView.shrink(pose, 6 / 16f, 14 / 16f, 0);
    }

    @Inject(method = "addWeapon", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$kiWeaponEnd(AbstractClientPlayer player, @Coerce Object model, PoseStack pose, String type,
                                              float[] color, float partialTick, int light, CallbackInfo ci) {
        // Same conditions as at the start; a hidden weapon is cancelled and does not get here.
        float view = KiView.scale();
        if (view > 0 && view < 1 && KiView.own(player)) pose.popPose();
    }
}
