package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Thèmes des menus : celui du mod, puis un par récompense Legendary de /trophies (mêmes noms internes que le serveur).
 * Le fond et le cadre viennent du modpack, jamais copiés ; sans eux, seules les couleurs changent.
 * Le dernier, « Mes couleurs », reprend celui du mod avec la couleur ou le dégradé du joueur.
 */
final class Theme {
    private Theme() {}

    /**
     * main, light, dark : boutons et cadres. ink : fond des panneaux. value : valeurs. shade : voile posé sur l'image, de 0 à 255.
     * end : seconde couleur du dégradé, égale à main s'il n'y en a pas.
     */
    record Look(String id, int main, int light, int dark, int ink, int value, int shade, int end) {
        private static Look of(String id, int main, int light, int dark, int ink, int value, int shade) {
            return new Look(id, 0xFF000000 | main, 0xFF000000 | light, 0xFF000000 | dark, 0xFF000000 | ink, 0xFF000000 | value, shade,
                    0xFF000000 | main);
        }

        /** Le thème du mod, repeint : mêmes panneaux sombres, seules les couleurs vives changent. */
        private static Look painted(int main, int end) {
            return new Look(CUSTOM, 0xFF000000 | main, mix(main, 0xFFFFFF, 0.32), mix(end, 0x000000, 0.32), DEFAULT.ink(),
                    mix(main, 0xFFFFFF, 0.62), 0, 0xFF000000 | end);
        }

        ResourceLocation art(String kind) {
            return new ResourceLocation("zenkaiextra", "textures/gui/social/" + kind + "_" + id + ".png");
        }
    }

    static final String CUSTOM = "custom";
    static final Look DEFAULT = Look.of("", 0xFF9C08, 0xFFC04D, 0xB35C00, 0x161412, 0xFFE593, 0);

    static final List<Look> ALL = List.of(DEFAULT,
            Look.of("dragon_orbit", 0xC98412, 0xFFD95E, 0x7D4A07, 0x07191D, 0xFFE27A, 0xD2),
            Look.of("shenron_coil", 0x2A9443, 0x62D478, 0x0F4A24, 0x05120A, 0xC4F5A0, 0xB4),
            Look.of("legend_aura", 0x4F9428, 0xA6E65A, 0x234A12, 0x190607, 0xFFC08A, 0xAA),
            Look.of("ultra_silver", 0x6F839B, 0xCFDBE6, 0x39475A, 0x090E1C, 0xE4EEFF, 0xB4),
            Look.of("hakai_ring", 0x8E35D8, 0xC078FF, 0x4A1880, 0x12071D, 0xFFD77A, 0xB4),
            Look.of("time_rings", 0x1F9673, 0x78E8C4, 0x0E4A3C, 0x0A1A18, 0xFFE99A, 0xDC),
            Look.of("nebula_steps", 0x2F5CC0, 0x86B4FF, 0x12285A, 0x08081E, 0xFFC4E4, 0xB0),
            Look.of("full_moon", 0x465A94, 0xA9BADF, 0x2A3654, 0x060C1A, 0xE8EEFF, 0xA0),
            Look.of("guardian_wings", 0xCC861A, 0xFFE69A, 0x7A4A08, 0x0B1828, 0xFFE9A8, 0xD6),
            Look.of("zenkai_crown", 0x2F8098, 0xC8F2F8, 0x1A4A5C, 0x071C24, 0xFFD9A0, 0xD0),
            Look.painted(0xFF9C08, 0xFF9C08));

    /** Mes couleurs, recréé seulement quand le joueur les change. */
    private static Look painted = ALL.get(ALL.size() - 1);

    static Look painted() {
        Settings s = Settings.get();
        int main = 0xFF000000 | s.customA, end = s.customGradient ? 0xFF000000 | s.customB : main;
        if (painted.main() != main || painted.end() != end) painted = Look.painted(main, end);
        return painted;
    }

    /** Le thème d'une vignette, avec les couleurs du moment. */
    static Look look(int index) {
        Look look = ALL.get(index);
        return look.id().equals(CUSTOM) ? painted() : look;
    }

    /** Rang du thème affiché. */
    static int index() {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(current.id())) return i;
        return 0;
    }

    private static Look current = DEFAULT;
    private static ResourceLocation back, border;
    static Look current() {
        return current;
    }

    /** Un autre thème que celui du mod est affiché. */
    static boolean on() {
        return current != DEFAULT;
    }

    static boolean known(String id) {
        for (Look look : ALL) if (look.id().equals(id)) return true;
        return false;
    }

    /** Applique le thème choisi, s'il est débloqué ; sinon celui du mod, sans oublier le choix. */
    static void refresh() {
        Look wanted = DEFAULT;
        String id = Settings.get().theme;
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(id) && Trophies.owned(id)) wanted = look(i);
        if (wanted == current) return;
        current = wanted;
        boolean art = wanted != DEFAULT && !id.equals(CUSTOM) && present(wanted.art("bg")) && present(wanted.art("frame"));
        back = art ? wanted.art("bg") : null;
        border = art ? wanted.art("frame") : null;
        Ui.colors(wanted);
        Market.colors(wanted);
    }

    static boolean present(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
    }

    /** Les images du thème en cours sont dans le modpack. */
    static boolean art() {
        return back != null;
    }

    /** Couleur opaque entre a et b, k de 0 à 1. */
    static int mix(int a, int b, double k) {
        int color = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            color = color << 8 | (int) Math.round(from + (to - from) * k);
        }
        return color;
    }

    /** L'image du thème remplit la zone sans se déformer, sous un voile sombre pour que les textes restent lisibles. */
    static void backdrop(GuiGraphics g, int x, int y, int w, int h) {
        float scale = Math.max(w / 70f, h / 116f);
        int across = Math.max(1, Math.min(70, Math.round(w / scale))), down = Math.max(1, Math.min(116, Math.round(h / scale)));
        g.blit(back, x, y, w, h, (70 - across) / 2f, (116 - down) * 0.55f, across, down, 70, 116);
        g.fill(x, y, x + w, y + h, current.shade() << 24 | current.ink() & 0xFFFFFF);
    }

    private static final int CORNER = 12, EDGE = 5, FRAME_W = 140, FRAME_H = 232;

    /** Cadre du thème : coins intacts, bords répétés. */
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
    /** Images des vignettes et de l'aperçu, cherchées une seule fois ; null si le modpack ne les a pas. */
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

    /** Vignette carrée d'un thème. */
    static void card(GuiGraphics g, int index, int x, int y, int size) {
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

    /** Portrait d'un thème, comme sur l'écran du serveur : 140 x 232, réduit à la largeur donnée. */
    static void portrait(GuiGraphics g, int index, int x, int y, int w) {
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
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, look.main(), look.end());
        g.fill(x + 1, y + 1, x + w - 1, y + 2, look.light());
        g.fill(x + 4, y + 4, x + w - 4, y + h - 4, look.ink());
    }
}
