package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.chat.ChatKeep;
import fr.zenkaismputilities.chat.ChatSelect;
import fr.zenkaismputilities.chat.ChatTabs;
import fr.zenkaismputilities.chat.ChatTime;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudLayout;
import fr.zenkaismputilities.market.ListingBook;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Game chat: clicks and hovers follow the moved chat, longer history, tabs and selection. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    private static final String ADD =
            "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;ILnet/minecraft/client/GuiMessageTag;Z)V";

    @Shadow @Final
    private List<GuiMessage> allMessages;

    @Shadow @Final
    private List<GuiMessage.Line> trimmedMessages;

    /** 100 in the game: first the displayed lines (a long message takes several), then the messages. */
    @ModifyConstant(method = ADD, constant = @Constant(intValue = 100, ordinal = 0), require = 0)
    private int zenkaismp$lines(int most) {
        return Settings.get().chat.chatHistory * 3;
    }

    @ModifyConstant(method = ADD, constant = @Constant(intValue = 100, ordinal = 1), require = 0)
    private int zenkaismp$messages(int most) {
        // The choice is made here: the game itself can only remove the oldest one.
        ChatTabs.trim(allMessages);
        return Integer.MAX_VALUE;
    }

    /** A message of another tab is kept, without being displayed. */
    @Inject(method = ADD, at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$tab(Component message, MessageSignature signature, int time, GuiMessageTag tag, boolean again, CallbackInfo ci) {
        if (!again) ChatTime.stamp(message);
        if (ChatTabs.shows(message, time, again)) return;
        ci.cancel();
        if (again) return;
        allMessages.add(0, new GuiMessage(time, message, signature, tag));
        ChatTabs.trim(allMessages);
    }

    /** Only the displayed lines receive the time, not the kept message. */
    @ModifyArg(method = ADD, index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"))
    private FormattedText zenkaismp$time(FormattedText message) {
        return ChatTime.shown(message);
    }

    @Inject(method = ADD, at = @At("TAIL"), require = 0)
    private void zenkaismp$listing(Component message, MessageSignature signature, int time, GuiMessageTag tag, boolean again,
            CallbackInfo ci) {
        ListingBook.added(message, trimmedMessages);
    }

    /** True: the game leaves the world. F3 + D passes false and always clears the chat. */
    @Inject(method = "clearMessages(Z)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$keep(boolean leaving, CallbackInfo ci) {
        if (!leaving || !ChatKeep.on()) return;
        Minecraft.getInstance().getChatListener().clearQueue();
        ci.cancel();
    }

    @Inject(method = "refreshTrimmedMessage()V", at = @At("HEAD"), require = 0)
    private void zenkaismp$replay(CallbackInfo ci) {
        ChatTabs.replay();
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;III)V", at = @At("TAIL"), require = 0)
    private void zenkaismp$selection(GuiGraphics g, int ticks, int mouseX, int mouseY, CallbackInfo ci) {
        ChatSelect.draw(g, (ChatComponent) (Object) this);
    }

    @ModifyVariable(method = "screenToChatX(D)D", at = @At("HEAD"), argsOnly = true, require = 0)
    private double zenkaismp$x(double x) {
        return HudLayout.chatX(x);
    }

    @ModifyVariable(method = "screenToChatY(D)D", at = @At("HEAD"), argsOnly = true, require = 0)
    private double zenkaismp$y(double y) {
        return HudLayout.chatY(y);
    }

    @ModifyVariable(method = "handleChatQueueClicked(DD)Z", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double zenkaismp$queueX(double x) {
        return HudLayout.chatX(x);
    }

    @ModifyVariable(method = "handleChatQueueClicked(DD)Z", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private double zenkaismp$queueY(double y) {
        return HudLayout.chatY(y);
    }
}
