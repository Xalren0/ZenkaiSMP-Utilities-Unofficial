package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Le cœur de la page À propos : il se brise ou se soigne, une fois à l'écran, puis la page garde cet état. Juste pour rire. */
public final class Heart {
    private Heart() {}

    /** Bord de la fissure, ligne par ligne : la première case de la moitié droite. */
    private static final String[] LEFT = {".##....", "####...", "###....", ".###...", "..#....", "......."},
            RIGHT = {"....##.", "....###", "...####", "....##.", "...##..", "...#..."};
    private static final int[] EDGE = {3, 4, 3, 4, 3, 3};
    private static final int RED = 0xFFE8323C, DEAD = 0xFF2B2930, DEAD_RIM = 0xFF5A5560;
    private static final double HOLD = 1.2;
    private static long started, pageAt;
    private static boolean broken, playing;
    private static int ticks;

    static void tick(Minecraft mc) {
        if (++ticks % 10 != 0) return;
        List<String> names = new ArrayList<>();
        for (Settings.Ignored each : Settings.get().ignored) names.add(each.name);
        broken = HeartLogic.broken(names);
        Settings s = Settings.get();
        // Un menu plein écran du mod peut l'afficher aussi ; pas un chargement ni une photo.
        if (playing || s.heartBroken == broken || !s.setupDone || mc.player == null || mc.getOverlay() != null || PhotoMode.active() || !Busy.settled()) return;
        s.heartBroken = broken;
        playing = true;
        started = System.nanoTime();
    }

    /** De 0, vivant, à 1, brisé. La page rejoue la transition la première fois qu'elle s'ouvre après un changement. */
    static double page() {
        Settings s = Settings.get();
        if (pageAt == 0 && s.heartPage != broken) {
            s.heartPage = broken;
            pageAt = System.nanoTime();
        }
        double t = pageAt == 0 ? 1 : Math.min(1, (System.nanoTime() - pageAt) / 1e9 / HeartLogic.SECONDS);
        if (t >= 1) pageAt = 0;
        return s.heartPage ? t : 1 - t;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        if (Minecraft.getInstance().screen == null) show(event.getGuiGraphics());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreen(ScreenEvent.Render.Post event) {
        show(event.getGuiGraphics());
    }

    private static void show(GuiGraphics g) {
        if (!playing) return;
        double time = (System.nanoTime() - started) / 1e9;
        if (time > HeartLogic.SECONDS + HOLD || PhotoMode.active()) {
            playing = false;
            return;
        }
        double p = Math.min(1, time / HeartLogic.SECONDS), alpha = Math.min(1, Math.min(time / 0.3, (HeartLogic.SECONDS + HOLD - time) / 0.5));
        boolean before = HudEraser.drawingOwn;
        HudEraser.drawingOwn = true;
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        HudAlpha.begin(g, alpha);
        draw(g, g.guiWidth() / 2, g.guiHeight() / 4, 6, Settings.get().heartBroken ? p : 1 - p, time);
        HudAlpha.end(g);
        g.pose().popPose();
        g.flush();
        HudEraser.drawingOwn = before;
    }

    static void draw(GuiGraphics g, int cx, int cy, float scale, double p, double time) {
        double fade = HeartLogic.fade(p), split = HeartLogic.split(p), crack = HeartLogic.crack(p);
        // Il bat, tremble pendant que la fissure descend, puis ne bouge plus.
        double beat = 1 + Math.max(0, Math.sin(time * 4)) * 0.12 * (1 - split), shake = crack > 0 && split < 1 ? Math.sin(time * 70) * 0.12 * (1 - split) : 0;
        int rim = HeartLogic.mix(Ui.ORANGE, DEAD_RIM, fade), color = HeartLogic.mix(RED, DEAD, fade);
        for (int side = -1; side <= 1; side += 2) {
            String[] half = side < 0 ? LEFT : RIGHT;
            for (int layer = 0; layer < 2; layer++) {
                float k = (float) (scale * beat * (layer == 0 ? 1 : 0.75));
                g.pose().pushPose();
                g.pose().translate(cx + (shake + side * split * 0.5) * scale, cy + split * 0.3 * scale, 0);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) (side * split * 9)));
                g.pose().scale(k, k, 1f);
                g.pose().translate(-3.5f, -3f, 0);
                Ui.sprite(g, half, 0, 0, layer == 0 ? rim : color);
                g.pose().popPose();
            }
        }
        // La fissure, tant que les moitiés se touchent.
        if (crack <= 0 || split >= 1) return;
        g.pose().pushPose();
        g.pose().translate(cx + shake * scale, cy, 0);
        g.pose().scale(scale / 4, scale / 4, 1f);
        g.pose().translate(-14, -12, 0);
        int tall = (int) Math.round(crack * 22);
        for (int j = 3; j < tall; j++) {
            int at = EDGE[j / 4] * 4, next = EDGE[Math.min(5, (j + 1) / 4)] * 4;
            g.fill(Math.min(at, next), j, Math.max(at, next) + 1, j + 1, 0xFF120C10);
        }
        g.pose().popPose();
    }

    /** Rature à la main sur une ligne de texte, de gauche à droite. Toujours la même pour une même ligne. */
    static void scribble(GuiGraphics g, int x, int y, int w, int seed, double t) {
        int end = (int) (w * t), last = 0;
        for (int i = 0; i < end; i += 2) {
            int now = (int) Math.round(Math.sin(i * 0.55 + seed * 1.7) * 2.6 + Math.sin(i * 0.13 + seed) * 1.4);
            g.fill(x + i, y + 4 + Math.min(last, now), x + i + 2, y + 5 + Math.max(last, now), 0xFF1B181E);
            last = now;
        }
        // Second trait, presque droit, comme un coup de stylo.
        for (int i = 0; i < end; i += 4) {
            int at = (int) Math.round(Math.sin(i * 0.05 + seed * 2.3) * 1.5);
            g.fill(x + i, y + 4 + at, Math.min(x + i + 4, x + end), y + 5 + at, 0xFF4A434F);
        }
    }
}
