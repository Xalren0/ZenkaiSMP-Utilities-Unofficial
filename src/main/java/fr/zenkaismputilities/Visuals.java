package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Panneau de gauche : une boule du modpack dans son aura, puis un aperçu propre à l'onglet. */
public final class Visuals {
    private Visuals() {}

    private static final ItemStack[] ORBS = new ItemStack[8];

    /** Boule à n étoiles déjà installée par le modpack, sinon une étoile du Nether. */
    private static ItemStack orb(int stars) {
        if (ORBS[stars] == null) {
            ResourceLocation found = null;
            for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
                String path = id.getPath();
                if (path.equals("dball" + stars)) {
                    found = id;
                    break;
                }
                if (found == null && path.startsWith("dball") && path.contains("" + stars)) found = id;
            }
            ORBS[stars] = Ui.icon(found == null ? "minecraft:nether_star" : found.toString());
        }
        return ORBS[stars];
    }

    private static void aura(GuiGraphics g, int cx, int cy, double time) {
        for (int i = 0; i < 22; i++) {
            double phase = (time * 0.7 + i * 0.137) % 1.0;
            int x = (int) (cx + Math.sin(i * 2.4) * 24 * (1 - phase * 0.5));
            int y = (int) (cy + 20 - phase * 48);
            int size = phase < 0.5 ? 3 : 2;
            int alpha = (int) (220 * (1 - phase));
            g.fill(x, y, x + size, y + size + 2, alpha << 24 | (i % 3 == 0 ? Ui.GLOW : Ui.ORANGE & 0xFFFFFF));
        }
    }

    public static void draw(GuiGraphics g, int tab, int x, int w, int top, int bottom, double time) {
        if (tab == ConfigScreen.SKINS) {
            skins(g, x, w, top, bottom, time);
            return;
        }
        int cx = x + w / 2;
        int y = top;
        if (bottom - top > 170) {
            aura(g, cx, y + 24, time);
            g.pose().pushPose();
            g.pose().translate(cx, y + 24 + Math.sin(time * 2.2) * 3, 0);
            g.pose().scale(2.4f, 2.4f, 1f);
            g.renderItem(orb(tab == 7 ? 4 : tab == ConfigScreen.FAVORITES ? 7 : tab == ConfigScreen.KEYS ? 2 : tab + 1), -8, -8);
            g.pose().popPose();
            y += 56;
        }
        Settings s = Settings.get();
        if (tab == 0) camera(g, x, w, y, s);
        else if (tab == 1) hud(g, x, w, y, s);
        else if (tab == 2) wheel(g, cx, y, s, time);
        else if (tab == 4) general(g, cx, y);
        else if (tab == 7) chat(g, x, w, y, s);
        else if (tab == ConfigScreen.FAVORITES) favorites(g, x, w, y, time);
        else if (tab == ConfigScreen.KEYS) keys(g, cx, y, time);
        else about(g, cx, y, time);
    }

    /** Le joueur lui-même, avec la tenue choisie, qui se tourne d'un côté à l'autre. */
    private static void skins(GuiGraphics g, int x, int w, int top, int bottom, double time) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) return;
        float look = x + w / 2f + (float) Math.sin(time * 0.8) * 90;
        net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, top, x + w, bottom,
                Math.min((bottom - top) / 3, w / 2), 0.0625f, look, (top + bottom) / 2f, player);
    }

    /** Les trois touches les plus utiles, appuyées l'une après l'autre. */
    private static void keys(GuiGraphics g, int cx, int y, double time) {
        int down = (int) (time * 1.2) % 3;
        Sketch.keycap(g, Sketch.key(ClientEvents.MENU), cx, y + 14, down == 0);
        Sketch.keycap(g, Sketch.key(ClientEvents.WHEEL), cx, y + 42, down == 1);
        Sketch.keycap(g, Sketch.key(ClientEvents.SPELLS), cx, y + 70, down == 2);
    }

    private static final String[] STAR = {"....#....", "....#....", "...###...", "#########", ".#######.", "..#####..", "..#####..", ".###.###.", ".#.....#."};

    /** Une étoile qui respire, et ce qu'il faut faire pour remplir l'onglet. */
    private static void favorites(GuiGraphics g, int x, int w, int y, double time) {
        float beat = (float) (4 + Math.sin(time * 2.4) * 0.25);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + 30, 0);
        g.pose().scale(beat, beat, 1f);
        g.pose().translate(-4.5f, -4.5f, 0);
        Ui.sprite(g, STAR, 0, 0, Ui.ORANGE);
        g.pose().popPose();
        int line = y + 60;
        for (var part : Ui.split(L.t("Your settings, all in one place. Click the star in front of any setting to add it here or remove it.",
                "Tes réglages, tous au même endroit. Clique l'étoile devant un réglage pour l'ajouter ici ou le retirer."), w)) {
            Ui.draw(g, part, x, line, Ui.LABEL);
            line += 10;
        }
    }

    /** Coeur en pixels qui bat, avec de petits coeurs qui s'envolent. */
    private static void about(GuiGraphics g, int cx, int y, double time) {
        float beat = (float) (1 + Math.max(0, Math.sin(time * 4)) * 0.12);
        heart(g, cx, y + 34, 6 * beat, Ui.ORANGE);
        heart(g, cx, y + 34, 4.5f * beat, 0xFFE8323C);
        for (int i = 0; i < 6; i++) {
            double phase = (time * 0.35 + i / 6.0) % 1.0;
            int alpha = (int) (230 * (1 - phase));
            if (alpha < 8) continue;
            heart(g, cx + (int) (Math.sin(i * 2.1 + phase * 4) * 40), y + 120 - (int) (phase * 60),
                    1.5f, alpha << 24 | 0xFF6B7A);
        }
        Ui.center(g, "@Xaalren", cx, y + 132, Ui.VALUE);
    }

    private static final String[] HEART = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};

    private static void heart(GuiGraphics g, int cx, int cy, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(-3.5f, -3f, 0);
        Ui.sprite(g, HEART, 0, 0, color);
        g.pose().popPose();
    }

    private static int screenHeight(int w) {
        Minecraft mc = Minecraft.getInstance();
        return Math.min(80, w * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getGuiScaledWidth()));
    }

    private static void monitor(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, Ui.ORANGE);
        g.fill(x, y, x + w, y + h, 0xFF26486B);
        g.fill(x, y + h * 3 / 5, x + w, y + h, 0xFF2F5A34);
    }

    private static void line(GuiGraphics g, int x, int w, int y, String label, String value) {
        Ui.draw(g, label, x, y, Ui.LABEL);
        Ui.draw(g, value, x + w - Ui.width(value), y, Ui.VALUE);
    }

    private static void camera(GuiGraphics g, int x, int w, int y, Settings s) {
        Settings.Profile p = s.profile();
        int h = screenHeight(w);
        monitor(g, x, y, w, h);
        int px = (int) (x + w / 2.0 * (1 + p.side));
        int py = (int) (y + h / 2.0 * (1 + p.screenPos));
        int size = (int) Math.max(3, Math.min(14, 45 / (p.distance + 2)));
        g.enableScissor(x, y, x + w, y + h);
        g.fill(px - size / 2, py - size, px + size / 2 + 1, py, 0xFF161412);
        g.fill(px - size, py, px + size + 1, py + size * 2, Ui.ORANGE);
        g.disableScissor();
        line(g, x, w, y + h + 8, s.zoomLocked ? L.t("Zoom (locked)", "Zoom (bloqué)") : "Zoom",
                String.format("%.1f", p.distance));
        line(g, x, w, y + h + 20, "FOV", "" + Math.round(p.fov));
    }

    private static void hud(GuiGraphics g, int x, int w, int y, Settings s) {
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        int h = screenHeight(w);
        monitor(g, x, y, w, h);
        String[] ids = {HudLayout.HOTBAR, HudLayout.CHAT, "minecraft:armor_level",
                "minecraft:player_health", "dragonminez:xenoversehud"};
        g.enableScissor(x, y, x + w, y + h);
        for (String id : ids) {
            if (s.isHidden(id)) continue;
            double[] r = HudLayout.shown(id, sw, sh);
            int left = x + (int) (r[0] * w / sw), top = y + (int) (r[1] * h / sh);
            g.fill(left, top, left + Math.max(2, (int) (r[2] * w / sw)),
                    top + Math.max(2, (int) (r[3] * h / sh)), 0xD0000000 | Ui.ORANGE & 0xFFFFFF);
        }
        g.disableScissor();
        line(g, x, w, y + h + 8, L.t("Size", "Taille"), Math.round(s.hudScale * 100) + "%");
        line(g, x, w, y + h + 20, L.t("Hotbar", "Barre"), s.hotbarVertical ? L.t("Vertical", "Verticale")
                : L.t("Horizontal", "Horizontale"));
        line(g, x, w, y + h + 32, "Borderless", ConfigScreen.onOff(s.borderless));
    }

    private static final float[] LIT = new float[Settings.MAX_SHORTCUTS];

    private static void wheel(GuiGraphics g, int cx, int y, Settings s, double time) {
        // Les deux roues à tour de rôle, si celle des sorts sert.
        if (SpellWheel.available() && time % 8 > 4) {
            SetupArt.wheel(g, cx, y + 46, time);
            return;
        }
        List<Settings.Shortcut> list = s.wheels.get(0);
        int count = Math.min(list.size(), Settings.MAX_SHORTCUTS);
        int cy = y + 42;
        int lit = count == 0 ? -1 : (int) (time * 1.5) % count;
        // La vraie roue, avec le dessin et les couleurs choisis.
        for (int i = 0; i < LIT.length; i++) LIT[i] = i == lit ? 1 : 0;
        g.pose().pushPose();
        g.pose().translate(cx, cy + 4, 0);
        g.pose().scale(0.58f, 0.58f, 1f);
        WheelSkin.draw(g, s.wheelStyle, list, LIT, 1, s.wheelOpacity / 0.6, true);
        g.pose().popPose();
        if (lit >= 0) Ui.center(g, list.get(lit).label, cx, y + 106, Ui.VALUE);
    }

    /** Un petit chat : un joueur, une insulte censurée, un ignoré barré. */
    private static void chat(GuiGraphics g, int x, int w, int y, Settings s) {
        int h = screenHeight(w);
        monitor(g, x, y, w, h);
        g.fill(x + 4, y + h - 44, x + w - 4, y + h - 4, 0xA0000000);
        String[] lines = {"Goku", "Vegeta", "Frieza"};
        for (int i = 0; i < lines.length; i++) {
            int top = y + h - 41 + i * 12, start = x + 12 + Ui.width(lines[i]);
            boolean blocked = i == 2 && s.ignoreOn;
            Ui.draw(g, lines[i], x + 7, top, blocked ? Ui.MUTED : Ui.VALUE);
            if (i == 1 && s.chatFilter) Ui.draw(g, "*****", start, top, Ui.TEXT);
            else g.fill(start, top + 2, x + w - 14, top + 6, blocked ? 0xFF55504A : Ui.LABEL);
            if (blocked) g.fill(x + 6, top + 4, x + w - 12, top + 5, 0xFFD23A32);
        }
        line(g, x, w, y + h + 8, L.t("Announcements", "Annonces"), AdScreen.count());
        line(g, x, w, y + h + 20, L.t("Ignored", "Ignorés"), "" + s.ignored.size());
    }

    private static void general(GuiGraphics g, int cx, int y) {
        Ui.logo(g, cx, y, 48);
        Ui.center(g, L.t("Everything is saved", "Tout est enregistré"), cx, y + 58, Ui.VALUE);
        Ui.center(g, L.t("automatically", "automatiquement"), cx, y + 69, Ui.VALUE);
    }
}
