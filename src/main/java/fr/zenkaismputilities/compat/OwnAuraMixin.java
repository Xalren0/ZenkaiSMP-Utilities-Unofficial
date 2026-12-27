package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.AuraView;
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
 * Sa propre aura en première personne : seul le dessin est sauté, l'aura continue d'évoluer pour la troisième personne.
 * Avant les ajouts de ZenkaiExtra (priorité 1000), pour ne rien laisser à moitié commencé.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraRenderer", remap = false, priority = 900)
public abstract class OwnAuraMixin {
    @Inject(method = "executeAuraShaderDraw", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$aura(Player player, @Coerce Object data, @Coerce Object layer, PoseStack pose, Minecraft mc,
                                       Matrix4f projection, Vec3 offset, float partialTick, float alpha, boolean first, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }

    /** L'anneau au sol. */
    @Inject(method = "renderShaderPulseAura", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$ring(Player player, @Coerce Object data, @Coerce Object layer, PoseStack pose, Minecraft mc,
                                       Matrix4f projection, float partialTick, float alpha, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }

    /** Les éclairs. */
    @Inject(method = "renderSparksImpl", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sparks(Player player, Matrix4f base, PoseStack pose, Matrix4f projection, float partialTick,
                                         boolean first, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }
}
