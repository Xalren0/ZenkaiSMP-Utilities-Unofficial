package fr.zenkaismputilities.compat.shader;

import fr.zenkaismputilities.render.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Sparks of techniques (Neo Tri-Beam...) and auras: DragonMineZ turned depth off with a shader, so they were visible through walls. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.LightningBoltRenderer", remap = false)
public abstract class SparkDepthMixin {
    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableDepthTest()V"))
    private static void zenkaismp$depth() {
        ShaderView.solidBlocks();
    }
}
