package fr.zenkaismputilities.compat.fast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * CompatPlugin replaces {@code orElse(new StatsData(player))} with SpareStats here: the fallback character is only created when it is
 * used.
 */
@Pseudo
@Mixin(targets = {"com.dragonminez.client.render.DMZPlayerRenderer", "com.dragonminez.client.render.DMZRenderHand",
        "com.dragonminez.client.render.layer.DMZCustomArmorLayer",
        "com.dragonminez.client.render.layer.DMZRacePartsLayer", "com.dragonminez.client.render.layer.DMZSkinLayer",
        "com.dragonminez.client.render.layer.DMZThirdPartyLayerForwarder"}, remap = false)
public abstract class SpareStatsMixin {}
