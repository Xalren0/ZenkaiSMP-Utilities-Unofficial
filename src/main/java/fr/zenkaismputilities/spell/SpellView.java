package fr.zenkaismputilities.spell;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Drawing of the technique wheel, in its three styles. Used in combat, in the pages of the menu and in the first setup. */
public final class SpellView {
    private static final int INNER = 27;
    static final int OUTER = 84;
    /** Outside the quick gesture, the pointer travels over the whole wheel: drawing units for a full gesture. */
    static final int TRAVEL = 60;
    private static final int WAITING = 0xFF9A9A9E, TIME = 0xFFFFD200, WHITE = 0xFFFFFFFF;

    private final GuiGraphics g;
    private final List<Spell> list;
    private final int aimed;
    private final boolean only;
    private final long now;
    private final Settings s = Settings.get();
    private final int style = s.spell.spellStyle, inner = inner(style);
    private final Theme.Look look = WheelSkin.look(s.spell.spellPaint);
    private final float grow;
    /** Angle of a slice, and half of the space between two, in degrees. */
    private final double slice, gap;

    private SpellView(GuiGraphics g, List<Spell> list, int aimed, double open, boolean only, long now) {
        this.g = g;
        this.list = list;
        this.aimed = aimed;
        this.only = only;
        this.now = now;
        grow = (float) (0.8 + 0.2 * open);
        slice = list.isEmpty() ? 360 : 360.0 / list.size();
        gap = list.size() < 2 ? 0 : style == WheelSkin.SERVER ? 2.5 : 1.3;
    }

    /** Radius of the centre, where nothing is chosen. */
    static int inner(int style) {
        return style == WheelSkin.CLASSIC ? INNER : WheelSkin.inner(style);
    }

    static String seconds(double left) {
        return String.format(Locale.ROOT, "%.1f", left);
    }

    /** Around the origin. only: the chosen slice alone. dx, dy: the gesture, 1 when complete. */
    public static void draw(GuiGraphics g, List<Spell> list, int aimed, double open, double dx, double dy, boolean only, long now) {
        new SpellView(g, list, aimed, open, only, now).draw(dx, dy);
    }

    private void draw(double dx, double dy) {
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = g.pose().last().pose();
        boolean balls = style == WheelSkin.BALLS;
        if (!only) WheelSkin.disc(buffer, matrix, 0, 0, (inner - 3) * grow, 0x90101012, 0x50101012);
        for (int i = 0; i < list.size(); i++) {
            if (only && i != aimed) continue;
            if (balls) ball(buffer, matrix, i);
            else slice(buffer, matrix, i);
        }
        if (!only) pointer(buffer, matrix, dx, dy);
        g.flush();
        for (int i = 0; i < list.size(); i++) {
            if (only && i != aimed) continue;
            if (balls) ballText(i);
            else sliceText(i);
        }
    }

    private int color(int i) {
        Spell spell = list.get(i);
        return spell.ready(now) ? spell.color(s, look, Math.toRadians(i * slice)) : 0x55555A;
    }

    private void slice(VertexConsumer buffer, Matrix4f matrix, int i) {
        boolean lit = i == aimed, server = style == WheelSkin.SERVER;
        int color = color(i);
        double from = i * slice - 90 - slice / 2 + gap, to = from + slice - 2 * gap;
        float edge = (OUTER + (lit ? 5 : 0)) * grow;
        double strength = lit ? server ? 0.9 : 0.75 : 0.22;
        int base = list.get(i).ready(now) ? Theme.mix(server ? 0x1C1C21 : 0x14120F, color, strength) : 0x1B1B1D;
        int alpha = lit ? 0xF0 : server ? 0xA0 : 0xB8;
        WheelSkin.sector(buffer, matrix, (inner - (server && lit ? 2 : 0)) * grow, edge, from, to, alpha << 24 | base & 0xFFFFFF);
        WheelSkin.sector(buffer, matrix, edge, edge + (server ? 1.5f : 3), from, to, 0xFF000000 | color);
    }

    private void ball(VertexConsumer buffer, Matrix4f matrix, int i) {
        boolean lit = i == aimed;
        int color = color(i);
        double angle = Math.toRadians(i * slice), from = i * slice - 90 - slice / 2;
        float x = (float) Math.sin(angle) * WheelSkin.RING * grow, y = (float) -Math.cos(angle) * WheelSkin.RING * grow;
        float r = (WheelSkin.BALL + (lit ? 4 : 0)) * grow;
        if (!only) WheelSkin.sector(buffer, matrix, (inner - 1) * grow, (inner + 0.5f) * grow, from, from + slice, 0xE0000000 | color);
        if (lit) WheelSkin.disc(buffer, matrix, x, y, r + 11, 0xC0000000 | Theme.mix(color, 0xFFFFFF, 0.4) & 0xFFFFFF, color);
        WheelSkin.disc(buffer, matrix, x, y, r + 1.5f, 0xFF161412, 0xFF161412);
        WheelSkin.disc(buffer, matrix, x, y, r, 0xFF000000 | Theme.mix(color, 0, lit ? 0 : 0.25),
                0xFF000000 | Theme.mix(color, 0, lit ? 0.28 : 0.6));
        WheelSkin.disc(buffer, matrix, x - r * 0.42f, y - r * 0.48f, r * 0.30f, 0xB0FFFFFF, 0x10FFFFFF);
    }

    /**
     * The dot follows the mouse: at the edge of the disc, the technique fires. Without the quick gesture, it goes all the way
     * onto the slices.
     */
    private void pointer(VertexConsumer buffer, Matrix4f matrix, double dx, double dy) {
        double length = Math.sqrt(dx * dx + dy * dy), k = SpellWheel.flick() ? (inner - 6) * (length > 1 ? 1 / length : 1) : TRAVEL;
        WheelSkin.disc(buffer, matrix, (float) (dx * k), (float) (dy * k), 3.2f, WHITE, 0xB0FFFFFF);
    }

    private void ballText(int i) {
        Spell spell = list.get(i);
        double angle = Math.toRadians(i * slice);
        int x = (int) Math.round(Math.sin(angle) * WheelSkin.RING * grow), y = (int) Math.round(-Math.cos(angle) * WheelSkin.RING * grow);
        boolean ready = spell.ready(now);
        if (!ready) Ui.center(g, seconds(spell.left(now)), x, y - 4, 30, TIME);
        Ui.center(g, spell.name, x, y + WheelSkin.BALL + (i == aimed ? 5 : 1), 56, ready ? WHITE : WAITING);
    }

    private void sliceText(int i) {
        Spell spell = list.get(i);
        boolean ready = spell.ready(now);
        double angle = Math.toRadians(i * slice - 90), far = (inner + OUTER + 4) / 2.0 * grow;
        int room = list.size() > 6 ? 46 : 54, rows = spell.lines.size() + (ready ? 0 : 1);
        int x = (int) Math.round(Math.cos(angle) * far), y = (int) Math.round(Math.sin(angle) * far) - rows * 5 + 1;
        for (String line : spell.lines) {
            Ui.center(g, line, x, y, room, ready ? WHITE : WAITING);
            y += 10;
        }
        if (!ready) Ui.center(g, seconds(spell.left(now)) + " s", x, y, room, TIME);
    }
}
