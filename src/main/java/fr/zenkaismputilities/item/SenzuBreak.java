package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.Banner;
import fr.zenkaismputilities.ui.Ui;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** TIME TO EAT A SENZUWARMA: after two hours in a row, a silly banner that is also a reminder to stretch and drink. It blocks nothing. */
public final class SenzuBreak {
    private SenzuBreak() {}

    private static final String TOP = "TIME TO EAT", BOTTOM = "A SENZUWARMA";
    private static final long CALM_MS = 10_000;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final BreakLogic LOGIC = new BreakLogic();

    private static double due() {
        Settings s = Settings.get();
        return s.general.senzuBreak ? LOGIC.due(s.general.senzuBreakHours) : 0;
    }

    /** Hits are only watched when needed. */
    public static boolean watching() {
        return due() > 0;
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        LOGIC.play(System.currentTimeMillis());
        double hours = due();
        if (hours == 0 || !Popup.room(mc) || mc.getOverlay() != null || Busy.now(mc) || !Busy.settled()
                || Banner.showing() || Announce.sinceHit() < CALM_MS) return;
        LOGIC.told();
        show(mc, hours);
    }

    static void show(Minecraft mc, double hours) {
        Banner.show("", TOP, BOTTOM, L.t("Stretch, drink some water, look at the time."));
        mc.player.displayClientMessage(Ui.text(TOP + " " + BOTTOM + "! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Ui.text(L.t("%s hours in a row, and it is %s. Stretch, drink some water, rest your eyes. The Ki can wait!")
                        .formatted(BreakLogic.hours(hours), LocalTime.now().format(CLOCK)))
                        .withStyle(style -> style.withColor(ChatFormatting.YELLOW).withBold(false))), false);
    }
}
