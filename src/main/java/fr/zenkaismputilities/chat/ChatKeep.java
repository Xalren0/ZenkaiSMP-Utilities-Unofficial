package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.mixin.ChatAccess;
import fr.zenkaismputilities.travel.ServerPack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * The chat survives lobby changes. For the game, going from one ZenkaiSMP server to another is a disconnection, which cleared everything.
 * Messages also stay after a return to the menu, without ever mixing with single player or another server.
 */
public final class ChatKeep {
    private ChatKeep() {}

    /** The chat in memory comes from ZenkaiSMP. Only changes when entering a world. */
    private static boolean zenkai;
    /** Set aside while the player is elsewhere. */
    private static List<GuiMessage> saved = List.of();

    /** True when the game must not clear the chat on leaving the world. */
    public static boolean on() {
        return zenkai && Settings.get().chat.keepChat;
    }

    static void forget() {
        saved = List.of();
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ChatSave.save();
    }

    /** Before any message of the new server. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft mc = Minecraft.getInstance();
        boolean before = zenkai;
        zenkai = ServerPack.zenkai(mc.getCurrentServer());
        if (before == zenkai) return;
        ChatComponent chat = mc.gui.getChat();
        List<GuiMessage> messages = ((ChatAccess) chat).zenkaismp$messages();
        if (zenkai) {
            messages.clear();
            messages.addAll(saved);
            saved = List.of();
            ChatSave.restore(mc, messages);
        } else {
            saved = new ArrayList<>(messages);
            messages.clear();
        }
        chat.rescaleChat();
    }
}
