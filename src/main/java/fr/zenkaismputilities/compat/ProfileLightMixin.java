package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CapeLight;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Effets de /profile autour des joueurs (ailes, disque, couronne...) : avec un shader, ils attendent la fin de l'image (CapeLight). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.social.efeitos.EfeitosNoMundo", remap = false)
public abstract class ProfileLightMixin {
    @Shadow(remap = false)
    private static void desenha(RenderLevelStageEvent event) {}

    @Redirect(method = "aoDesenhar", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/nonopichy/yggdrasilremake/client/zenkai/social/efeitos/EfeitosNoMundo;desenha(Lnet/minecraftforge/client/event/RenderLevelStageEvent;)V"))
    private static void zenkaismp$later(RenderLevelStageEvent event) {
        if (!CapeLight.later(event, ProfileLightMixin::desenha)) desenha(event);
    }
}
