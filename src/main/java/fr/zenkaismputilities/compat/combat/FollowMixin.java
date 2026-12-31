package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.combat.Follow;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ZenkaiExtra "FOLLOW" teleport: Follow decides whether the double right click requests it (followMode setting). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.reacoes.FinalizadorClient", remap = false)
public abstract class FollowMixin {
    @Inject(method = "mouse", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$click(InputEvent.MouseButton.Pre event, CallbackInfo ci) {
        Follow.click(event.getButton(), true);
    }

    @Inject(method = "mouse", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$clicked(InputEvent.MouseButton.Pre event, CallbackInfo ci) {
        Follow.click(event.getButton(), false);
    }

    @Inject(method = "alvoDoSeguir", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$choose(Minecraft mc, CallbackInfoReturnable<Entity> cir) {
        if (Follow.refuses()) cir.setReturnValue(null);
    }

    @Inject(method = "desenharSeguir", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$hide(CallbackInfo ci) {
        if (Follow.hidden()) ci.cancel();
    }

    @ModifyConstant(method = "desenharSeguir", constant = @Constant(stringValue = "2x"), require = 0, remap = false)
    private static String zenkaismp$once(String twice) {
        return Follow.key() == null ? twice : "1x";
    }

    @ModifyConstant(method = "desenharSeguir", constant = @Constant(stringValue = "RIGHT CLICK"), require = 0, remap = false)
    private static String zenkaismp$key(String click) {
        String key = Follow.key();
        return key == null ? click : key;
    }
}
