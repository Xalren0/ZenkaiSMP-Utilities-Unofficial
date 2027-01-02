package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelSettings;
import fr.zenkaismputilities.wheel.WheelSkin;
import net.minecraft.client.gui.GuiGraphics;
import static fr.zenkaismputilities.ui.Sketch.*;

/** The animated drawings of the first slides of the setup, always the same. 296 x 110 area from (x, y). */
final class SetupPages {
    private SetupPages() {}

    /** Highlighted slice of the wheel, without a new array on every frame. */
    private static final float[] LIT = new float[WheelSettings.MAX_SHORTCUTS];

    static void language(GuiGraphics g, int x, int y, double t, double since) {
        for (int i = 0; i < 4; i++) {
            int bx = x + 6 + (i % 2) * 146, by = y + 12 + (i / 2) * 58;
            boolean on = L.index() == i;
            g.fill(bx, by, bx + 138, by + 50, on ? Theme.on() ? Ui.HOVER : 0xFF4A3414 : Ui.ROW);
            g.renderOutline(bx, by, 138, 50, on ? Ui.ORANGE : 0xFF3A3632);
            if (on) g.renderOutline(bx - 1, by - 1, 140, 52, Ui.ORANGE_LIGHT);
            int wave = on ? (int) Math.round(Math.sin(t * 5) * 1.5) : 0;
            flag(g, i, bx + 10, by + 13 + wave);
            Ui.center(g, L.NAMES[i], bx + 93, by + 21, on ? Ui.VALUE : Ui.TEXT);
        }
    }

    static void camera(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        // F5 is pressed every 1.8 s and the view changes.
        int step = (int) (since / 1.8);
        boolean pressed = since % 1.8 < 0.2 && step > 0;
        int view = s.camera.cameraModule ? (step % 2 == 0 ? 0 : 1) : step % 3;
        // 0: back, 1: first person, 2: front
        int sway = s.camera.cameraModule ? (int) (Math.sin(t * 1.3) * 26) : 0;
        scene(g, x + 70, y + 8, 156, 94, sway);
        if (view == 1) {
            g.fill(x + 190, y + 74, x + 214, y + 102, 0xFFE0A070);
            g.fill(x + 188, y + 92, x + 216, y + 102, 0xFFE8741C);
            crosshair(g, x + 148, y + 55);
        } else {
            int size = s.camera.cameraModule ? 4 : 5;
            fighter(g, x + 148 + sway / 2, y + 100, size, view == 2 ? FRONT : BACK);
        }
        keycap(g, "F5", x + 36, y + 55, pressed);
        Ui.center(g, view == 1 ? "1" : view == 2 ? "3" : "2", x + 260, y + 45, Ui.ORANGE);
        Ui.center(g, "/ " + (s.camera.cameraModule ? 2 : 3), x + 260, y + 57, Ui.MUTED);
    }

    static void freeView(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        int cx = x + 148;
        double cycle = since % 4.0;
        boolean orbit = cycle > 0.5 && cycle < 3.5;
        double a = orbit ? (cycle - 0.5) / 3.0 * Math.PI * 2 : 0;
        g.fill(cx - 60, y + 92, cx + 60, y + 94, 0xFF3A3632);
        for (int i = 0; i < 40; i++) {
            double r = Math.PI * 2 * i / 40;
            int px = cx + (int) (Math.sin(r) * 80), py = y + 58 + (int) (Math.cos(r) * 26);
            g.fill(px, py, px + 2, py + 2, 0x80000000 | Ui.ORANGE & 0xFFFFFF);
        }
        int ex = cx + (int) (Math.sin(a) * 80), ey = y + 58 + (int) (Math.cos(a) * 26);
        boolean behind = Math.cos(a) < 0;
        if (behind) eye(g, ex, ey);
        // The warrior does not turn: we see his back, then his face.
        fighter(g, cx, y + 92, 4, behind ? FRONT : BACK);
        if (!behind) eye(g, ex, ey);
        boolean down = s.camera.freeViewToggle ? (cycle > 0.3 && cycle < 0.55) || cycle > 3.5 && cycle < 3.75 : orbit;
        keycap(g, key(ModKeys.FREE), x + 44, y + 90, down);
    }

    static void wheels(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        int cx = x + 148;
        boolean two = s.wheel.wheels.size() > 1 && since % 3.6 > 1.8;
        var list = s.wheel.wheels.get(two ? 1 : 0);
        scene(g, cx - 62, y + 4, 124, 102, 0);
        int lit = (int) (t * 2.2) % Math.max(1, list.size());
        for (int i = 0; i < LIT.length; i++) LIT[i] = i == lit ? 1 : 0;
        // The real wheel, in the chosen style.
        g.pose().pushPose();
        g.pose().translate(cx, y + 55, 0);
        g.pose().scale(0.52f, 0.52f, 1f);
        WheelSkin.draw(g, s.wheel.wheelStyle, list, LIT, (float) (0.8 + 0.2 * Math.min(1, (since % 1.8) / 0.25)),
                s.wheel.wheelOpacity / 0.6, false);
        g.pose().popPose();
        Ui.center(g, two ? "2" : "1", cx, y + 51, Ui.VALUE);
        keycap(g, key(ModKeys.WHEEL), x + 42, y + 56, true);
        Ui.center(g, "+", x + 222, y + 51, Ui.TEXT);
        mouse(g, x + 246, y + 36, two && since % 1.8 < 0.3);
    }

    static void kiWeapon(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        scene(g, x + 60, y + 6, 176, 98, 0);
        crosshair(g, x + 148, y + 50);
        // The arm, then the scythe that shrinks towards the hand with the setting.
        int hx = x + 204, hy = y + 90;
        double k = s.effects.kiWeaponView / 100.0;
        if (k > 0) {
            int glow = (int) (Math.sin(t * 4) * 20);
            int tipX = hx - (int) (62 * k), tipY = hy - (int) (58 * k);
            line(g, hx, hy, tipX, tipY, Math.max(1, (int) (6 * k)), 0xFF9040C0);
            for (int i = 0; i < (int) (44 * k); i++) {
                double u = i / Math.max(1.0, 44 * k);
                int px = tipX + i, py = tipY - (int) (Math.sin(u * Math.PI) * 16 * k);
                int thick = Math.max(1, (int) ((1 - u) * 9 * k));
                g.fill(px, py, px + 1, py + thick, (0xC0 + glow) << 24 | 0xE070FF);
            }
        }
        g.fill(hx - 8, hy - 4, hx + 14, y + 104, 0xFFE0A070);
        Ui.center(g, s.effects.kiWeaponView + "%", x + 30, y + 51, Ui.VALUE);
    }

    static void itemBar(GuiGraphics g, int x, int y, double t, double since, long moved) {
        Settings s = Settings.get();
        scene(g, x + 50, y + 6, 196, 98, 0);
        // The bar slides to its new place on each change.
        double k = ease(Math.min(1, (System.currentTimeMillis() - moved) / 600.0));
        double pulse = s.hud.hotbarVertical ? k : 1 - k;
        for (int i = 0; i < 9; i++) {
            int ax = x + 92 + i * 13, ay = y + 88;
            int bx = x + 56, by = y + 12 + i * 10;
            int px = (int) (ax + (bx - ax) * pulse), py = (int) (ay + (by - ay) * pulse);
            int slot = (int) (t * 1.5) % 9;
            g.fill(px, py, px + 12, py + 9 + (int) (3 * (1 - pulse)), i == slot ? Ui.ORANGE : 0xE0201C18);
            g.fill(px + 4, py + 3, px + 8, py + 7, i % 3 == 0 ? 0xFFFFD040 : i % 3 == 1 ? 0xFF60C060 : 0xFF60A0FF);
        }
        g.fill(x + 122, y + 76, x + 210, y + 80, 0xFF20C060);
        crosshair(g, x + 148, y + 50);
    }

    static void rift(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        int cx = x + 148;
        int a = x + 48, b = cx, c = x + 248;
        g.fill(a, y + 54, c, y + 56, 0xFF3A3632);
        portal(g, a, y + 55, t);
        portal(g, c, y + 55, t + 1);
        g.fill(b - 22, y + 36, b + 22, y + 74, s.travel.riftReturn ? 0xFFEF323D : 0xFF356030);
        g.renderOutline(b - 22, y + 36, 44, 38, Ui.MUTED);
        if (!s.travel.riftReturn) g.renderItem(Ui.icon("minecraft:grass_block"), b - 8, y + 47);
        else {
            g.renderOutline(b - 16, y + 60, 32, 6, 0xFFFFFFFF);
            g.fill(b - 14, y + 62, b - 14 + (int) (28 * Math.min(1, since % 2.4 / 2.0)), y + 64, 0xFFFFFFFF);
        }
        double k = (since % 2.4) / 2.0;
        double reach = s.travel.riftReturn ? Math.min(1, k) : Math.min(0.5, k);
        fighter(g, a + (int) ((c - a) * reach), y + 68, 2, FRONT);
        Ui.center(g, "Timerift", a, y + 82, Ui.TEXT);
        Ui.center(g, s.travel.riftReturn ? "/exit" : "Spawn", b, y + 82, Ui.VALUE);
        Ui.center(g, s.travel.riftReturn ? "Timerift" : "...", c, y + 82, Ui.TEXT);
    }

    static void join(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        int cx = x + 148;
        double k = since % 3.0;
        if (s.general.autoJoin) {
            g.renderItem(Ui.icon("minecraft:grass_block"), x + 34, y + 46);
            g.fill(x + 76, y + 50, x + 210, y + 60, 0xFF2A2622);
            g.fill(x + 78, y + 52, x + 78 + (int) (130 * Math.min(1, k / 1.6)), y + 58, Ui.ORANGE);
            Ui.center(g, "ZenkaiSMP", x + 250, y + 70, k > 1.6 ? Ui.VALUE : Ui.MUTED);
            disc(g, x + 250, y + 52, k > 1.6 ? 15 : 13, k > 1.6 ? Ui.ORANGE : 0xFF3A3632);
            g.renderItem(Ui.icon("minecraft:nether_star"), x + 242, y + 44);
        } else {
            boolean click = k > 1.6 && k < 1.9;
            int press = click ? 2 : 0;
            g.fill(cx - 62, y + 40 + press, cx + 62, y + 72, 0xFF801808);
            g.fill(cx - 62, y + 36 + press, cx + 62, y + 66 + press, 0xFFD82818);
            Ui.center(g, "ZenkaiSMP", cx, y + 47 + press, Ui.TEXT);
            double m = Math.min(1, k / 1.5);
            pointer(g, cx + 100 - (int) (80 * m), y + 96 - (int) (38 * m));
        }
    }

    static void photo(GuiGraphics g, int x, int y, double t, double since) {
        int cx = x + 148;
        scene(g, x + 70, y + 8, 156, 94, (int) (Math.sin(t * 0.7) * 30));
        fighter(g, cx, y + 92 - (int) (Math.abs(Math.sin(t * 2)) * 12), 4, FRONT);
        // Viewfinder frame.
        for (int[] c : new int[][]{{x + 76, y + 14, 1, 1}, {x + 220, y + 14, -1, 1},
                {x + 76, y + 96, 1, -1}, {x + 220, y + 96, -1, -1}}) {
            g.fill(Math.min(c[0], c[0] + 14 * c[2]), c[1], Math.max(c[0], c[0] + 14 * c[2]), c[1] + 1, Ui.TEXT);
            g.fill(c[0], Math.min(c[1], c[1] + 14 * c[3]), c[0] + 1, Math.max(c[1], c[1] + 14 * c[3]), Ui.TEXT);
        }
        double flash = since % 2.5;
        if (flash > 1.8 && flash < 2.05) {
            int alpha = (int) (200 * (1 - (flash - 1.8) / 0.25));
            g.fill(x + 70, y + 8, x + 226, y + 102, alpha << 24 | 0xFFFFFF);
        }
        keycap(g, key(ModKeys.PHOTO), x + 36, y + 55, flash > 1.7 && flash < 1.95);
        keycap(g, "F2", x + 260, y + 55, false);
    }

    static void end(GuiGraphics g, int x, int y, double t, double since) {
        int cx = x + 148;
        for (int i = 0; i < 7; i++) {
            double a = t * 0.9 + Math.PI * 2 * i / 7;
            double r = Math.min(1, since / 0.8);
            int px = cx + (int) (Math.cos(a) * 92 * r), py = y + 55 + (int) (Math.sin(a) * 36 * r);
            disc(g, px, py, 8, Ui.ORANGE);
            g.fill(px - 1, py - 3, px + 1, py + 3, 0xFFD02818);
            g.fill(px - 3, py - 1, px + 3, py + 1, 0xFFD02818);
            g.fill(px - 5, py - 4, px - 3, py - 2, 0xC0FFFFFF);
        }
        fighter(g, cx, y + 92 + (int) (Math.sin(t * 2) * 2), 5, FRONT);
        keycap(g, key(ModKeys.MENU), x + 36, y + 98, false);
    }
}
