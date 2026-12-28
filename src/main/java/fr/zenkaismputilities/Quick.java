package fr.zenkaismputilities;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Couper vite une action automatique : chaque message de ces actions finit par [Désactiver], et /zmpuoff les coupe toutes.
 */
public final class Quick {
    private Quick() {}

    static final String TRAVEL = "travel", EXIT = "exit", JOIN = "join", PARTY = "party", MENTAL = "mental";

    static void say(String text, String what) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String command = "/" + ClientEvents.OFF + " " + what;
        Component link = Ui.text(L.t("[Turn off]", "[Désactiver]")).withStyle(style -> style.withColor(ChatFormatting.RED)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Ui.text(command))));
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + text + " ").append(link), false);
    }

    /** Lien cliqué dans le chat : le jeu l'enverrait au serveur, qui ne connaît pas nos commandes. */
    public static boolean clicked(String command) {
        String[] part = command.split(" ");
        if (!part[0].equals(ClientEvents.OFF)) return false;
        off(part.length > 1 ? part[1] : null);
        return true;
    }

    /** what null : tout. */
    static void off(String what) {
        Settings s = Settings.get();
        List<String> done = new ArrayList<>();
        if (s.fightTravel && (what == null || what.equals(TRAVEL))) {
            s.fightTravel = false;
            MoneyTrip.stop();
            done.add(L.t("Automatic teleport", "Téléportation automatique"));
        }
        if (s.dungeonExit && (what == null || what.equals(EXIT))) {
            s.dungeonExit = false;
            done.add(L.t("Leave finished dungeons", "Quitter les donjons finis"));
        }
        if (s.dungeonParty && (what == null || what.equals(JOIN))) {
            s.dungeonParty = false;
            done.add(L.t("Join my party", "Rejoindre ma party"));
        }
        if (s.dungeonClan && (what == null || what.equals(JOIN))) {
            s.dungeonClan = false;
            done.add(L.t("Join my clan", "Rejoindre mon clan"));
        }
        if (s.partyKeep && (what == null || what.equals(PARTY))) {
            s.partyKeep = false;
            done.add(L.t("Keep my party", "Garder ma party"));
        }
        if (s.mentalAgain && (what == null || what.equals(MENTAL))) {
            s.mentalAgain = false;
            MentalTimer.stop();
            done.add(L.t("Restart mental training", "Relancer le mental training"));
        }
        s.save();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + (done.isEmpty() ? L.t("Already off.", "Déjà désactivé.")
                : L.t("Turned off: %s.", "Désactivé : %s.").formatted(String.join(", ", done)))), false);
    }
}
