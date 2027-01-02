package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Messages from the game and the server that the player no longer wants to see. */
public final class Notices {
    private Notices() {}

    /** Only the unverified chat banner is refused, the others go through. */
    @SubscribeEvent
    public static void onToast(ToastAddEvent event) {
        if (Settings.get().chat.hideChatWarning && event.getToast() instanceof SystemToast toast
                && toast.getToken() == SystemToast.SystemToastIds.UNSECURE_SERVER_WARNING) event.setCanceled(true);
    }

    /** Red title for the story, blue for side missions. */
    public static boolean hidesQuest(int headerColor) {
        boolean story = (headerColor >> 16 & 255) > (headerColor & 255);
        return story ? Settings.get().hud.hideStoryQuest : Settings.get().hud.hideSideQuest;
    }

    public static boolean hidesMissionsHint() {
        return Settings.get().hud.hideMissionsHint;
    }

    public static boolean hidesMissionsBook() {
        return Settings.get().hud.hideMissionsBook;
    }
}
