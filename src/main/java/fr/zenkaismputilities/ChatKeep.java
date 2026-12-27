package fr.zenkaismputilities;

import fr.zenkaismputilities.mixin.ChatAccess;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Le chat survit aux changements de lobby. Pour le jeu, passer d'un serveur à l'autre de ZenkaiSMP est une déconnexion :
 * il vidait tout. Les messages restent aussi après un retour au menu, sans jamais se mélanger avec le solo ou un autre serveur.
 */
public final class ChatKeep {
    private ChatKeep() {}

    /** Le chat en mémoire vient de ZenkaiSMP. Ne change qu'à l'arrivée dans un monde. */
    private static boolean zenkai;
    /** Mis de côté pendant que le joueur est ailleurs. */
    private static List<GuiMessage> saved = List.of();

    /** Vrai si le jeu ne doit pas vider le chat en quittant le monde. */
    public static boolean on() {
        return zenkai && Settings.get().keepChat;
    }

    /** Avant tout message du nouveau serveur. */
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
        } else {
            saved = new ArrayList<>(messages);
            messages.clear();
        }
        chat.rescaleChat();
    }
}
