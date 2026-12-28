package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;

import java.awt.Color;

/** « Mes couleurs » : le thème du mod avec la couleur ou le dégradé du joueur, pour les menus et les roues. */
final class ColorScreen extends ZScreen {
    private static final int W = 330, H = 226;
    static final int SQUARE = 90, BAR = 10;
    /** Dégradés tout prêts : haut, bas. */
    private static final int[][] READY = {{0xFF9C08, 0xFF3D6E}, {0x36C5F0, 0x7A3BFF}, {0x57E389, 0x0B8F8F}, {0xFFD84A, 0xE0501B},
            {0xFF6FD8, 0x6A5BFF}, {0xE8323C, 0x5A0F2E}, {0xCFDBE6, 0x4F6BB5}, {0x9BE15D, 0xFFD84A}};

    private final Screen parent;
    /** Teinte, saturation et clarté des deux couleurs : gardées ici, car un gris n'a plus de teinte. */
    private final float[][] hsv = new float[2][];
    private final EditBox[] codes = new EditBox[2];
    private int left, top;
    /** Zone tenue par la souris : couleur * 2, plus 1 pour la barre des teintes ; -1 sinon. */
    private int held = -1;
    private boolean typing;

    ColorScreen(Screen parent) {
        super(L.t("My colors", "Mes couleurs"));
        this.parent = parent;
        read();
    }

    private void read() {
        Settings s = Settings.get();
        hsv[0] = toHsv(s.customA);
        hsv[1] = toHsv(s.customB);
    }

    static float[] toHsv(int rgb) {
        return Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
    }

    private static int color(int which) {
        return which == 0 ? Settings.get().customA : Settings.get().customB;
    }

    private void set(int which, int rgb) {
        if (which == 0) Settings.get().customA = rgb & 0xFFFFFF;
        else Settings.get().customB = rgb & 0xFFFFFF;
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
            codes[i] = Ui.input(pickX(i) + 12, top + 43 + SQUARE + 4, 54, 14, L.t("Color code", "Code couleur"), 7);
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
            codes[i].active = i == 0 || s.customGradient;
            codes[i].setEditable(codes[i].active);
            addRenderableWidget(codes[i]);
        }
        addRenderableWidget(new Ui.Toggle(left + 12, top + H - 46, 148, L.t("Gradient", "Dégradé"), s.customGradient, () -> {
            s.customGradient = !s.customGradient;
            Theme.refresh();
            rebuildWidgets();
        }).tip(L.t("From the first color at the top to the second one at the bottom.", "De la première couleur en haut à la deuxième en bas.")));
        addRenderableWidget(new Ui.Btn(left + 12, top + H - 24, 110, L.t("The mod's orange", "L'orange du mod"), "", () -> {
            Settings d = new Settings();
            s.customA = d.customA;
            s.customB = d.customB;
            s.customGradient = d.customGradient;
            read();
            Theme.refresh();
            rebuildWidgets();
        }).tip(L.t("Goes back to the starting color.", "Revient à la couleur de départ.")));
        addRenderableWidget(new Ui.Btn(left + W - 92, top + H - 24, 80, L.t("Done", "Terminé"), "", this::onClose));
    }

    private int readyAt(double mx, double my) {
        int i = (int) Math.floor((mx - left - 172) / 18);
        return my >= top + H - 47 && my < top + H - 31 && i >= 0 && i < READY.length && mx - left - 172 - i * 18 < 16 ? i : -1;
    }

    private boolean drag(double mx, double my) {
        if (held < 0) return false;
        int which = held / 2;
        float down = (float) Mth.clamp((my - top - 43) / SQUARE, 0, 1);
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
            s.customA = READY[ready][0];
            s.customB = READY[ready][1];
            s.customGradient = true;
            Sfx.click();
            read();
            Theme.refresh();
            rebuildWidgets();
            return true;
        }
        for (int which = 0; which < (Settings.get().customGradient ? 2 : 1); which++) {
            int x = pickX(which);
            if (my < top + 43 || my >= top + 43 + SQUARE || mx < x || mx >= x + SQUARE + 4 + BAR) continue;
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
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("My colors", "Mes couleurs"));
        for (int i = 0; i < 2; i++) picker(g, i, pickX(i), top + 43, i == 0 || s.customGradient);
        // Aperçu : un petit panneau aux couleurs choisies, même si un autre thème est affiché.
        Theme.Look look = Theme.painted();
        int x = pickX(2), w = left + W - 14 - x, y = top + 43;
        g.fill(x - 1, y - 1, x + w + 1, y + SQUARE + 19, 0xFF000000);
        g.fillGradient(x, y, x + w, y + SQUARE + 18, look.main(), look.end());
        g.fill(x + 3, y + 3, x + w - 3, y + SQUARE + 15, look.ink());
        g.fillGradient(x + 8, y + 9, x + w - 8, y + 23, look.main(), look.end());
        Ui.center(g, "ZENKAI", x + w / 2, y + 12, w - 20, Ui.TEXT);
        Ui.center(g, L.t("Value", "Valeur"), x + w / 2, y + 32, look.value());
        for (int i = 0; i < 3; i++) {
            int bar = y + 50 + i * 18;
            g.fill(x + 9, bar, x + w - 9, bar + 1, Theme.mix(look.ink(), look.main(), 0.4));
            g.fillGradient(x + 9, bar - 1, x + 9 + (w - 18) * (i + 1) / 4, bar + 2, look.main(), look.end());
        }
        int over = readyAt(mouseX, mouseY);
        for (int i = 0; i < READY.length; i++) {
            int rx = left + 172 + i * 18, ry = top + H - 47;
            g.fill(rx, ry, rx + 16, ry + 16, i == over ? 0xFFFFFFFF : 0xFF000000);
            g.fillGradient(rx + 1, ry + 1, rx + 15, ry + 15, 0xFF000000 | READY[i][0], 0xFF000000 | READY[i][1]);
        }
    }

    private void picker(GuiGraphics g, int which, int x, int y, boolean on) {
        Ui.draw(g, which == 0 ? L.t("Color", "Couleur") : L.t("Second color", "Deuxième couleur"), x, y - 12, on ? Ui.SECTION : Ui.MUTED);
        square(g, hsv[which], x, y);
        int bx = x + SQUARE + 4;
        g.fill(x, y + SQUARE + 5, x + 9, y + SQUARE + 17, 0xFF000000);
        g.fill(x + 1, y + SQUARE + 6, x + 8, y + SQUARE + 16, 0xFF000000 | color(which));
        if (!on) g.fill(x - 1, y - 1, bx + BAR + 2, y + SQUARE + 1, 0xC0000000 | Ui.INNER & 0xFFFFFF);
    }

    /** Carré des nuances et barre des teintes ; sert aussi aux couleurs des sorts. */
    static void square(GuiGraphics g, float[] c, int x, int y) {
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
        int px = x + Math.round(c[1] * (SQUARE - 1)), py = y + Math.round((1 - c[2]) * (SQUARE - 1)), hue = y + Math.round(c[0] * (SQUARE - 1));
        g.renderOutline(px - 3, py - 3, 7, 7, 0xFF000000);
        g.renderOutline(px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        g.fill(bx - 2, hue - 1, bx + BAR + 2, hue + 2, 0xFF000000);
        g.fill(bx - 1, hue, bx + BAR + 1, hue + 1, 0xFFFFFFFF);
    }
}
