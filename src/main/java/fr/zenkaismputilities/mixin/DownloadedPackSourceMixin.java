package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.ServerPack;
import net.minecraft.SharedConstants;
import net.minecraft.client.resources.DownloadedPackSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;
import java.net.URL;
import java.util.concurrent.CompletableFuture;

/** Pack du serveur gardé d'une connexion à l'autre (voir ServerPack). */
@Mixin(DownloadedPackSource.class)
public abstract class DownloadedPackSourceMixin implements ServerPack.Holder {
    @Shadow
    private Pack serverPack;

    @Override
    public boolean zenkaismp$attach(File file) {
        // Même pack que celui de setServerPack, sans le rechargement.
        Pack.ResourcesSupplier supplier = new FilePackResources.FileResourcesSupplier(file, false);
        Pack.Info info = Pack.readPackInfo("server", supplier, SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES));
        if (info == null) return false;
        serverPack = Pack.create("server", Component.translatable("resourcePack.server.name"), true, supplier, info,
                Pack.Position.TOP, true, PackSource.SERVER);
        return true;
    }

    @Override
    public boolean zenkaismp$filled() {
        return serverPack != null;
    }

    @Inject(method = "downloadAndSelectResourcePack", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$same(URL url, String hash, boolean required, CallbackInfoReturnable<CompletableFuture<?>> cir) {
        if (ServerPack.same(hash)) cir.setReturnValue(CompletableFuture.completedFuture(null));
        else ServerPack.changing();
    }

    @Inject(method = "downloadAndSelectResourcePack", at = @At("RETURN"), require = 0)
    private void zenkaismp$follow(URL url, String hash, boolean required, CallbackInfoReturnable<CompletableFuture<?>> cir) {
        ServerPack.follow(url, hash, cir.getReturnValue());
    }

    @Inject(method = "clearServerPack", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$keep(CallbackInfoReturnable<CompletableFuture<?>> cir) {
        if (ServerPack.keep()) cir.setReturnValue(CompletableFuture.completedFuture(null));
    }

    /** Un monde solo pose son propre pack à la place. */
    @Inject(method = "setServerPack", at = @At("HEAD"), require = 0)
    private void zenkaismp$solo(File file, PackSource source, CallbackInfoReturnable<CompletableFuture<?>> cir) {
        if (source == PackSource.WORLD) ServerPack.changing();
    }
}
