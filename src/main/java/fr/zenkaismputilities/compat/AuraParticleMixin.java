package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.AuraView;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Pierres et poussière d'une aura : non dessinées si le joueur n'en veut pas, même celles déjà en l'air. */
@Pseudo
@Mixin(targets = {"com.dragonminez.common.init.particles.RockParticle", "com.dragonminez.common.init.particles.DustParticle"}, remap = false)
public abstract class AuraParticleMixin extends TextureSheetParticle {
    @Unique private final Player zenkaismp$owner = AuraView.making;
    @Unique private final boolean zenkaismp$rock = AuraView.makingRocks;

    private AuraParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (zenkaismp$owner != null && ((zenkaismp$rock ? AuraView.noRocks() : AuraView.noDust()) || AuraView.hidden(zenkaismp$owner))) return;
        super.render(buffer, camera, partialTick);
    }
}
