package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Homes du joueur, pour la roue. /homes part tout seul à la connexion, puis après chaque /sethome et /delhome ; sa réponse
 * est lue et ne s'affiche pas dans le chat. Un /homes écrit par le joueur s'affiche normalement, et il est lu aussi.
 */
public final class Homes {
    private Homes() {}

    /** Demandes sans réponse avant d'abandonner, ticks entre deux, et ticks laissés au serveur pour appliquer /sethome. */
    private static final int TRIES = 3, ANSWER = 100, CHANGE = 40, REFUSED = 600;
    private static final long FRESH_MS = 600_000;
    /** Ticks avant la prochaine demande, -1 si rien n'est attendu. */
    private static int wait = -1, tries;
    /** Notre /homes attend sa réponse : elle sera cachée. */
    private static boolean quiet, sending;
    private static long answered;

    static List<String> list() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        return Settings.get().homes.computeIfAbsent(id, k -> new ArrayList<>());
    }

    private static boolean here(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        return server != null && ServerPack.zenkai(server);
    }

    private static void later(int ticks) {
        wait = ticks;
        tries = 0;
    }

    static void tick(Minecraft mc) {
        if (wait < 0 || mc.player == null || --wait > 0) return;
        // Dans un donjon, le serveur refuse /homes et le dit dans le chat à chaque essai : on attend la sortie.
        if (!Busy.settled() || Busy.dungeon()) {
            wait = 1;
            return;
        }
        wait = -1;
        if (!Settings.get().wheelHomes || !here(mc)) return;
        // Les commandes arrivent juste après le joueur : la demande part dès que le serveur annonce les homes.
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

    /** Toute commande du joueur, sans la barre. */
    public static void sent(String command) {
        if (sending || !Settings.get().wheelHomes) return;
        if (HomeLogic.changes(command)) later(CHANGE);
        else if (HomeLogic.lists(command)) quiet = false;
    }

    /** L'interrupteur vient d'être activé, ou la liste est vide à l'ouverture de la roue. */
    static void refresh() {
        if (wait < 0) later(1);
    }

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        quiet = false;
        // Changer de lobby est aussi une connexion : la liste encore fraîche suffit.
        if (answered == 0 || System.currentTimeMillis() - answered > FRESH_MS) later(1);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!Settings.get().wheelHomes || !here(Minecraft.getInstance())) return;
        String line = event.getMessage().getString();
        // Donjon pas encore reconnu : ce refus répond à notre demande, elle repartira plus tard sans insister.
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
        // La liste du serveur a le dernier mot.
        later(5);
    }
}
