package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Animations of the menu, from the real time and never from the number of frames. They only change the drawing: every button works from
 * the first frame. Complete, reduced (short fades) or none; on a slow PC, a menu goes to reduced by itself until it is closed.
 */
public final class Motion {
    private Motion() {}

    /** Start of a movement that is already over. */
    public static final double LONG_AGO = -1.0e15;
    public static final int FULL = 0, REDUCED = 1, NONE = 2, LEVELS = 3;
    private static final double SLOW_MS = 40;
    private static final int SLOW_FRAMES = 10, SPARKS = 24;

    private static boolean slow;
    private static int late;
    private static double frame = -1, delta;

    /** Milliseconds, only good for differences. */
    public static double now() {
        return System.nanoTime() / 1.0e6;
    }

    public static int level() {
        int chosen = Settings.get().look.menuMotion;
        return slow && chosen == FULL ? REDUCED : chosen;
    }

    public static boolean full() {
        return level() == FULL;
    }

    /** A menu has just been opened. */
    public static void open() {
        slow = false;
        late = 0;
        frame = -1;
        for (int i = 0; i < SPARKS; i++) until[i] = 0;
    }

    /** Once per frame. */
    public static void frame() {
        double now = now();
        delta = frame > 0 ? Math.min(100, now - frame) / 1000 : 0;
        late = frame > 0 && now - frame > SLOW_MS ? late + 1 : 0;
        frame = now;
        if (late >= SLOW_FRAMES) slow = true;
    }

    /** Seconds since the previous frame. */
    public static double delta() {
        return delta;
    }

    /** Progress from 0 to 1 of a movement; already finished when the animations are reduced. */
    public static double at(double start, double delay, double ms) {
        return full() ? clamp((now() - start - delay) / ms) : 1;
    }

    /** Fades stay when the animations are reduced. */
    public static double fade(double start, double ms) {
        return level() == NONE ? 1 : clamp((now() - start) / ms);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    /** Fast, then slows down. */
    public static double out(double k) {
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    /** Goes slightly too far, then comes back. */
    public static double back(double k) {
        double u = k - 1;
        return 1 + 2.7 * u * u * u + 1.7 * u * u;
    }

    public static int mix(int a, int b, double k) {
        int red = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k),
                green = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k),
                blue = (int) ((a & 255) + ((b & 255) - (a & 255)) * k);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    // ------------------------------------------------------------------ sparks, in a fixed table

    private static final double[] fromX = new double[SPARKS], fromY = new double[SPARKS], speedX = new double[SPARKS],
            speedY = new double[SPARKS],
            born = new double[SPARKS], until = new double[SPARKS];
    private static int next;

    public static void burst(double x, double y, int count, double reach, double ms) {
        if (!full()) return;
        double now = now();
        for (int i = 0; i < Math.min(count, SPARKS); i++) {
            int at = next = (next + 1) % SPARKS;
            double angle = Math.PI * 2 * i / count + Math.random() * 0.4, speed = reach * (0.5 + Math.random() * 0.5) / ms;
            fromX[at] = x;
            fromY[at] = y;
            speedX[at] = Math.cos(angle) * speed;
            speedY[at] = Math.sin(angle) * speed;
            born[at] = now;
            until[at] = now + ms * (0.6 + Math.random() * 0.4);
        }
    }

    public static void sparks(GuiGraphics g) {
        double now = now();
        for (int i = 0; i < SPARKS; i++) {
            if (now >= until[i]) continue;
            double age = now - born[i], k = age / (until[i] - born[i]);
            int x = (int) (fromX[i] + speedX[i] * age * (1.6 - 0.6 * k)),
                    y = (int) (fromY[i] + speedY[i] * age * (1.6 - 0.6 * k) + 10 * k * k);
            int size = k < 0.5 ? 2 : 1, alpha = (int) (255 * (1 - k));
            g.fill(x, y, x + size, y + size, alpha << 24 | (i % 2 == 0 ? Ui.VALUE : Ui.ORANGE_LIGHT) & 0xFFFFFF);
        }
    }
}
