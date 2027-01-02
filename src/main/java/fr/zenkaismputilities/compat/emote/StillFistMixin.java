package fr.zenkaismputilities.compat.emote;

import fr.zenkaismputilities.emote.Stunts;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Dragon Fist and Ozaru Fist tremble on every frame: no longer in a picture whose time is stopped. */
@Pseudo
@Mixin(targets = {"com.dragonminez.client.init.entities.renderer.ki.SPDragonFistRenderer",
        "com.dragonminez.client.init.entities.renderer.ki.SPOzaruFistRenderer"})
public abstract class StillFistMixin {
    @Redirect(method = "render*", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"), require = 0)
    private float zenkaismp$shake(RandomSource random) {
        return Stunts.shake(random.nextFloat());
    }
}
