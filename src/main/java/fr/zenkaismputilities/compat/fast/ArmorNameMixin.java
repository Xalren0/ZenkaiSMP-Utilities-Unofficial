package fr.zenkaismputilities.compat.fast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Name of an armour texture, rebuilt for each piece on every frame: same letters, without String.format. */
@Pseudo
@Mixin(targets = {"software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer", "net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer"},
        remap = false)
public abstract class ArmorNameMixin {
    @Redirect(method = {"getVanillaArmorResource", "getArmorResource"}, require = 0, remap = false,
            at = @At(value = "INVOKE", target = "Ljava/lang/String;format(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;"))
    private String zenkaismp$name(String format, Object[] parts) {
        if (!format.equals("%s:textures/models/armor/%s_layer_%d%s.png") || parts.length != 4) return String.format(format, parts);
        return parts[0] + ":textures/models/armor/" + parts[1] + "_layer_" + parts[2] + parts[3] + ".png";
    }
}
