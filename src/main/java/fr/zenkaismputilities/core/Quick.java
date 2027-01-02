package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.combat.MentalTimer;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Quickly turn off an automatic action: each message of these actions ends with [Disable], and /zmpuoff turns them all off. */
public final class Quick {
    private Quick() {}

    public static final String TRAVEL = "travel", EXIT = "exit", JOIN = "join", PARTY = "party", MENTAL = "mental", UPDATE = "update";

    public static void say(String text, String what) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String command = "/" + ModCommands.OFF + " " + what;
        Component link = Ui.text(L.t("[Turn off]")).withStyle(style -> style.withColor(ChatFormatting.RED)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Ui.text(command))));
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + text + " ").append(link), false);
    }

    /** Link clicked in the chat: the game would send it to the server, which does not know our commands. */
    public static boolean clicked(String command) {
        String[] part = command.split(" ");
        if (!part[0].equals(ModCommands.OFF)) return false;
        off(part.length > 1 ? part[1] : null);
        return true;
    }

    /** what null: every automatic action. The reminder of new versions does nothing by itself: it is only turned off by its own link. */
    public static void off(String what) {
        Settings s = Settings.get();
        List<String> done = new ArrayList<>();
        if (s.combat.fightTravel && (what == null || what.equals(TRAVEL))) {
            s.combat.fightTravel = false;
            MoneyTrip.stop();
            done.add(L.t("Automatic teleport"));
        }
        if (s.travel.dungeonExit && (what == null || what.equals(EXIT))) {
            s.travel.dungeonExit = false;
            done.add(L.t("Leave finished dungeons"));
        }
        if (s.travel.dungeonParty && (what == null || what.equals(JOIN))) {
            s.travel.dungeonParty = false;
            done.add(L.t("Join my party"));
        }
        if (s.travel.dungeonClan && (what == null || what.equals(JOIN))) {
            s.travel.dungeonClan = false;
            done.add(L.t("Join my clan"));
        }
        if (s.travel.partyKeep && (what == null || what.equals(PARTY))) {
            s.travel.partyKeep = false;
            done.add(L.t("Keep my party"));
        }
        if (s.combat.mentalAgain && (what == null || what.equals(MENTAL))) {
            s.combat.mentalAgain = false;
            MentalTimer.stop();
            done.add(L.t("Restart mental training"));
        }
        if (s.general.updateNotice && UPDATE.equals(what)) {
            s.general.updateNotice = false;
            done.add(L.t("Tell me about new versions"));
        }
        s.save();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + (done.isEmpty() ? L.t("Already off.")
                : L.t("Turned off: %s.").formatted(String.join(", ", done)))), false);
    }
}
