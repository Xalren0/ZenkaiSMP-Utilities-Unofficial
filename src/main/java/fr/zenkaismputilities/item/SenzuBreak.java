package fr.zenkaismputilities.item;

import com.mojang.math.Axis;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** TIME TO EAT A SENZUWARMA: after two hours in a row, a silly banner that is also a reminder to stretch and drink. It blocks nothing. */
public final class SenzuBreak {
    private SenzuBreak() {}

    private static final String TOP = "TIME TO EAT", BOTTOM = "A SENZUWARMA";
    private static final double SHOWN = 8;
    private static final long CALM_MS = 10_000;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final BreakLogic LOGIC = new BreakLogic();
    private static double elapsed = -1;
    private static long last;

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
                || Announce.sinceHit() < CALM_MS) return;
        LOGIC.told();
        show(mc, hours);
    }

    static void show(Minecraft mc, double hours) {
        elapsed = 0;
        last = System.nanoTime();
        Sfx.play(Sfx.Slot.ALERT);
        mc.player.displayClientMessage(Ui.text(TOP + " " + BOTTOM + "! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Ui.text(L.t("%s hours in a row, and it is %s. Stretch, drink some water, rest your eyes. The Ki can wait!")
                        .formatted(BreakLogic.hours(hours), LocalTime.now().format(CLOCK)))
                        .withStyle(style -> style.withColor(ChatFormatting.YELLOW).withBold(false))), false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (elapsed < 0 || mc.player == null || PhotoMode.active()) return;
        long now = System.nanoTime();
        elapsed += Math.min(0.1, (now - last) / 1.0e9);
        last = now;
        // Window in the background: the banner stays until the player returns.
        if (!mc.isWindowActive()) elapsed = Math.min(elapsed, 1);
        if (elapsed >= SHOWN) elapsed = -1;
        else if (!Announce.invisible()) draw(event.getGuiGraphics());
    }

    private static void draw(GuiGraphics g) {
        double in = Math.min(1, elapsed / 0.45), out = Math.min(1, (SHOWN - elapsed) / 0.35);
        // Goes a little too far, then settles.
        double back = in - 1, k = (1 + 2.7 * back * back * back + 1.7 * back * back) * out;
        if (k <= 0.02) return;
        float scale = (float) (k * Announce.scale() * Math.min(1.3, (g.guiWidth() - 24) / 250.0));
        boolean ours = HudEraser.beginOwn();
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() * 0.27f, 300);
        g.pose().scale(scale, scale, 1);
        for (int side = -1; side <= 1; side += 2) {
            g.pose().pushPose();
            g.pose().translate(side * 99, -Math.abs(Math.sin(elapsed * 4 + side)) * 9, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees((float) Math.sin(elapsed * 4 + side) * 14));
            Senzuwarma.draw(g, Senzuwarma.meal(), -18, -18, 36);
            g.pose().popPose();
        }
        g.pose().translate(0, 0, 200);
        // From orange to yellow, like the grill.
        int color = 0xFF000000 | Mth.lerpInt((float) (0.5 + 0.5 * Math.sin(elapsed * 6)), 0x8C, 0xE0) << 8 | 0xFF0020;
        g.pose().pushPose();
        g.pose().scale(1.6f, 1.6f, 1);
        Ui.center(g, TOP, 0, -13, 400, color);
        Ui.center(g, BOTTOM, 0, -2, 400, color);
        g.pose().popPose();
        Ui.center(g, L.t("Stretch, drink some water, look at the time."), 0, 20, 400, 0xFFFFFFFF);
        g.pose().popPose();
        g.flush();
        HudEraser.endOwn(ours);
    }
}
