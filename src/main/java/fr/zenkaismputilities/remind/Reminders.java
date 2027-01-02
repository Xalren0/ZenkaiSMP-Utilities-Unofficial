package fr.zenkaismputilities.remind;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.Banner;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/** Reminders of the player, in the banner of the Senzuwarma. Nothing is sent to the server. */
public final class Reminders {
    private Reminders() {}

    private static final long CALM_MS = 10_000;
    private static boolean awake;
    private static int ticks;
    private static boolean waiting;

    static List<Reminder> all() {
        return Settings.get().general.reminders;
    }

    /** Hits are only watched when needed. */
    public static boolean watching() {
        return waiting;
    }

    public static void tick(Minecraft mc) {
        if (++ticks % 10 != 0 || mc.player == null || mc.level == null) return;
        long now = System.currentTimeMillis();
        if (!awake) ReminderLogic.wake(all(), now);
        awake = true;
        Reminder due = ReminderLogic.due(all(), now);
        boolean first = due != null && !waiting;
        waiting = due != null;
        // The first time, a fight may have been going on without being watched.
        if (due == null || first || Banner.showing() || !Popup.room(mc) || mc.getOverlay() != null || Busy.now(mc) || !Busy.settled()
                || Announce.sinceHit() < CALM_MS) return;
        ReminderLogic.told(due, now);
        waiting = false;
        Settings.get().save();
        show(due);
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t("Reminder: %s").formatted(due.text)).withStyle(ChatFormatting.YELLOW), false);
    }

    static void show(Reminder r) {
        String[] lines = ReminderLogic.lines(r.text);
        Banner.show(r.icon, lines[0], lines[1], r.repeat ? L.t("Your reminder, every %s").formatted(ReminderLogic.time(r.minutes))
                : L.t("Your reminder"));
    }

    /** Added and counting, or null when the list is full. */
    static Reminder add(Reminder r) {
        if (all().size() >= ReminderLogic.MAX) return null;
        ReminderLogic.start(r, System.currentTimeMillis());
        all().add(r);
        Settings.get().save();
        return r;
    }

    /** /zmpuremind 20 Collect my crops. */
    public static void typed(String line) {
        Minecraft mc = Minecraft.getInstance();
        Reminder r = ReminderLogic.typed(line);
        String answer = r == null ? L.t("Write a delay in minutes, then your text: %s").formatted("/" + ModCommands.REMIND + " 20 senzu")
                : add(r) == null ? L.t("The list is full.")
                : L.t("Reminder in %s: %s").formatted(ReminderLogic.time(r.minutes), r.text);
        if (mc.player != null) mc.player.displayClientMessage(Ui.text("[Zenkai] " + answer).withStyle(ChatFormatting.YELLOW), false);
    }
}
