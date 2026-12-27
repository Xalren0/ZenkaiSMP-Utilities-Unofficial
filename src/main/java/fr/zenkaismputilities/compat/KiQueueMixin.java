package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.KiView;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Arme de ki de la première personne animée (corps entier) : DragonMineZ copie ici la place du bras pour dessiner
 * l'arme plus tard. Les autres joueurs passent aussi par là, KiView.own les écarte.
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
        // La griffe-lance est tournée et avancée après coup par DragonMineZ : sa main n'est pas au même endroit.
        if ("clawlance".equalsIgnoreCase(type)) KiView.shrink(pose, 0.092f, 1.209f, -0.522f);
        else KiView.shrink(pose, 6 / 16f, 14 / 16f, 0);
    }

    @Inject(method = "addWeapon", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$kiWeaponEnd(AbstractClientPlayer player, @Coerce Object model, PoseStack pose, String type,
                                              float[] color, float partialTick, int light, CallbackInfo ci) {
        // Mêmes conditions qu'au début ; une arme cachée est annulée et ne passe pas ici.
        float view = KiView.scale();
        if (view > 0 && view < 1 && KiView.own(player)) pose.popPose();
    }
}
