package fr.zenkaismputilities.hud;

import com.mojang.math.Axis;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** The silly banner: two big lines between two bouncing icons (SenzuBreak, Reminders). It blocks nothing. */
public final class Banner {
    private Banner() {}

    private static final double SHOWN = 8;
    /** Half of the room between the two icons. */
    private static final int ROOM = 78;
    private static String icon = "", top = "", bottom = "", note = "";
    private static double elapsed = -1;
    private static long last;

    /** @param icon of both sides; empty: the Senzuwarma. bottom can be empty. */
    public static void show(String icon, String top, String bottom, String note) {
        Banner.icon = icon;
        Banner.top = top;
        Banner.bottom = bottom;
        Banner.note = note;
        elapsed = 0;
        last = System.nanoTime();
        Sfx.play(Sfx.Slot.ALERT);
    }

    public static boolean showing() {
        return elapsed >= 0;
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
            icon(g);
            g.pose().popPose();
        }
        g.pose().translate(0, 0, 200);
        // From orange to yellow, like the grill.
        int color = 0xFF000000 | Mth.lerpInt((float) (0.5 + 0.5 * Math.sin(elapsed * 6)), 0x8C, 0xE0) << 8 | 0xFF0020;
        g.pose().pushPose();
        g.pose().scale(1.6f, 1.6f, 1);
        int wide = Math.round(2 * ROOM / 1.6f);
        Ui.center(g, top, 0, bottom.isEmpty() ? -7 : -13, wide, color);
        if (!bottom.isEmpty()) Ui.center(g, bottom, 0, -2, wide, color);
        g.pose().popPose();
        Ui.center(g, note, 0, 20, 400, 0xFFFFFFFF);
        g.pose().popPose();
        g.flush();
        HudEraser.endOwn(ours);
    }

    private static void icon(GuiGraphics g) {
        if (icon.isEmpty()) {
            Senzuwarma.draw(g, Senzuwarma.meal(), -18, -18, 36);
            return;
        }
        g.pose().scale(2, 2, 1);
        Ui.drawIcon(g, icon, -8, -8);
    }
}
