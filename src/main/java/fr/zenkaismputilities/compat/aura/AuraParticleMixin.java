package fr.zenkaismputilities.compat.aura;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.AuraView;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Rocks and dust of an aura: not drawn when its player does not want them, even those already in the air. */
@Pseudo
@Mixin(targets = {"com.dragonminez.common.init.particles.RockParticle", "com.dragonminez.common.init.particles.DustParticle"}, remap = false)
public abstract class AuraParticleMixin extends TextureSheetParticle {
    @Unique private final Player zenkaismp$owner = AuraView.making();
    @Unique private final boolean zenkaismp$rock = AuraView.makingRocks();

    private AuraParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        if (zenkaismp$owner != null && ((zenkaismp$rock ? AuraView.noRocks(zenkaismp$owner) : AuraView.noDust(zenkaismp$owner))
                || AuraView.hidden(zenkaismp$owner))) return;
        super.render(buffer, camera, partialTick);
    }
}
