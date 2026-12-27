package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** CompatPlugin y remplace MemoryStack.stackPush() par FastStack.push(), y compris dans ce qu'Embeddium et Oculus y ont ajouté. */
@Pseudo
@Mixin(targets = {"me.jellysquid.mods.sodium.client.render.immediate.model.BakedModelEncoder", "net.irisshaders.iris.compat.sodium.impl.vertex_format.entity_xhfp.EntityVertex",
        "net.minecraft.client.particle.SingleQuadParticle", "net.minecraft.client.model.geom.ModelPart", "net.minecraft.client.gui.font.glyphs.BakedGlyph"}, remap = false, priority = 2000)
public abstract class StackMixin {}
