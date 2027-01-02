package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.session.SessionPanel;
import fr.zenkaismputilities.session.TimerPanels;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What the editor knows about each element: its name, its real place when it is drawn, and otherwise a placeholder drawing where the
 * server puts it (places read in ZenkaiExtra and DragonMineZ).
 */
public final class HudPreview {
    private HudPreview() {}

    /** Shapes of the placeholder drawings. */
    private enum Kind { PANEL, BAR, CHIPS, ICONS, KEYS, LINE, SLOT, CLASH }

    /** Original place {x, y, width, height} depending on the screen size. */
    private interface Place {
        double[] at(int w, int h);
    }

    /** solid: the place is known to the pixel, measuring the drawing would be incomplete. */
    private record Info(String name, String when, Kind kind, boolean solid, Place place) {}

    private static final class Live {
        float left, top, right, bottom;
        long at;
    }

    private static final Map<String, Info> INFOS = new HashMap<>();
    private static final Map<String, Live> LIVE = new HashMap<>();
    private static final Vector3f A = new Vector3f(), B = new Vector3f();
    private static final ResourceLocation CLASH_BAR = new ResourceLocation("dragonminez", "textures/gui/hud/kicharge_hud.png");

    /** True only while the editor is open: nothing is measured in play. */
    private static boolean on;
    private static Live current;
    private static int language = -1;
    private static boolean clashArt;

    // ---- measuring the drawings ----

    static void begin(String id) {
        end();
        if (!on) return;
        current = LIVE.computeIfAbsent(id, key -> new Live());
        current.left = current.top = Float.MAX_VALUE;
        current.right = current.bottom = -Float.MAX_VALUE;
    }

    static void end() {
        if (current != null && current.right > current.left) current.at = System.currentTimeMillis();
        current = null;
    }

    static void forget() {
        on = false;
        current = null;
        LIVE.clear();
    }

    /** Called by HudEraser for each interface draw. */
    static void grow(Matrix4f pose, float x1, float y1, float x2, float y2) {
        if (current == null) return;
        pose.transformPosition(A.set(x1, y1, 0));
        pose.transformPosition(B.set(x2, y2, 0));
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float left = Math.max(0, Math.min(A.x, B.x)), right = Math.min(w, Math.max(A.x, B.x));
        float top = Math.max(0, Math.min(A.y, B.y)), bottom = Math.min(h, Math.max(A.y, B.y));
        // A veil over the whole screen says nothing about the place of the element.
        if (right <= left || bottom <= top || right - left > w * 0.95f && bottom - top > h * 0.95f) return;
        current.left = Math.min(current.left, left);
        current.top = Math.min(current.top, top);
        current.right = Math.max(current.right, right);
        current.bottom = Math.max(current.bottom, bottom);
    }

    /** The element has just been drawn by the game. */
    static boolean live(String id) {
        Live live = LIVE.get(id);
        return live != null && System.currentTimeMillis() - live.at < 400;
    }

    /** Area of the element on screen {x, y, width, height}: the real one, otherwise that of its preview. */
    static double[] rect(String id, int w, int h) {
        Info info = info(id);
        if (!info.solid && live(id)) {
            Live live = LIVE.get(id);
            return new double[]{live.left, live.top, live.right - live.left, live.bottom - live.top};
        }
        return HudLayout.place(id, raw(id, info, w, h), w, h);
    }

    private static double[] raw(String id, Info info, int w, int h) {
        double[] box = HudLayout.box(id, w, h);
        return box != null ? box : info.place.at(w, h);
    }

    // ---- names ----

    static String name(String id) {
        return info(id).name;
    }

    /** Why the element is not visible; empty when unknown. */
    static String when(String id) {
        return info(id).when;
    }

    private static Info info(String id) {
        if (language != L.index()) {
            language = L.index();
            clashArt = Theme.present(CLASH_BAR);
            INFOS.clear();
            fill();
        }
        Info info = INFOS.get(id);
        if (info != null) return info;
        // Element of another mod: its technical name, in the middle of the screen.
        info = new Info(id.substring(id.indexOf(':') + 1).replace('_', ' '), "", Kind.PANEL, false, centered(120, 0.5, -20, 40));
        INFOS.put(id, info);
        GUESSED.add(id);
        return info;
    }

    /** Elements whose original place is not known. */
    private static final Set<String> GUESSED = new HashSet<>();

    /** Original area on a screen of this size, or null when not known. */
    static double[] natural(String id, int w, int h) {
        Info info = info(id);
        return GUESSED.contains(id) ? null : raw(id, info, w, h);
    }

    private static Place centered(int width, double fraction, double dy, int height) {
        return (w, h) -> new double[]{(w - width) / 2.0, h * fraction + dy, width, height};
    }

    private static void put(String id, String name, String when, Kind kind, boolean solid, Place place) {
        INFOS.put(id, new Info(name, when, kind, solid, place));
    }

    private static void fill() {
        String needed = L.t("Only shown when it is needed.");
        minecraft("minecraft:", needed);
        dragonMineZ("dragonminez:", needed);
        server("zenkaiextra:", needed);
        fights("zenkaiextra:");
        activities("zenkaiextra:", needed);
        put(ZenkaiSMPUtilities.ID + ":" + SessionPanel.ELEMENT, L.t("Dashboard panel"), L.t("Turn it on in the dashboard."), Kind.PANEL, false,
                SessionPanel::place);
        for (TimerPanels.Kind timer : TimerPanels.ALL)
            put(ZenkaiSMPUtilities.ID + ":" + timer.id(), L.t("Timer: %s").formatted(timer.name().get()), L.t("Turn it on in the dashboard options."),
                    Kind.PANEL, false, (w, h) -> TimerPanels.place(timer, w, h));
    }

    private static void minecraft(String m, String needed) {
        String none = "";
        put(m + "hotbar", L.t("Hotbar"), none, Kind.SLOT, true, centered(182, 1, -22, 22));
        put(m + "player_health", L.t("Hearts"), needed, Kind.ICONS, true, null);
        put(m + "armor_level", L.t("Armor points"), needed, Kind.ICONS, true, null);
        put(m + "food_level", L.t("Food"), needed, Kind.ICONS, true, null);
        put(m + "air_level", L.t("Air bubbles"), needed, Kind.ICONS, false,
                (w, h) -> new double[]{w / 2.0 + 10, h - 49, 81, 9});
        put(m + "mount_health", L.t("Mount health"), needed, Kind.ICONS, false,
                (w, h) -> new double[]{w / 2.0 + 10, h - 39, 81, 9});
        put(m + "jump_bar", L.t("Mount jump bar"), needed, Kind.BAR, false, centered(182, 1, -29, 5));
        put(m + "experience_bar", L.t("Experience bar"), needed, Kind.BAR, true, null);
        put(m + "item_name", L.t("Held item name"), needed, Kind.LINE, false, centered(90, 1, -59, 10));
        put(m + "boss_event_progress", L.t("Boss bar"), needed, Kind.BAR, false, null);
        put(m + "potion_icons", L.t("Effects"), needed, Kind.SLOT, false, null);
        put(m + "scoreboard", L.t("Scoreboard"), needed, Kind.PANEL, false, null);
        put(m + "player_list", L.t("Player list (Tab)"), needed, Kind.PANEL, false, centered(240, 0, 10, 80));
        put(m + "record_overlay", L.t("Message above the hotbar"), needed, Kind.LINE, false,
                centered(140, 1, -72, 10));
        put(m + "title_text", L.t("Big titles"), needed, Kind.LINE, false, centered(180, 0.5, -40, 36));
        put(m + "subtitles", L.t("Sound subtitles"), needed, Kind.PANEL, false,
                (w, h) -> new double[]{w - 92, h - 65, 90, 30});
        put(m + "chat_panel", L.t("Chat"), none, Kind.PANEL, true, null);
        put(m + "debug_text", L.t("F3 texts"), needed, Kind.PANEL, false, (w, h) -> new double[]{2, 2, 170, 90});
        put(m + "fps_graph", L.t("FPS graph (F3)"), needed, Kind.BAR, false,
                (w, h) -> new double[]{0, h - 60, 160, 60});
        put(m + "network_graph", L.t("Network graph (F3)"), needed, Kind.BAR, false,
                (w, h) -> new double[]{w - 160, h - 60, 160, 60});
    }

    private static void dragonMineZ(String d, String needed) {
        String style = L.t("Only shown with this style of DragonMineZ HUD.");
        put(d + "xenoversehud", L.t("Character: Xenoverse HUD"), style, Kind.PANEL, true, null);
        put(d + "alternativehud", L.t("Character: alternative HUD"), style, Kind.PANEL, true, null);
        put(d + "modernhud", L.t("Character: modern HUD"), style, Kind.PANEL, true, null);
        put(d + "ki_reserve_hud", L.t("Ki reserve"), needed, Kind.BAR, true,
                (w, h) -> new double[]{w / 2.0 - 102, h - 23, 5, 22});
        put(d + "beam_clash_hud", L.t("Beam clash"), L.t("Only shown during a beam clash."), Kind.CLASH, true, centered(252, 1, -128, 94));
        put(d + "techniquehud", L.t("Techniques"), needed, Kind.PANEL, false,
                (w, h) -> new double[]{18, h - 129, 110, 80});
        put(d + "technique_charge_hud", L.t("Technique charge"), L.t("Only shown while charging a technique."), Kind.BAR,
                true, centered(148, 1, -72, 14));
        put(d + "tracked_quest_hud", L.t("Tracked quest"), needed, Kind.PANEL, false,
                (w, h) -> new double[]{w - 190, 10, 180, 60});
        put(d + "scouterhud", L.t("Scouter"), L.t("Only shown with a scouter on."), Kind.PANEL, false,
                (w, h) -> new double[]{0, h / 2.0 - 50, 175, 102});
    }

    private static void server(String z, String needed) {
        String space = L.t("Only shown in space.");
        String training = L.t("Only shown during this training.");
        put(z + "zenkai_hud", L.t("Clock, money and TP"), L.t(
                "ZenkaiSMP hides it in space, on other planets, in dungeons, during invasions and boss fights."),
                Kind.CHIPS, false, centered(220, 0, 3, 14));
        put(z + "zenkai_tracker", L.t("Missions on the right"), needed, Kind.PANEL, false,
                (w, h) -> new double[]{w - 142, Math.max(34, h / 6.0), 138, 90});
        put(z + "zenkai_colony_gps", L.t("Colony compass"), needed, Kind.BAR, false, centered(220, 0, 4, 22));
        put(z + "zenkai_whis_gps", L.t("Whis compass"), training, Kind.BAR, false, centered(220, 0, 4, 22));
        put(z + "galaxy_gps", L.t("Space compass"), space, Kind.BAR, false, centered(220, 0, 4, 22));
        put(z + "dballs_track", L.t("Dragon Ball compass"), needed, Kind.BAR, false, centered(220, 0, 4, 22));
        put(z + "galaxy_oxygen", L.t("Oxygen in space"), space, Kind.BAR, true,
                (w, h) -> new double[]{w / 2.0 - 91, h - 49, 81, 9});
        put(z + "zenkai_spacepod_hint", L.t("Space pod hint"), needed, Kind.LINE, false, centered(150, 1, -84, 14));
    }

    private static void fights(String z) {
        String fight = L.t("Only shown during a fight.");
        put(z + "zenkai_target_hud", L.t("Target"), fight, Kind.PANEL, false, (w, h) -> new double[]{8, 112, 140, 50});
        put(z + "zenkai_scouter_bp", L.t("Scouter power level"), L.t("Only shown with a scouter on."), Kind.LINE, false,
                (w, h) -> new double[]{30, h / 2.0 + 6, 80, 12});
        put(z + "zenkai_mira", L.t("Lock-on mark"), fight, Kind.LINE, false, centered(30, 0.5, -15, 30));
        put(z + "zenkai_combate", L.t("Combat texts"), fight, Kind.LINE, false, centered(120, 0.5, 20, 14));
        put(z + "zenkai_contra", L.t("Counter"), fight, Kind.LINE, false, centered(100, 0.5, 34, 14));
        put(z + "zenkai_agarrao", L.t("Grab"), fight, Kind.KEYS, false, centered(150, 1, -114, 40));
        put(z + "zenkai_finalizador", L.t("Finisher"), fight, Kind.KEYS, false, centered(150, 1, -114, 40));
        put(z + "zenkai_superdash_cd", L.t("Super dash cooldown"), fight, Kind.SLOT, false,
                (w, h) -> new double[]{w / 2.0 + 96, h - 11, 10, 10});
    }

    private static void activities(String z, String needed) {
        String event = L.t("Only shown during its event.");
        String lesson = L.t("Only shown during the tutorial.");
        String training = L.t("Only shown during this training.");
        put(z + "zenkai_treino_combate", L.t("Combat training"), training, Kind.PANEL, false,
                (w, h) -> new double[]{w - 158, 8, 150, 74});
        put(z + "zenkai_treino_whis", L.t("Whis training"), training, Kind.PANEL, false,
                (w, h) -> new double[]{6, Math.max(24, h / 2.0 - 50), 140, 60});
        put(z + "zenkai_time_chamber_arena", L.t("Time Chamber arena"), training, Kind.PANEL, false,
                (w, h) -> new double[]{w - 142, Math.max(34, h / 6.0), 138, 80});
        put(z + "zenkai_sala_do_tempo", L.t("Time Chamber"), training, Kind.BAR, false, centered(280, 1, -77, 30));
        put(z + "zenkai_rift_qte", L.t("Time Rift keys"), event, Kind.KEYS, false, centered(134, 1, -126, 26));
        put(z + "zenkai_dungeon_hud", L.t("Dungeon"), L.t("Only shown in a dungeon."),
                Kind.BAR, false, centered(220, 0, 3, 15));
        put(z + "invasao_hud", L.t("Invasion"), event, Kind.PANEL, false, (w, h) -> new double[]{w - 134, 4, 130, 50});
        put(z + "zenkai_pesca", L.t("Fishing"), L.t("Only shown while fishing."),
                Kind.BAR, false, centered(160, 1, -74, 30));
        put(z + "zenkai_tutorial", L.t("Tutorial"), lesson, Kind.PANEL, false, centered(200, 0, 40, 50));
        put(z + "goku_tutorial", L.t("Goku's tutorial"), lesson, Kind.PANEL, false, centered(240, 1, -140, 78));
        put(z + "zenkai_saga_card", L.t("Saga card"), needed, Kind.PANEL, false, centered(220, 0.25, -25, 50));
        put(z + "zenkai_trophy_toast", L.t("Unlocked trophy"), needed, Kind.PANEL, false,
                (w, h) -> new double[]{w - 204, h * 0.75 - 21, 196, 42});
    }

    // ---- placeholder drawing ----

    /** Draws the element at its chosen place, with its size and opacity. */
    static void draw(GuiGraphics g, String id, int w, int h) {
        Info info = info(id);
        double[] r = raw(id, info, w, h);
        HudSettings.Element e = Settings.get().hud.layout.get(id);
        g.pose().pushPose();
        HudLayout.transform(g, id, w, h);
        HudAlpha.begin(g, Settings.get().hud.hudOpacity * (e == null ? 1 : e.alpha));
        g.pose().translate(r[0], r[1], 0);
        shape(g, info, (int) Math.round(r[2]), (int) Math.round(r[3]));
        HudAlpha.end(g);
        g.pose().popPose();
    }

    private static void shape(GuiGraphics g, Info info, int w, int h) {
        switch (info.kind) {
            case CLASH -> clash(g, info.name, w, h);
            case PANEL -> {
                box(g, 0, 0, w, h);
                Ui.center(g, info.name, w / 2, 5, w - 8, Ui.VALUE);
                for (int y = 18; y + 7 < h; y += 11) {
                    g.fill(6, y, 6 + (w - 12) * (y % 2 == 0 ? 7 : 5) / 9, y + 4, 0x60FFFFFF);
                }
            }
            case BAR -> {
                box(g, 0, 0, w, h);
                if (h > w) g.fill(1, h / 3, w - 1, h - 1, Ui.ORANGE);
                else g.fill(1, 1, 1 + (w - 2) * 2 / 3, h - 1, Ui.ORANGE);
                if (h >= 9) Ui.center(g, info.name, w / 2, h / 2 - 4, w - 6, Ui.TEXT);
            }
            case CHIPS -> {
                for (int i = 0; i < 3; i++) box(g, i * (w / 3) + 1, 0, w / 3 - 2, h);
                Ui.center(g, "12:00", w / 6, h / 2 - 4, w / 3 - 8, Ui.TEXT);
                Ui.center(g, "$ 1,000", w / 2, h / 2 - 4, w / 3 - 8, 0xFF7CFD8A);
                Ui.center(g, "TP 500", w * 5 / 6, h / 2 - 4, w / 3 - 8, Ui.VALUE);
            }
            case ICONS -> {
                for (int i = 0; i < 10; i++) box(g, i * 8, 0, 9, h);
                Ui.center(g, info.name, w / 2, h / 2 - 4, w, Ui.TEXT);
            }
            case KEYS -> {
                String[] keys = {"W", "A", "S", "D"};
                int size = Math.min(26, h), gap = (w - size * 4) / 3;
                for (int i = 0; i < 4; i++) {
                    int x = i * (size + gap);
                    box(g, x, h - size, size, size);
                    Ui.center(g, keys[i], x + size / 2, h - size / 2 - 4, Ui.VALUE);
                }
            }
            case LINE -> Ui.center(g, info.name, w / 2, h / 2 - 4, w, Ui.TEXT);
            case SLOT -> box(g, 0, 0, w, h);
        }
    }

    private static void box(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xC0141210);
        g.renderOutline(x, y, w, h, 0x90FFFFFF);
    }

    /** The beam struggle, like DragonMineZ's: two 212 bars in a 252 x 94 panel. */
    private static void clash(GuiGraphics g, String title, int w, int h) {
        int own = 0xFF3FB6FF, foe = 0xFFE0453B;
        g.fill(0, 0, w, h, 0xC00A0F18);
        g.fill(0, 0, w / 2, 1, own);
        g.fill(w / 2, 0, w, 1, foe);
        g.fill(0, h - 1, w / 2, h, own);
        g.fill(w / 2, h - 1, w, h, foe);
        Ui.center(g, title, w / 2, 7, w - 20, Ui.TEXT);
        clashBar(g, 20, 27, 120, own, foe);
        clashBar(g, 20, 60, 0, own, foe);
        g.fill(110, 61, 160, 73, 0x903FB6FF);
        g.fill(134, 57, 136, 77, 0xFFFFFFFF);
    }

    private static void clashBar(GuiGraphics g, int x, int y, int split, int own, int foe) {
        if (clashArt) g.blit(CLASH_BAR, x, y, 212, 14, 0f, 0f, 148, 14, 256, 256);
        else g.fill(x + 2, y + 3, x + 210, y + 11, 0xFF05080D);
        if (split == 0) return;
        clashFill(g, x, y, 0, split, own);
        clashFill(g, x, y, split, 212 - split, foe);
        g.fill(x + split - 1, y - 2, x + split + 1, y + 16, 0xFFFFFFFF);
    }

    /** Fill of the gauge, tinted: the second row of its image. */
    private static void clashFill(GuiGraphics g, int x, int y, int from, int width, int color) {
        if (!clashArt) {
            g.fill(x + Math.max(2, from), y + 3, x + Math.min(210, from + width), y + 11, color);
            return;
        }
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
        g.blit(CLASH_BAR, x + from, y, width, 14, from * 148f / 212, 14f, width * 148 / 212, 14, 256, 256);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** Ids never offered: full-screen veils and game markers. */
    static final Set<String> IGNORED = Set.of("minecraft:vignette", "minecraft:spyglass",
            "minecraft:helmet", "minecraft:frostbite", "minecraft:portal", "minecraft:sleep_fade",
            "minecraft:debug_screen", "minecraft:crosshair");

    static boolean on() {
        return on;
    }

    static void on(boolean value) {
        on = value;
    }
}
