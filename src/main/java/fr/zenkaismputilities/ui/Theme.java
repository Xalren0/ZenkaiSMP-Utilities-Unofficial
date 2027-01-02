package fr.zenkaismputilities.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Menu themes: the mod's own, then one per Legendary reward of /trophies (same internal names as the server). The background and frame
 * come from the modpack, never copied; without them, only the colours change. The last one, "My colours", takes the mod's own with the
 * player's colour or gradient.
 */
public final class Theme {
    private Theme() {}

    /**
     * main, light, dark: buttons and frames. ink: panel background. value: values. shade: veil laid on the image, from 0 to 255. end:
     * second colour of the gradient, equal to main when there is none. scene: how the image fills the whole menu.
     */
    public record Look(String id, int main, int light, int dark, int ink, int value, int shade, int end, Scene scene) {
        private static Look of(String id, int main, int light, int dark, int ink, int value, int shade, Scene scene) {
            return new Look(id, 0xFF000000 | main, 0xFF000000 | light, 0xFF000000 | dark, 0xFF000000 | ink, 0xFF000000 | value, shade,
                    0xFF000000 | main, scene);
        }

        /** The player's one or two colours, on a dark background that takes a little of both. */
        private static Look painted(int main, int end) {
            return new Look(CUSTOM, 0xFF000000 | main, mix(main, 0xFFFFFF, 0.32), mix(end, 0x000000, 0.32),
                    mix(0x100F14, mix(main, end, 0.5), 0.07), mix(main, 0xFFFFFF, 0.62), 0, 0xFF000000 | end, NOWHERE);
        }

        /** Background of a card over the scenery, without opacity. */
        int card() {
            return mix(ink, main, 0.10) & 0xFFFFFF;
        }

        int cardLit() {
            return mix(ink, main, 0.30) & 0xFFFFFF;
        }

        /** Opacity of a card at its top and at its bottom, from 0 to 255. */
        int top() {
            return scene.top() * 255 / 100;
        }

        int bottom() {
            return scene.bottom() * 255 / 100;
        }

        ResourceLocation art(String kind) {
            return new ResourceLocation("zenkaiextra", "textures/gui/social/" + kind + "_" + id + ".png");
        }
    }

    /**
     * All in percent. middle: height, in the image, of the middle of the band kept on screen. veil: dark veil over it. top, bottom:
     * opacity of the cards, so that every text stays readable. mirrored: the reflection of the image comes first, on the left.
     */
    public record Scene(int middle, int veil, int top, int bottom, boolean mirrored) {
        private Scene(int middle, int veil, int top, int bottom) {
            this(middle, veil, top, bottom, false);
        }
    }

    private static final Scene NOWHERE = new Scene(50, 0, 100, 100);
    static final String CUSTOM = "custom";
    public static final Look DEFAULT = Look.of("", 0xFF9C08, 0xFFC04D, 0xB35C00, 0x161412, 0xFFE593, 0, NOWHERE);

    public static final List<Look> ALL = List.of(DEFAULT,
            Look.of("dragon_orbit", 0xC98412, 0xFFD95E, 0x7D4A07, 0x07191D, 0xFFE27A, 0xD2,
                    new Scene(52, 22, 74, 88)),
            Look.of("shenron_coil", 0x2A9443, 0x62D478, 0x0F4A24, 0x05120A, 0xC4F5A0, 0xB4,
                    new Scene(45, 0, 55, 80)),
            Look.of("legend_aura", 0x4F9428, 0xA6E65A, 0x234A12, 0x190607, 0xFFC08A, 0xAA,
                    new Scene(52, 0, 58, 82)),
            Look.of("ultra_silver", 0x6F839B, 0xCFDBE6, 0x39475A, 0x090E1C, 0xE4EEFF, 0xB4,
                    new Scene(62, 0, 60, 82)),
            Look.of("hakai_ring", 0x8E35D8, 0xC078FF, 0x4A1880, 0x12071D, 0xFFD77A, 0xB4,
                    new Scene(42, 0, 58, 82, true)),
            Look.of("time_rings", 0x1F9673, 0x78E8C4, 0x0E4A3C, 0x0A1A18, 0xFFE99A, 0xDC,
                    new Scene(62, 45, 80, 90)),
            Look.of("nebula_steps", 0x2F5CC0, 0x86B4FF, 0x12285A, 0x08081E, 0xFFC4E4, 0xB0,
                    new Scene(33, 0, 55, 80, true)),
            Look.of("full_moon", 0x465A94, 0xA9BADF, 0x2A3654, 0x060C1A, 0xE8EEFF, 0xA0,
                    new Scene(60, 0, 50, 78)),
            Look.of("guardian_wings", 0xCC861A, 0xFFE69A, 0x7A4A08, 0x0B1828, 0xFFE9A8, 0xD6,
                    new Scene(62, 30, 80, 90)),
            Look.of("zenkai_crown", 0x2F8098, 0xC8F2F8, 0x1A4A5C, 0x071C24, 0xFFD9A0, 0xD0,
                    new Scene(55, 22, 74, 88)),
            Look.painted(0xFF9C08, 0xFF9C08));

    /** My colours, only created again when the player changes them. */
    private static Look painted = ALL.get(ALL.size() - 1);

    public static Look painted() {
        Settings s = Settings.get();
        int main = 0xFF000000 | s.look.customA, end = s.look.customGradient ? 0xFF000000 | s.look.customB : main;
        if (painted.main() != main || painted.end() != end) painted = Look.painted(main, end);
        return painted;
    }

    /** The theme of a thumbnail, with the current colours. */
    static Look look(int index) {
        Look look = ALL.get(index);
        return look.id().equals(CUSTOM) ? painted() : look;
    }

    /** Rank of the displayed theme. */
    static int index() {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(current.id())) return i;
        return 0;
    }

    private static Look current = DEFAULT;
    private static ResourceLocation back, border;
    public static Look current() {
        return current;
    }

    /** A theme other than the mod's own is displayed. */
    public static boolean on() {
        return current != DEFAULT;
    }

    public static boolean known(String id) {
        for (Look look : ALL) if (look.id().equals(id)) return true;
        return false;
    }

    /** Applies the chosen theme when unlocked; otherwise the mod's own, without forgetting the choice. */
    public static void refresh() {
        Look wanted = DEFAULT;
        String id = Settings.get().look.theme;
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(id) && Trophies.owned(id)) wanted = look(i);
        if (wanted == current) return;
        current = wanted;
        boolean art = wanted != DEFAULT && !id.equals(CUSTOM) && present(wanted.art("bg")) && present(wanted.art("frame"));
        back = art ? wanted.art("bg") : null;
        border = art ? wanted.art("frame") : null;
        Ui.colors(wanted);
        Market.colors(wanted);
    }

    public static boolean present(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
    }

    /** The images of the current theme are in the modpack. */
    public static boolean art() {
        return back != null;
    }

    /** Opaque colour between a and b, k from 0 to 1. */
    public static int mix(int a, int b, double k) {
        int color = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            color = color << 8 | (int) Math.round(from + (to - from) * k);
        }
        return color;
    }

    /** Like mix, opacity included. */
    static int blend(int a, int b, double k) {
        int from = a >>> 24, to = b >>> 24;
        return (int) Math.round(from + (to - from) * k) << 24 | mix(a, b, k) & 0xFFFFFF;
    }

    /** What the player chose for the menus. Outside a world, there is nothing to see behind them. */
    public static double clear() {
        return Minecraft.getInstance().level == null ? 0 : Settings.get().look.menuClear;
    }

    private static int lighter(int color, double part) {
        return (int) Math.round((color >>> 24) * (1 - part)) << 24 | color & 0xFFFFFF;
    }

    /** A colour laid over the whole game: gone at 100%. */
    public static int veil(int color) {
        return lighter(color, clear());
    }

    /** The background of a panel: always dark enough for its texts. */
    public static int panel(int color) {
        return lighter(color, clear() * 0.6);
    }

    /** The theme image behind a panel, under a dark veil so that texts stay readable. */
    public static void backdrop(GuiGraphics g, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, (float) (1 - clear() * 0.6));
        scenery(g, x, y, w, h);
        g.setColor(1f, 1f, 1f, 1f);
        g.fill(x, y, x + w, y + h, panel(current.shade() << 24 | current.ink() & 0xFFFFFF));
    }

    /** Behind the whole menu: the scenery of a trophy and its frame, or both colours of the player. False: the theme has nothing there. */
    public static boolean behind(GuiGraphics g, int w, int h, double k) {
        if (back != null) {
            RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, (float) (k * (1 - clear())));
            scenery(g, 0, 0, w, h);
            g.setColor(1f, 1f, 1f, (float) k);
            border(g, 0, 0, w, h);
            g.setColor(1f, 1f, 1f, 1f);
            int veil = (int) (current.scene().veil() * 2.55 * k);
            if (veil > 0) g.fill(EDGE, EDGE, w - EDGE, h - EDGE, veil(veil << 24 | current.ink() & 0xFFFFFF));
            return true;
        }
        if (!current.id().equals(CUSTOM)) return false;
        g.fill(0, 0, w, h, veil((int) (0xB8 * k) << 24));
        int alpha = veil((int) (0x4D * k) << 24);
        Ui.slant(g, 0, 0, w, h, alpha | current.main() & 0xFFFFFF, alpha | current.end() & 0xFFFFFF);
        return true;
    }

    /**
     * The image fills the area without distortion. It is taller than wide: a wide area gets the image and its reflection side by side,
     * which keeps its pixels small and its scenery recognisable.
     */
    private static void scenery(GuiGraphics g, int x, int y, int w, int h) {
        if (h > w) {
            float scale = Math.max(w / 70f, h / 116f);
            int across = Math.max(1, Math.min(70, Math.round(w / scale))), down = Math.max(1, Math.min(116, Math.round(h / scale)));
            g.blit(back, x, y, w, h, (70 - across) / 2f, (116 - down) * 0.55f, across, down, 70, 116);
            return;
        }
        float scale = Math.max(w / 140f, h / 79f);
        int across = Math.max(1, Math.min(70, Math.round(w / scale / 2))), down = Math.max(1, Math.min(79, Math.round(h / scale))),
                left = w / 2;
        float from = Math.max(0, Math.min(116 - down, current.scene().middle() * 1.16f - down / 2f));
        // A negative width reads the image backwards. Both halves meet at the same column of the image.
        if (current.scene().mirrored()) {
            g.blit(back, x, y, left, h, across, from, -across, down, 70, 116);
            g.blit(back, x + left, y, w - left, h, 0f, from, across, down, 70, 116);
        } else {
            g.blit(back, x, y, left, h, 70 - across, from, across, down, 70, 116);
            g.blit(back, x + left, y, w - left, h, 70f, from, -across, down, 70, 116);
        }
    }

    private static final int CORNER = 12, EDGE = 5, FRAME_W = 140, FRAME_H = 232;

    /** Theme frame: corners intact, edges repeated. */
    static void border(GuiGraphics g, int x, int y, int w, int h) {
        int right = x + w - CORNER, bottom = y + h - CORNER;
        for (int px = x + CORNER; px < right; px += FRAME_W - 2 * CORNER) {
            int part = Math.min(FRAME_W - 2 * CORNER, right - px);
            piece(g, px, y, part, EDGE, CORNER, 0);
            piece(g, px, y + h - EDGE, part, EDGE, CORNER, FRAME_H - EDGE);
        }
        for (int py = y + CORNER; py < bottom; py += FRAME_H - 2 * CORNER) {
            int part = Math.min(FRAME_H - 2 * CORNER, bottom - py);
            piece(g, x, py, EDGE, part, 0, CORNER);
            piece(g, x + w - EDGE, py, EDGE, part, FRAME_W - EDGE, CORNER);
        }
        piece(g, x, y, CORNER, CORNER, 0, 0);
        piece(g, right, y, CORNER, CORNER, FRAME_W - CORNER, 0);
        piece(g, x, bottom, CORNER, CORNER, 0, FRAME_H - CORNER);
        piece(g, right, bottom, CORNER, CORNER, FRAME_W - CORNER, FRAME_H - CORNER);
    }

    private static void piece(GuiGraphics g, int x, int y, int w, int h, int u, int v) {
        g.blit(border, x, y, w, h, u, v, w, h, FRAME_W, FRAME_H);
    }

    private static final int COUNT = ALL.size();
    /** Images of the thumbnails and of the preview, looked up only once; null when the modpack does not have them. */
    private static final ResourceLocation[][] ART = new ResourceLocation[COUNT][];
    private static final String[] KINDS = {"mini_bg", "mini_frame", "bg", "frame"};

    private static ResourceLocation[] images(int index) {
        if (ART[index] == null) {
            ART[index] = new ResourceLocation[KINDS.length];
            for (int i = 0; i < KINDS.length && index > 0; i++) {
                ResourceLocation id = ALL.get(index).art(KINDS[i]);
                if (present(id)) ART[index][i] = id;
            }
        }
        return ART[index];
    }

    /** Square thumbnail of a theme. */
    public static void card(GuiGraphics g, int index, int x, int y, int size) {
        ResourceLocation[] art = images(index);
        Look look = look(index);
        if (art[0] == null || art[1] == null) {
            plain(g, look, x, y, size, size);
            if (index == 0 || look.id().equals(CUSTOM)) g.blit(Ui.EMBLEM, x + 7, y + 7, size - 14, size - 14, 0f, 0f, 64, 64, 64, 64);
            return;
        }
        g.blit(art[0], x + 2, y + 2, size - 4, size - 4, 0f, 0f, 23, 23, 23, 23);
        g.blit(art[1], x, y, size, size, 0f, 0f, 46, 46, 46, 46);
    }

    /** Portrait of a theme, as on the server screen: 140 x 232, reduced to the given width. */
    public static void portrait(GuiGraphics g, int index, int x, int y, int w) {
        ResourceLocation[] art = images(index);
        int h = w * FRAME_H / FRAME_W;
        if (art[2] == null || art[3] == null) {
            plain(g, look(index), x, y, w, h);
            return;
        }
        g.blit(art[2], x + 1, y + 1, w - 2, h - 2, 0f, 0f, 70, 116, 70, 116);
        g.blit(art[3], x, y, w, h, 0f, 0f, FRAME_W, FRAME_H, FRAME_W, FRAME_H);
    }

    private static void plain(GuiGraphics g, Look look, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        Ui.slant(g, x + 1, y + 1, x + w - 1, y + h - 1, look.main(), look.end());
        if (look.end() == look.main()) g.fill(x + 1, y + 1, x + w - 1, y + 2, look.light());
        g.fill(x + 4, y + 4, x + w - 4, y + h - 4, look.ink());
    }
}
