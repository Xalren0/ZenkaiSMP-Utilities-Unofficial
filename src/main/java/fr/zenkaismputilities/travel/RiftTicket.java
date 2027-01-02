package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.Senzuwarma;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Entering a time rift or the Money Tournament: the USE TICKET button spends a ticket in one click, and a player without Senzu Beans
 * loses their fight. The request is stopped here, one large window asks for confirmation (both reasons together when needed), and the
 * original request only goes when the player says yes. A teleport of the mod only leads to the door: it is never stopped.
 */
public final class RiftTicket {
    private RiftTicket() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.";
    private static boolean searched, passing;
    private static Class<?> type, money;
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
        try {
            money = Class.forName(EXTRA + "common.zenkai.net.VovoActionC2S");
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Money Tournament of ZenkaiExtra changed, no confirmation", e);
        }
    }

    /** Every request from ZenkaiExtra goes through here: true to stop it. */
    public static boolean holds(Object message) {
        if (!searched) search();
        if (passing || message == null || message.getClass() != type && message.getClass() != money
                || !(spends(message) && Settings.get().travel.riftTicketAsk) && fewBeans() < 0) return false;
        held = message;
        menu = Minecraft.getInstance().screen;
        return true;
    }

    private static boolean spends(Object message) {
        try {
            return message.getClass() == type && ticket.getBoolean(message);
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    /** Senzu Beans on the player when that is too few, -1 when there is nothing to say. */
    private static int fewBeans() {
        Settings s = Settings.get();
        Minecraft mc = Minecraft.getInstance();
        if (!s.travel.senzuAsk || mc.player == null) return -1;
        int beans = Senzuwarma.carried(mc.player);
        return beans < s.travel.senzuMin ? beans : -1;
    }

    /** On the next tick: the menu closes right after its click, and would close our window too. */
    public static void tick(Minecraft mc) {
        if (held == null) return;
        Object message = held;
        held = null;
        if (mc.player != null) mc.setScreen(new TicketScreen(menu, name(message),
                spends(message) && Settings.get().travel.riftTicketAsk, tickets(), fewBeans(), () -> send(message)));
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
        if (message.getClass() == money) return menu == null ? "" : menu.getTitle().getString();
        try {
            String id = (String) rift.get(message);
            for (Object entry : (List<?>) Reflect.get(menu, "entries")) {
                if (id.equals(entry.getClass().getMethod("riftId").invoke(entry)))
                    return ChatLogic.plain((String) entry.getClass().getMethod("name").invoke(entry));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.info("Time rift name unreadable");
        }
        return "";
    }

    /** Tickets left, or -1. */
    private static int tickets() {
        try {
            return (int) Reflect.get(menu, "tickets");
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }
}
