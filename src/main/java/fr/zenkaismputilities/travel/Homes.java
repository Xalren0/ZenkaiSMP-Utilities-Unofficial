package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.Settings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Homes of the player, for the wheel. /homes is sent automatically on connection, then after each /sethome and /delhome; its answer is
 * read and not shown in the chat. A /homes written by the player is shown normally, and it is read too.
 */
public final class Homes {
    private Homes() {}

    /** Requests without an answer before giving up, ticks between two, and ticks left to the server to apply /sethome. */
    private static final int TRIES = 3, ANSWER = 100, CHANGE = 40, REFUSED = 600;
    private static final long FRESH_MS = 600_000;
    /** Ticks before the next request, -1 when nothing is expected. */
    private static int wait = -1, tries;
    /** Our /homes is waiting for its answer: it will be hidden. */
    private static boolean quiet, sending;
    private static long answered;

    public static List<String> list() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        return Settings.get().travel.homes.computeIfAbsent(id, k -> new ArrayList<>());
    }

    private static boolean here(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        return server != null && ServerPack.zenkai(server);
    }

    private static void later(int ticks) {
        wait = ticks;
        tries = 0;
    }

    public static void tick(Minecraft mc) {
        if (wait < 0 || mc.player == null || --wait > 0) return;
        // In a dungeon, the server refuses /homes and says so in the chat on each attempt: we wait for the exit.
        if (!Busy.settled() || Busy.dungeon()) {
            wait = 1;
            return;
        }
        wait = -1;
        if (!Settings.get().wheel.wheelHomes || !here(mc)) return;
        // Commands arrive right after the player: the request goes as soon as the server announces the homes.
        var commands = mc.player.connection.getCommands().getRoot();
        if (commands.getChild("homes") == null && commands.getChild("home") == null) {
            wait = 1;
            return;
        }
        if (++tries > TRIES) {
            quiet = false;
            return;
        }
        quiet = sending = true;
        mc.player.connection.sendCommand("homes");
        sending = false;
        wait = ANSWER * tries;
    }

    /** Any command of the player, without the slash. */
    public static void sent(String command) {
        if (sending || !Settings.get().wheel.wheelHomes) return;
        if (HomeLogic.changes(command)) later(CHANGE);
        else if (HomeLogic.lists(command)) quiet = false;
    }

    /** The switch has just been turned on, or the list is empty when the wheel opens. */
    public static void refresh() {
        if (wait < 0) later(1);
    }

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        quiet = false;
        // Changing lobby is a connection too: the list, still fresh, is enough.
        if (answered == 0 || System.currentTimeMillis() - answered > FRESH_MS) later(1);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!Settings.get().wheel.wheelHomes || !here(Minecraft.getInstance())) return;
        String line = event.getMessage().getString();
        // Dungeon not recognised yet: this refusal answers our request, which will go again later without insisting.
        if (quiet && event.isSystem() && HomeLogic.refused(line)) {
            event.setCanceled(true);
            quiet = false;
            later(REFUSED);
            return;
        }
        List<String> names = event.isSystem() ? HomeLogic.names(line) : null;
        if (names == null) {
            learn(line);
            return;
        }
        List<String> known = list();
        known.clear();
        known.addAll(names);
        answered = System.currentTimeMillis();
        wait = -1;
        if (quiet) event.setCanceled(true);
        quiet = false;
    }

    static void learn(String line) {
        HomeLogic.Change change = HomeLogic.read(line);
        if (change == null) return;
        List<String> known = list();
        if (known.contains(change.name()) == change.exists()) return;
        if (change.exists()) known.add(change.name());
        else known.remove(change.name());
        // The server list has the last word.
        later(5);
    }
}
