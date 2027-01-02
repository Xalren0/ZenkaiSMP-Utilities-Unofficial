package fr.zenkaismputilities.ui;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;

/** Small drawings shared by the setup slides, the news and the tutorial: warrior, scenery, keys... */
public final class Sketch {
    private Sketch() {}

    /** Small warrior: K hair, S skin, E eyes, O outfit, B belt and boots. */
    public static final String[] BACK = {
            "..K..KK..K..", "..KKKKKKKK..", ".KKKKKKKKKK.", "..KKKKKKKK..", "..KKKKKKKK..",
            "...KKKKKK...", ".OOOKKKKOOO.", "SOOOOOOOOOOS", "SSOOOOOOOOSS", "SS.OOOOOO.SS",
            "...BBBBBB...", "...OOOOOO...", "...OO..OO...", "...OO..OO...", "..BBB..BBB.."};
    public static final String[] FRONT = {
            "..K..KK..K..", "..KKKKKKKK..", ".KKKKKKKKKK.", "..KSSKSSSK..", "..SESSSSES..",
            "...SSSSSS...", ".OOOSSSSOOO.", "SOOOOBBOOOOS", "SSOOOOOOOOSS", "SS.OOOOOO.SS",
            "...BBBBBB...", "...OOOOOO...", "...OO..OO...", "...OO..OO...", "..BBB..BBB.."};

    public static String key(KeyMapping key) {
        return key.isUnbound() ? "?" : key.getTranslatedKeyMessage().getString();
    }

    public static double ease(double k) {
        return k * k * (3 - 2 * k);
    }

    public static void slot(GuiGraphics g, int x, int y, boolean held) {
        g.fill(x, y, x + 20, y + 20, held ? Ui.ORANGE : Ui.LINE);
        g.fill(x + 1, y + 1, x + 19, y + 19, 0xFF1C1914);
    }

    public static void stack(GuiGraphics g, int x, int y, int count) {
        Ui.drawIcon(g, "dragonminez:senzu_bean", x, y);
        String text = "" + count;
        // Over the item, as in an inventory.
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        Ui.draw(g, text, x + 17 - Ui.width(text), y + 9, Ui.TEXT);
        g.pose().popPose();
    }

    public static void fighter(GuiGraphics g, int cx, int feet, int size, String[] sprite) {
        int x = cx - sprite[0].length() * size / 2, y = feet - sprite.length * size;
        for (int row = 0; row < sprite.length; row++) {
            for (int col = 0; col < sprite[row].length(); col++) {
                int color = switch (sprite[row].charAt(col)) {
                    case 'K' -> 0xFF231F2E;
                    case 'S' -> 0xFFE8AC7C;
                    case 'E' -> 0xFF101010;
                    case 'O' -> 0xFFF07A14;
                    case 'B' -> 0xFF2850A0;
                    default -> 0;
                };
                if (color != 0) g.fill(x + col * size, y + row * size, x + (col + 1) * size, y + (row + 1) * size, color);
            }
        }
    }

    /** Sky, mountain and ground; sway shifts the scenery to show the camera movement. */
    public static void scene(GuiGraphics g, int x, int y, int w, int h, int sway) {
        g.fillGradient(x, y, x + w, y + h * 2 / 3, 0xFF3C78C8, 0xFF9CC8F0);
        for (int i = 0; i < 40; i++) {
            int left = Math.max(x, x + w / 2 - sway / 3 - i), right = Math.min(x + w, x + w / 2 - sway / 3 + i);
            g.fill(left, y + h * 2 / 3 - 40 + i, right, y + h * 2 / 3 - 39 + i, 0xFF6A6478);
        }
        g.fill(x, y + h * 2 / 3, x + w, y + h, 0xFF5A9048);
        for (int i = 0; i < 6; i++) {
            int gx = x + Math.floorMod(i * 41 - sway, w - 8);
            g.fill(gx, y + h * 2 / 3 + 6 + (i % 3) * 8, gx + 8, y + h * 2 / 3 + 8 + (i % 3) * 8, 0xFF3E6C34);
        }
    }

    public static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt((double) r * r - dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    public static void line(GuiGraphics g, int x1, int y1, int x2, int y2, int thick, int color) {
        int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
        for (int i = 0; i <= steps; i++) {
            int px = x1 + (x2 - x1) * i / steps, py = y1 + (y2 - y1) * i / steps;
            g.fill(px, py, px + thick, py + thick, color);
        }
    }

    public static void crosshair(GuiGraphics g, int x, int y) {
        g.fill(x - 4, y, x + 5, y + 1, 0xFFFFFFFF);
        g.fill(x, y - 4, x + 1, y + 5, 0xFFFFFFFF);
    }

    /** Keyboard key, pressed or not. */
    public static void keycap(GuiGraphics g, String label, int cx, int cy, boolean pressed) {
        int half = Math.min(32, Math.max(10, Ui.width(label) / 2 + 5)), drop = pressed ? 2 : 0;
        g.fill(cx - half, cy - 7, cx + half, cy + 11, 0xFF6A6460);
        g.fill(cx - half, cy - 9 + drop, cx + half, cy + 7 + drop, pressed ? Ui.ORANGE : 0xFFD8D4D0);
        Ui.center(g, label, cx, cy - 5 + drop, half * 2 - 4, pressed ? Ui.TEXT : 0xFF303030);
    }

    public static void mouse(GuiGraphics g, int x, int y, boolean right) {
        g.fill(x, y + 2, x + 24, y + 36, 0xFFD8D4D0);
        g.fill(x + 2, y, x + 22, y + 38, 0xFFD8D4D0);
        g.fill(x + 13, y + 2, x + 22, y + 16, right ? Ui.ORANGE : 0xFFB0ACA8);
        g.fill(x + 11, y, x + 13, y + 17, 0xFF6A6460);
        g.fill(x, y + 16, x + 24, y + 17, 0xFF6A6460);
    }

    public static void eye(GuiGraphics g, int x, int y) {
        disc(g, x, y, 8, Ui.ORANGE);
        disc(g, x, y, 5, 0xFFFFFFFF);
        disc(g, x, y, 2, 0xFF101010);
    }

    public static void portal(GuiGraphics g, int cx, int cy, double t) {
        for (int i = 0; i < 4; i++) {
            int r = 20 - i * 5 + (int) (Math.sin(t * 4 + i) * 2);
            disc(g, cx, cy, Math.max(2, r), i % 2 == 0 ? 0xFF6828B0 : 0xFFB060F0);
        }
    }

    public static void pointer(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 12; i++) g.fill(x, y + i, x + 1 + i * 2 / 3, y + i + 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 10, x + 6, y + 16, 0xFFFFFFFF);
    }

    public static void flag(GuiGraphics g, int which, int x, int y) {
        int w = 36, h = 24;
        switch (which) {
            case 0 -> {
                for (int i = 0; i < 8; i++) g.fill(x, y + i * 3, x + w, y + i * 3 + 3, i % 2 == 0 ? 0xFFC02030 : 0xFFFFFFFF);
                g.fill(x, y, x + 18, y + 12, 0xFF203878);
                for (int i = 0; i < 12; i++) g.fill(x + 2 + (i % 4) * 4, y + 2 + (i / 4) * 4, x + 3 + (i % 4) * 4, y + 3 + (i / 4) * 4,
                        0xFFFFFFFF);
            }
            case 1 -> {
                g.fill(x, y, x + 12, y + h, 0xFF1E46A0);
                g.fill(x + 12, y, x + 24, y + h, 0xFFFFFFFF);
                g.fill(x + 24, y, x + w, y + h, 0xFFD02838);
            }
            case 2 -> {
                g.fill(x, y, x + w, y + h, 0xFFC0182C);
                g.fill(x, y + 6, x + w, y + 18, 0xFFF8C020);
                g.fill(x + 8, y + 9, x + 13, y + 15, 0xFFB04020);
            }
            default -> {
                g.fill(x, y, x + w, y + h, 0xFF108838);
                for (int i = -9; i <= 9; i++) {
                    int half = 15 - Math.abs(i) * 15 / 10;
                    g.fill(x + 18 - half, y + 12 + i, x + 18 + half, y + 13 + i, 0xFFF8D020);
                }
                disc(g, x + 18, y + 12, 5, 0xFF182870);
                g.fill(x + 14, y + 11, x + 23, y + 12, 0xFFFFFFFF);
            }
        }
    }
}
