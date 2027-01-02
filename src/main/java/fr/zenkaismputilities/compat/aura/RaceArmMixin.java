package fr.zenkaismputilities.compat.aura;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.ArmAtlas;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arm in first person of the Hakaishin, just before its outfit: DragonMineZ only drew the outfit (ArmAtlas). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZRenderHand", remap = false)
public abstract class RaceArmMixin {
    @Inject(method = "renderDbzArmor", require = 0, remap = false, at = @At("HEAD"))
    private void zenkaismp$arm(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, ModelPart arm, CallbackInfo ci) {
        ArmAtlas.draw(pose, buffer, light, player, arm);
    }
}
