package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import java.awt.Color;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;

/** "My colours": the mod theme with the player's colour or gradient, for the menus and the wheels. */
public final class ColorScreen extends ZScreen {
    private static final int W = 330, H = 226;
    public static final int SQUARE = 90, BAR = 10;
    /** Ready-made pairs, named by pair(). */
    private static final int[][] READY = {{0xFF8A1E, 0xE0218A}, {0x22D3FF, 0x5B3DF5}, {0xFF6FB5, 0x7A2BE2}, {0xFF3B3B, 0xFFB02E},
            {0x9CF03C, 0x00A08F}, {0xFFD34D, 0x7A3FF0}};
    /** Top of the pickers, below the ready-made pairs. */
    private static final int PICK = 60, PAIR = 51;

    private final Screen parent;
    /** Hue, saturation and brightness of the two colours: kept here, since a grey no longer has a hue. */
    private final float[][] hsv = new float[2][];
    private final EditBox[] codes = new EditBox[2];
    private int left, top;
    /** Area held by the mouse: colour * 2, plus 1 for the hue bar; -1 otherwise. */
    private int held = -1;
    private boolean typing;

    public ColorScreen(Screen parent) {
        super(L.t("My colors"));
        this.parent = parent;
        read();
    }

    private void read() {
        Settings s = Settings.get();
        hsv[0] = toHsv(s.look.customA);
        hsv[1] = toHsv(s.look.customB);
    }

    public static float[] toHsv(int rgb) {
        return Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
    }

    private static String pair(int i) {
        return switch (i) {
            case 0 -> L.t("Fusion");
            case 1 -> L.t("Blue Ki");
            case 2 -> L.t("Rosé");
            case 3 -> L.t("God Red");
            case 4 -> L.t("Namek");
            default -> L.t("Royal");
        };
    }

    private static int color(int which) {
        return which == 0 ? Settings.get().look.customA : Settings.get().look.customB;
    }

    private void set(int which, int rgb) {
        if (which == 0) Settings.get().look.customA = rgb & 0xFFFFFF;
        else Settings.get().look.customB = rgb & 0xFFFFFF;
        Theme.refresh();
        if (typing) return;
        codes[which].setValue("%06X".formatted(rgb & 0xFFFFFF));
    }

    private int pickX(int which) {
        return left + 14 + which * (SQUARE + BAR + 20);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        Settings s = Settings.get();
        for (int i = 0; i < 2; i++) {
            int which = i;
            codes[i] = Ui.input(pickX(i) + 12, top + PICK + SQUARE + 4, 54, 14, L.t("Color code"), 7);
            codes[i].setValue("%06X".formatted(color(i)));
            codes[i].setResponder(text -> {
                String code = text.startsWith("#") ? text.substring(1) : text;
                if (typing || !code.matches("[0-9a-fA-F]{6}")) return;
                int rgb = Integer.parseInt(code, 16);
                if (rgb == color(which)) return;
                hsv[which] = toHsv(rgb);
                typing = true;
                set(which, rgb);
                typing = false;
            });
            codes[i].active = i == 0 || s.look.customGradient;
            codes[i].setEditable(codes[i].active);
            addRenderableWidget(codes[i]);
        }
        addRenderableWidget(new Ui.Toggle(left + 12, top + H - 46, 148, L.t("Gradient"), s.look.customGradient, () -> {
            s.look.customGradient = !s.look.customGradient;
            Theme.refresh();
            rebuildWidgets();
        }).tip(L.t("From the first color to the second one, on titles, cards and frames.")));
        addRenderableWidget(new Ui.Btn(left + 12, top + H - 24, 110, L.t("The mod's orange"), "", () -> {
            Settings d = new Settings();
            s.look.customA = d.look.customA;
            s.look.customB = d.look.customB;
            s.look.customGradient = d.look.customGradient;
            read();
            Theme.refresh();
            rebuildWidgets();
        }).tip(L.t("Goes back to the starting color.")));
        addRenderableWidget(new Ui.Btn(left + W - 92, top + H - 24, 80, L.t("Done"), "", this::onClose));
    }

    private int readyAt(double mx, double my) {
        int i = (int) Math.floor((mx - left - 12) / PAIR);
        return my >= top + 26 && my < top + 42 && i >= 0 && i < READY.length && mx - left - 12 - i * PAIR < PAIR - 4 ? i : -1;
    }

    private boolean drag(double mx, double my) {
        if (held < 0) return false;
        int which = held / 2;
        float down = (float) Mth.clamp((my - top - PICK) / SQUARE, 0, 1);
        if (held % 2 == 1) hsv[which][0] = Math.min(down, 0.999f);
        else {
            hsv[which][1] = (float) Mth.clamp((mx - pickX(which)) / SQUARE, 0, 1);
            hsv[which][2] = 1 - down;
        }
        set(which, Mth.hsvToRgb(hsv[which][0], hsv[which][1], hsv[which][2]));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (button != 0) return false;
        int ready = readyAt(mx, my);
        if (ready >= 0) {
            Settings s = Settings.get();
            s.look.customA = READY[ready][0];
            s.look.customB = READY[ready][1];
            s.look.customGradient = true;
            Sfx.click();
            read();
            Theme.refresh();
            rebuildWidgets();
            return true;
        }
        for (int which = 0; which < (Settings.get().look.customGradient ? 2 : 1); which++) {
            int x = pickX(which);
            if (my < top + PICK || my >= top + PICK + SQUARE || mx < x || mx >= x + SQUARE + 4 + BAR) continue;
            held = which * 2 + (mx >= x + SQUARE + 2 ? 1 : 0);
            return drag(mx, my);
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return drag(mx, my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = -1;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Settings s = Settings.get();
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("My colors"));
        for (int i = 0; i < 2; i++) picker(g, i, pickX(i), top + PICK, i == 0 || s.look.customGradient);
        // Preview: a small panel in the chosen colours, even when another theme is displayed.
        Theme.Look look = Theme.painted();
        int x = pickX(2), w = left + W - 14 - x, y = top + PICK;
        g.fill(x - 1, y - 1, x + w + 1, y + SQUARE + 19, 0xFF000000);
        Ui.slant(g, x, y, x + w, y + SQUARE + 18, look.main(), look.end());
        g.fill(x + 3, y + 3, x + w - 3, y + SQUARE + 15, look.ink());
        Ui.slant(g, x + 8, y + 9, x + w - 8, y + 23, look.main(), look.end());
        Ui.center(g, "ZENKAI", x + w / 2, y + 12, w - 20, Ui.TEXT);
        Ui.center(g, L.t("Value"), x + w / 2, y + 32, look.value());
        for (int i = 0; i < 3; i++) {
            int bar = y + 50 + i * 18;
            g.fill(x + 9, bar, x + w - 9, bar + 1, Theme.mix(look.ink(), look.main(), 0.4));
            Ui.slant(g, x + 9, bar - 1, x + 9 + (w - 18) * (i + 1) / 4, bar + 2, look.main(), look.end());
        }
        int over = readyAt(mouseX, mouseY);
        for (int i = 0; i < READY.length; i++) {
            int rx = left + 12 + i * PAIR, ry = top + 26, wide = PAIR - 4;
            boolean mine = s.look.customGradient && s.look.customA == READY[i][0] && s.look.customB == READY[i][1];
            g.fill(rx, ry, rx + wide, ry + 16, i == over || mine ? 0xFFFFFFFF : 0xFF000000);
            Ui.slant(g, rx + 1, ry + 1, rx + wide - 1, ry + 15, 0xFF000000 | READY[i][0], 0xFF000000 | READY[i][1]);
            Ui.center(g, pair(i), rx + wide / 2, ry + 4, wide - 6, Ui.TEXT);
        }
    }

    private void picker(GuiGraphics g, int which, int x, int y, boolean on) {
        Ui.draw(g, which == 0 ? L.t("Color") : L.t("Second color"), x, y - 12, on ? Ui.SECTION : Ui.MUTED);
        square(g, hsv[which], x, y);
        int bx = x + SQUARE + 4;
        g.fill(x, y + SQUARE + 5, x + 9, y + SQUARE + 17, 0xFF000000);
        g.fill(x + 1, y + SQUARE + 6, x + 8, y + SQUARE + 16, 0xFF000000 | color(which));
        if (!on) g.fill(x - 1, y - 1, bx + BAR + 2, y + SQUARE + 1, 0xC0000000 | Ui.INNER & 0xFFFFFF);
    }

    /** Square of shades and hue bar; also used for the colours of techniques. */
    public static void square(GuiGraphics g, float[] c, int x, int y) {
        g.fill(x - 1, y - 1, x + SQUARE + 1, y + SQUARE + 1, 0xFF000000);
        for (int i = 0; i < SQUARE; i += 2) {
            g.fillGradient(x + i, y, x + i + 2, y + SQUARE, 0xFF000000 | Mth.hsvToRgb(c[0], i / (float) SQUARE, 1f), 0xFF000000);
        }
        int bx = x + SQUARE + 4;
        g.fill(bx - 1, y - 1, bx + BAR + 1, y + SQUARE + 1, 0xFF000000);
        for (int i = 0; i < 6; i++) {
            g.fillGradient(bx, y + i * SQUARE / 6, bx + BAR, y + (i + 1) * SQUARE / 6, 0xFF000000 | Mth.hsvToRgb(i / 6f, 1f, 1f),
                    0xFF000000 | Mth.hsvToRgb((i + 1) % 6 / 6f, 1f, 1f));
        }
        int px = x + Math.round(c[1] * (SQUARE - 1)), py = y + Math.round((1 - c[2]) * (SQUARE - 1)),
                hue = y + Math.round(c[0] * (SQUARE - 1));
        g.renderOutline(px - 3, py - 3, 7, 7, 0xFF000000);
        g.renderOutline(px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        g.fill(bx - 2, hue - 1, bx + BAR + 2, hue + 2, 0xFF000000);
        g.fill(bx - 1, hue, bx + BAR + 1, hue + 1, 0xFFFFFFFF);
    }
}
