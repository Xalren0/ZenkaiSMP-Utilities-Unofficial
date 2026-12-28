package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Éclairs des sorts (Neo Tri-Beam...) et des auras : DragonMineZ coupait la profondeur avec un shader, on les voyait à travers les murs. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.LightningBoltRenderer", remap = false)
public abstract class SparkDepthMixin {
    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableDepthTest()V"))
    private static void zenkaismp$depth() {
        ShaderView.solidBlocks();
    }
}
