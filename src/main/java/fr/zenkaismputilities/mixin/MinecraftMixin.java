package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.emote.Stunts;
import fr.zenkaismputilities.travel.ServerPack;
import net.minecraft.client.Minecraft;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** The ki of an attack emote follows the clock of the emote. */
    @Inject(method = "getFrameTime", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$moment(CallbackInfoReturnable<Float> cir) {
        float real = cir.getReturnValueF(), shown = Stunts.partial(real);
        if (shown != real) cir.setReturnValue(shown);
    }

    /** The server pack does not follow the player in single player. */
    @Inject(method = "doWorldLoad", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$solo(String name, LevelStorageSource.LevelStorageAccess level, PackRepository packs, WorldStem stem,
                                boolean fresh, CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (ServerPack.leave(() -> mc.doWorldLoad(name, level, packs, stem, fresh))) ci.cancel();
    }
}
