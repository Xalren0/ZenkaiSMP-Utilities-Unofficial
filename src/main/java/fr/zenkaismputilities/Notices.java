package fr.zenkaismputilities;

import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Messages du jeu et du serveur que le joueur ne veut plus voir. */
public final class Notices {
    private Notices() {}

    /** Seule la banderole du chat non vérifié est refusée, les autres passent. */
    @SubscribeEvent
    public static void onToast(ToastAddEvent event) {
        if (Settings.get().hideChatWarning && event.getToast() instanceof SystemToast toast
                && toast.getToken() == SystemToast.SystemToastIds.UNSECURE_SERVER_WARNING) event.setCanceled(true);
    }

    /** Titre rouge pour l'histoire, bleu pour les missions secondaires. */
    public static boolean hidesQuest(int headerColor) {
        boolean story = (headerColor >> 16 & 255) > (headerColor & 255);
        return story ? Settings.get().hideStoryQuest : Settings.get().hideSideQuest;
    }

    public static boolean hidesMissionsHint() {
        return Settings.get().hideMissionsHint;
    }

    public static boolean hidesMissionsBook() {
        return Settings.get().hideMissionsBook;
    }
}
