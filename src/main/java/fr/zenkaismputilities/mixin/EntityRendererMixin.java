package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.hud.NameTags;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Name above a player: last place shared by everything that draws it. Before ZenkaiExtra, which replaces this drawing. */
@Mixin(value = EntityRenderer.class, priority = 500)
public abstract class EntityRendererMixin {
    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void zenkaismp$hide(Entity entity, Component name, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (NameTags.hidden(entity) || name != null && !name.getString().isEmpty() && NameTags.nothing(NameTags.cut(name, entity))
                && NameTags.hidesTitle()) ci.cancel();
    }

    @ModifyVariable(method = "renderNameTag",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"),
            argsOnly = true, require = 0)
    private Component zenkaismp$cut(Component name, Entity entity) {
        return NameTags.cut(name, entity);
    }
}
