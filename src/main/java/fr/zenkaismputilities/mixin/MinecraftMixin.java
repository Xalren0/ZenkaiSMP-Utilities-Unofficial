package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.travel.ServerPack;
import net.minecraft.client.Minecraft;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** The server pack does not follow the player in single player. */
    @Inject(method = "doWorldLoad", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$solo(String name, LevelStorageSource.LevelStorageAccess level, PackRepository packs, WorldStem stem,
                                boolean fresh, CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (ServerPack.leave(() -> mc.doWorldLoad(name, level, packs, stem, fresh))) ci.cancel();
    }
}
