package fr.zenkaismputilities.chat;

import com.mojang.math.Axis;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.mixin.ChatScreenAccess;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** The heart of the About page: it breaks or heals, once on screen, then the page keeps that state. Just for fun. */
public final class Heart {
    private Heart() {}

    /** Edge of the crack, row by row: the first cell of the right half. */
    private static final String[] LEFT = {".##....", "####...", "###....", ".###...", "..#....", "......."},
            RIGHT = {"....##.", "....###", "...####", "....##.", "...##..", "...#..."};
    private static final int[] EDGE = {3, 4, 3, 4, 3, 3};
    private static final int RED = 0xFFE8323C, DEAD = 0xFF2B2930, DEAD_RIM = 0xFF5A5560;
    private static final double HOLD = 1.2;
    private static long started, pageAt;
    private static boolean broken, playing;
    private static int ticks;
    /** The author has just been ignored: their words open by themselves, once. */
    private static boolean struck;
    /** Message being typed when that page opened: given back once the menu is closed. */
    private static String draft = "";

    /** A player has just been ignored, from the chat or from the menu. */
    static void ignored(String name) {
        struck |= HeartLogic.broken(List.of(name));
    }

    /** The author's words, crossed out while the heart breaks over them. */
    private static void strike(Minecraft mc) {
        struck = false;
        if (mc.screen instanceof ChatScreen) draft = ((ChatScreenAccess) mc.screen).zenkaismp$input().getValue();
        Settings s = Settings.get();
        broken = s.menu.heartBroken = playing = true;
        s.menu.heartPage = false;
        pageAt = 0;
        mc.setScreen(ConfigScreen.words());
        started = System.nanoTime();
    }

    /** The big heart is on screen: the page leaves it the place. */
    public static boolean playing() {
        return playing;
    }

    public static void tick(Minecraft mc) {
        boolean ready = Settings.get().menu.setupDone && mc.player != null && mc.getOverlay() == null && !PhotoMode.active();
        if (struck && ready) strike(mc);
        if (!draft.isEmpty() && mc.screen == null && mc.player != null) {
            mc.setScreen(new ChatScreen(draft));
            draft = "";
        }
        if (++ticks % 4 != 0) return;
        List<String> names = new ArrayList<>();
        for (ChatSettings.Ignored each : Settings.get().chat.ignored) names.add(each.name);
        broken = HeartLogic.broken(names);
        Settings s = Settings.get();
        // It starts at once, over the chat or a menu when one is open; not during a loading screen or a photo.
        if (playing || s.menu.heartBroken == broken || !ready) return;
        s.menu.heartBroken = broken;
        playing = true;
        started = System.nanoTime();
    }

    /** From 0, alive, to 1, broken. The page replays the transition the first time it opens after a change. */
    public static double page() {
        Settings s = Settings.get();
        if (pageAt == 0 && s.menu.heartPage != broken) {
            s.menu.heartPage = broken;
            pageAt = System.nanoTime();
        }
        // Without menu animations, the page shows the result at once.
        double t = pageAt == 0 || Motion.level() == Motion.NONE ? 1 : Math.min(1, (System.nanoTime() - pageAt) / 1e9 / HeartLogic.SECONDS);
        if (t >= 1) pageAt = 0;
        return s.menu.heartPage ? t : 1 - t;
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
        double p = Motion.level() == Motion.NONE ? 1 : Math.min(1, time / HeartLogic.SECONDS),
                alpha = Math.min(1, Math.min(time / 0.3, (HeartLogic.SECONDS + HOLD - time) / 0.5));
        boolean before = HudEraser.beginOwn();
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        HudAlpha.begin(g, alpha);
        draw(g, g.guiWidth() / 2, g.guiHeight() / 4, 6, Settings.get().menu.heartBroken ? p : 1 - p, time);
        HudAlpha.end(g);
        g.pose().popPose();
        g.flush();
        HudEraser.endOwn(before);
    }

    public static void draw(GuiGraphics g, int cx, int cy, float scale, double p, double time) {
        double fade = HeartLogic.fade(p), split = HeartLogic.split(p), crack = HeartLogic.crack(p);
        // It beats, shakes while the crack goes down, then stops moving.
        double beat = 1 + Math.max(0, Math.sin(time * 4)) * 0.12 * (1 - split),
                shake = crack > 0 && split < 1 ? Math.sin(time * 70) * 0.12 * (1 - split) : 0;
        int rim = HeartLogic.mix(Ui.ORANGE, DEAD_RIM, fade), color = HeartLogic.mix(RED, DEAD, fade);
        for (int side = -1; side <= 1; side += 2) {
            String[] half = side < 0 ? LEFT : RIGHT;
            for (int layer = 0; layer < 2; layer++) {
                float k = (float) (scale * beat * (layer == 0 ? 1 : 0.75));
                g.pose().pushPose();
                g.pose().translate(cx + (shake + side * split * 0.5) * scale, cy + split * 0.3 * scale, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees((float) (side * split * 9)));
                g.pose().scale(k, k, 1f);
                g.pose().translate(-3.5f, -3f, 0);
                Ui.sprite(g, half, 0, 0, layer == 0 ? rim : color);
                g.pose().popPose();
            }
        }
        // The crack, as long as the halves touch.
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

    /** Hand-drawn scribble over a line of text, from left to right. Always the same for a given line. */
    public static void scribble(GuiGraphics g, int x, int y, int w, int seed, double t) {
        int end = (int) (w * t), last = 0;
        for (int i = 0; i < end; i += 2) {
            int now = (int) Math.round(Math.sin(i * 0.55 + seed * 1.7) * 2.6 + Math.sin(i * 0.13 + seed) * 1.4);
            g.fill(x + i, y + 4 + Math.min(last, now), x + i + 2, y + 5 + Math.max(last, now), 0xFF1B181E);
            last = now;
        }
        // Second stroke, almost straight, like a pen.
        for (int i = 0; i < end; i += 4) {
            int at = (int) Math.round(Math.sin(i * 0.05 + seed * 2.3) * 1.5);
            g.fill(x + i, y + 4 + at, Math.min(x + i + 4, x + end), y + 5 + at, 0xFF4A434F);
        }
    }
}
