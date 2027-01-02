package fr.zenkaismputilities.body;

import fr.zenkaismputilities.ui.Mannequin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The character in a frame, from the whole body to the face alone. The place of the head is read on the character that has just been
 * drawn: whatever its race, its form and the height chosen for it, the face stays in the middle.
 */
final class HeadView {
    /** Height of the middle of the head above the feet, and height of the head, for a size of 1. */
    private double above = 1.64, head = 0.47;
    /** 0: the whole body. 1: the head takes half of the frame. */
    double zoom;
    /** Where the middle of the head is in the frame, seen from close: higher leaves room for a beard. */
    double high = 0.5;
    float turn = 20;
    private boolean seen;

    void draw(GuiGraphics g, int x, int y, int w, int h, float partialTick) {
        g.fill(x, y, x + w, y + h, 0x90000000);
        g.enableScissor(x, y, x + w, y + h);
        // Small enough for the largest character, never larger than the usual one.
        double whole = Math.min(78 * h / 183.0, (h - 22) / (above + head / 2 + 0.12)), close = h * 0.53 / head;
        double size = zoom <= 1 ? whole * Math.pow(close / whole, zoom) : close * zoom;
        double middle = Mth.lerp(Math.min(1, zoom), y + h - 14 - above * whole, y + h * high);
        int used = (int) Math.round(size), feet = (int) Math.round(middle + above * size);
        BodyDraw.SEEN.zero();
        BodyDraw.watched = true;
        try {
            Mannequin.draw(g, x + w / 2, feet, used, turn, null, partialTick);
        } finally {
            BodyDraw.watched = false;
            g.disableScissor();
        }
        Vector3f center = BodyDraw.SEEN.transformPosition(new Vector3f(0, 0.25f, 0)), up = BodyDraw.SEEN.transformDirection(new Vector3f(0, 0.5f, 0));
        double tall = up.length() / used, above = (feet - center.y) / used;
        seen = tall > 0.05 && tall < 5 && above > 0.2 && above < 10;
        // The character breathes: only a real change moves the frame.
        if (seen && (Math.abs(tall - head) > 0.02 * head || Math.abs(above - this.above) > 0.03 * this.above)) {
            head = tall;
            this.above = above;
        }
    }

    /** True when the head was found on the last image. */
    boolean seen() {
        return seen;
    }

    /** Place on the screen of a point of the head, in its pixels, as it was drawn last. */
    double[] see(double x, double y, double z) {
        Vector3f at = BodyDraw.SEEN.transformPosition(new Vector3f((float) x / 16, (float) y / 16, (float) z / 16));
        return new double[]{at.x, at.y, at.z};
    }
}
