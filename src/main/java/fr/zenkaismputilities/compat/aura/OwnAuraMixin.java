package fr.zenkaismputilities.compat.aura;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.AuraView;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player's own aura in first person: only the drawing is skipped, the aura keeps evolving for third person. Before the ZenkaiExtra
 * additions (priority 1000), to leave nothing half started.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraRenderer", remap = false, priority = 900)
public abstract class OwnAuraMixin {
    @Inject(method = "executeAuraShaderDraw", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$aura(Player player, @Coerce Object data, @Coerce Object layer, PoseStack pose, Minecraft mc,
                                       Matrix4f projection, Vec3 offset, float partialTick, float alpha, boolean first, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }

    /** The ring on the ground. */
    @Inject(method = "renderShaderPulseAura", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$ring(Player player, @Coerce Object data, @Coerce Object layer, PoseStack pose, Minecraft mc,
                                       Matrix4f projection, float partialTick, float alpha, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }

    /** The sparks. */
    @Inject(method = "renderSparksImpl", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sparks(Player player, Matrix4f base, PoseStack pose, Matrix4f projection, float partialTick,
                                         boolean first, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }
}
