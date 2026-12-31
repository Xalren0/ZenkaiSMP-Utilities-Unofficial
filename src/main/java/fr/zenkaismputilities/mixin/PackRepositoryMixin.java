package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.travel.ServerPack;
import java.util.List;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** First resource load, when the game starts. */
@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {
    @Inject(method = "openAllSelected", at = @At("HEAD"), require = 0)
    private void zenkaismp$start(CallbackInfoReturnable<List<?>> cir) {
        ServerPack.start((PackRepository) (Object) this);
    }
}
