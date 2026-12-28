package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Le bouton USE TICKET de la fenêtre des timerifts dépense un ticket en un clic. Sa demande est arrêtée ici, une grande
 * fenêtre demande confirmation, et la demande d'origine ne part que si le joueur dit oui.
 */
public final class RiftTicket {
    private RiftTicket() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.";
    private static boolean searched, passing;
    private static Class<?> type;
    private static Field ticket, rift;
    private static Object held;
    private static Screen menu;

    private static void search() {
        searched = true;
        try {
            Class<?> found = Class.forName(EXTRA + "common.zenkai.net.RiftActionC2S");
            ticket = found.getField("usarTicket");
            rift = found.getField("riftId");
            type = found;
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Time rift tickets of ZenkaiExtra changed, no confirmation", e);
        }
    }

    /** Chaque envoi de ZenkaiExtra passe par ici : vrai pour l'arrêter. */
    public static boolean holds(Object message) {
        if (!searched) search();
        if (passing || message == null || message.getClass() != type || !Settings.get().riftTicketAsk) return false;
        try {
            if (!ticket.getBoolean(message)) return false;
        } catch (IllegalAccessException e) {
            return false;
        }
        held = message;
        menu = Minecraft.getInstance().screen;
        return true;
    }

    /** Au tick suivant : le menu se ferme juste après son clic, et fermerait aussi notre fenêtre. */
    static void tick(Minecraft mc) {
        if (held == null) return;
        Object message = held;
        held = null;
        if (mc.player != null) mc.setScreen(new TicketScreen(menu, name(message), tickets(), () -> send(message)));
        menu = null;
    }

    private static void send(Object message) {
        passing = true;
        try {
            Method send = Class.forName(EXTRA + "common.zenkai.net.ZenkaiNet").getMethod("sendToServer", Object.class);
            send.invoke(null, message);
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Time rift ticket not sent", e);
        } finally {
            passing = false;
        }
    }

    private static String name(Object message) {
        try {
            String id = (String) rift.get(message);
            for (Object entry : (List<?>) Reflect.get(menu, "entries")) {
                if (id.equals(entry.getClass().getMethod("riftId").invoke(entry))) return ChatLogic.plain((String) entry.getClass().getMethod("name").invoke(entry));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.info("Time rift name unreadable");
        }
        return "";
    }

    /** Tickets restants, ou -1. */
    private static int tickets() {
        try {
            return (int) Reflect.get(menu, "tickets");
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }
}
