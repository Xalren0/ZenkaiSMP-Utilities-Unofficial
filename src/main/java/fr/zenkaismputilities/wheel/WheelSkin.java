package fr.zenkaismputilities.wheel;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/**
 * The three styles of the wheel: the server's (X key), the first one of the mod, and the Dragon Balls. Drawn around the origin, in units
 * of the server wheel; the caller places and scales it.
 */
public final class WheelSkin {
    private WheelSkin() {}

    public static final int SERVER = 0, CLASSIC = 1, BALLS = 2, COUNT = 3;

    public static String name(int style) {
        return switch (style) {
            case CLASSIC -> L.t("Classic");
            case BALLS -> L.t("Dragon Balls");
            default -> L.t("ZenkaiSMP");
        };
    }

    public static String colors(int mode) {
        return switch (mode) {
            case 1 -> L.t("Menu theme");
            case 2 -> L.t("My colors");
            default -> L.t("Original");
        };
    }

    /** Theme colours requested for the wheels, or null for the original ones. */
    private static Theme.Look look() {
        return look(Settings.get().wheel.wheelColors);
    }

    public static Theme.Look look(int mode) {
        return switch (mode) {
            case 1 -> Theme.current();
            case 2 -> Theme.painted();
            default -> null;
        };
    }

    /** Colour of the slice aimed at; the gradient goes from the top to the bottom of the wheel. */
    public static int bright(int style, Theme.Look look, double angle) {
        if (look == null) return style == SERVER ? 0x3385F5 : 0xFF9C08;
        return Theme.mix(look.main(), look.end(), (1 - Math.cos(angle)) / 2) & 0xFFFFFF;
    }

    static int bright(double angle) {
        return bright(Settings.get().wheel.wheelStyle, look(), angle);
    }

    /** Centre where nothing is chosen, and edge of the wheel. */
    public static int inner(int style) {
        return style == SERVER ? 40 : style == CLASSIC ? 26 : 34;
    }

    static int outer(int style) {
        return style == SERVER ? 86 : style == CLASSIC ? 90 : 88;
    }

    /** The classic one shares the circle between its shortcuts; the others keep eight places. */
    static int slots(int style, int used) {
        return style == CLASSIC ? Math.max(1, Math.min(used, WheelSettings.MAX_SHORTCUTS)) : WheelSettings.MAX_SHORTCUTS;
    }

    /** Colour between two values from 0 to 1, out of 255. */
    private static int alpha(double a, double b, double k) {
        return (int) Math.round(255 * Math.min(1, a + (b - a) * k));
    }

    /**
     * @param lit hover progress of each slice, from 0 to 1.
     * @param solid opacity of the background, 1 by default.
     */
    public static void draw(GuiGraphics g, int style, List<WheelSettings.Shortcut> list, float[] lit, float open, double solid,
            boolean player) {
        Theme.Look look = look();
        int slots = slots(style, list.size());
        double slice = 360.0 / slots;
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = g.pose().last().pose();
        if (style == CLASSIC) classic(buffer, matrix, list.size(), slots, slice, lit, open, solid, look);
        else if (style == BALLS) balls(buffer, matrix, list.size(), lit, open, solid, look);
        else server(buffer, matrix, list.size(), lit, open, solid, look);
        g.flush();
        if (player && style != CLASSIC) {
            WheelLook.player(g, Math.round((style == BALLS ? 27 : 38) * open), Math.max(1, Math.round((style == BALLS ? 23 : 32) * open)));
            g.flush();
        }

        // Over the character.
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        double reach = style == CLASSIC ? 58 : style == BALLS ? RING : 63;
        for (int i = 0; i < list.size() && i < slots; i++) {
            double angle = Math.toRadians(i * slice - 90);
            double far = reach + (style == CLASSIC ? 4 * lit[i] : 0);
            float x = (float) (Math.cos(angle) * far * open), y = (float) (Math.sin(angle) * far * open);
            float icon = 16 + 4 * lit[i], up = style == SERVER ? 3 : style == CLASSIC ? 5 : 0;
            g.pose().pushPose();
            g.pose().translate(x, y - up, 0);
            g.pose().scale(icon / 16, icon / 16, 1f);
            Ui.drawIcon(g, list.get(i).icon, -8, -8);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(x, style == BALLS ? y + BALL + 4 * lit[i] + 1 : y - up + icon / 2 + 2, style == BALLS ? 200 : 0);
            label(g, list.get(i).label, style);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    private static void label(GuiGraphics g, String text, int style) {
        // A ball only has room for one line: a long name is shrunk there.
        if (style == BALLS) {
            Ui.center(g, text, 0, 0, 48, Ui.TEXT);
            return;
        }
        int line = 0;
        for (FormattedCharSequence part : Ui.split(text, 45)) {
            Ui.draw(g, part, -Ui.width(part) / 2, line, Ui.TEXT);
            line += 9;
        }
    }

    private static void server(VertexConsumer buffer, Matrix4f matrix, int used, float[] lit, float open, double solid, Theme.Look look) {
        for (int i = 0; i < WheelSettings.MAX_SHORTCUTS; i++) {
            float k = lit[i];
            int bright = bright(SERVER, look, Math.toRadians(i * 45));
            // Chosen colours: visible at rest too, when the cursor does not aim at anything yet.
            int base = look == null ? 0x1C1C21 : Theme.mix(look.ink(), 0xFF000000 | bright, 0.38);
            int color = i < used ? alpha(0.60 * solid, 0.90, k) << 24 | Theme.mix(base, bright, k) & 0xFFFFFF
                    : alpha(0.42 * solid, 0, 0) << 24 | (look == null ? 0x17171A
                    : Theme.mix(look.ink(), 0xFF000000 | bright, 0.16) & 0xFFFFFF);
            float edge = (86 + 4 * k) * open;
            sector(buffer, matrix, (40 - 2 * k) * open, edge, i * 45 - 111, i * 45 - 69, color);
            if (look != null) sector(buffer, matrix, edge, edge + 2 * open, i * 45 - 111, i * 45 - 69,
                    alpha(i < used ? 0.90 : 0.35, 1, k) << 24 | bright);
        }
    }

    private static void classic(VertexConsumer buffer, Matrix4f matrix, int used, int slots, double slice, float[] lit, float open,
                                double solid, Theme.Look look) {
        float grow = 0.75f + 0.25f * open;
        int ink = (look == null ? 0x161412 : look.ink()) & 0xFFFFFF;
        for (int i = 0; i < slots; i++) {
            double middle = i * slice - 90, from = middle - slice / 2 + 1.2, to = middle + slice / 2 - 1.2;
            float k = i < used ? lit[i] : 0, edge = (90 + 6 * k) * grow;
            int bright = bright(CLASSIC, look, Math.toRadians(i * slice));
            sector(buffer, matrix, 26 * grow, edge, from, to,
                    alpha(0.60 * solid * open, 0.90, k) << 24 | Theme.mix(ink, bright, k) & 0xFFFFFF);
            sector(buffer, matrix, edge, edge + 3, from, to, alpha(0.91 * open, 1, k) << 24 | bright);
        }
    }

    /** Radius of the circle of balls, and of a ball. */
    public static final int RING = 66, BALL = 17;

    private static void balls(VertexConsumer buffer, Matrix4f matrix, int used, float[] lit, float open, double solid, Theme.Look look) {
        int ink = (look == null ? 0x161412 : look.ink()) & 0xFFFFFF;
        disc(buffer, matrix, 0, 0, 34 * open, alpha(0.75 * solid, 0, 0) << 24 | ink, alpha(0.45 * solid, 0, 0) << 24 | ink);
        // The thread of energy that links the balls.
        for (int i = 0; i < 24; i++) {
            int bright = bright(BALLS, look, Math.toRadians(i * 15 + 7.5));
            sector(buffer, matrix, (RING - 1) * open, (RING + 1) * open, i * 15 - 90, i * 15 - 75,
                    alpha(0.75 * solid, 0, 0) << 24 | bright);
            sector(buffer, matrix, 33 * open, 34.5f * open, i * 15 - 90, i * 15 - 75, 0xE0000000 | bright);
        }
        for (int i = 0; i < WheelSettings.MAX_SHORTCUTS; i++) {
            double angle = Math.toRadians(i * 45 - 90);
            float x = (float) Math.cos(angle) * RING * open, y = (float) Math.sin(angle) * RING * open, k = lit[i];
            int bright = bright(BALLS, look, Math.toRadians(i * 45));
            if (i >= used) {
                disc(buffer, matrix, x, y, 6 * open, 0xFF000000 | ink, 0xFF000000 | Theme.mix(ink, bright, 0.4));
                continue;
            }
            float r = (BALL + 4 * k) * open;
            // Halo of the ball aimed at, outline, ball, then its reflection.
            if (k > 0.02) disc(buffer, matrix, x, y, r + 12 * k,
                    (int) (200 * k) << 24 | Theme.mix(bright, 0xFFFFFF, 0.4) & 0xFFFFFF, bright);
            disc(buffer, matrix, x, y, r + 1.5f, 0xFF000000 | ink, 0xFF000000 | ink);
            int deep = Theme.mix(bright, 0x000000, 0.62 - 0.34 * k), clear = Theme.mix(bright, 0x000000, 0.30 - 0.30 * k);
            disc(buffer, matrix, x, y, r, clear, deep);
            disc(buffer, matrix, x - r * 0.42f, y - r * 0.48f, r * 0.30f, 0xB0FFFFFF, 0x10FFFFFF);
        }
    }

    /** Disc with a gradient from the centre to the edge. */
    public static void disc(VertexConsumer buffer, Matrix4f matrix, float cx, float cy, float radius, int center, int edge) {
        for (int i = 0; i < 24; i++) {
            double a0 = Math.PI * i / 12, a1 = Math.PI * (i + 1) / 12;
            float x0 = cx + (float) Math.cos(a0) * radius, y0 = cy + (float) Math.sin(a0) * radius;
            float x1 = cx + (float) Math.cos(a1) * radius, y1 = cy + (float) Math.sin(a1) * radius;
            vertex(buffer, matrix, x0, y0, edge);
            vertex(buffer, matrix, cx, cy, center);
            vertex(buffer, matrix, cx, cy, center);
            vertex(buffer, matrix, x1, y1, edge);
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, int color) {
        buffer.vertex(matrix, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
    }

    public static void sector(VertexConsumer buffer, Matrix4f matrix, float inner, float outer, double from, double to, int color) {
        int steps = Math.max(2, (int) ((to - from) / 4));
        for (int i = 0; i < steps; i++) {
            double a0 = Math.toRadians(from + (to - from) * i / steps);
            double a1 = Math.toRadians(from + (to - from) * (i + 1) / steps);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            vertex(buffer, matrix, c0 * outer, s0 * outer, color);
            vertex(buffer, matrix, c0 * inner, s0 * inner, color);
            vertex(buffer, matrix, c1 * inner, s1 * inner, color);
            vertex(buffer, matrix, c1 * outer, s1 * outer, color);
        }
    }
}
