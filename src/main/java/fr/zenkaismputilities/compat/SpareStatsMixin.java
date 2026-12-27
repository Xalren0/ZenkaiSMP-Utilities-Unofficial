package fr.zenkaismputilities.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** CompatPlugin y remplace {@code orElse(new StatsData(player))} par SpareStats : le personnage de secours n'est créé que s'il sert. */
@Pseudo
@Mixin(targets = {"com.dragonminez.client.render.DMZPlayerRenderer", "com.dragonminez.client.render.DMZRenderHand", "com.dragonminez.client.render.layer.DMZCustomArmorLayer",
        "com.dragonminez.client.render.layer.DMZRacePartsLayer", "com.dragonminez.client.render.layer.DMZSkinLayer", "com.dragonminez.client.render.layer.DMZThirdPartyLayerForwarder"}, remap = false)
public abstract class SpareStatsMixin {}
