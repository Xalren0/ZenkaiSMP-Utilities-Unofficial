package fr.zenkaismputilities.hud;

import com.google.gson.Gson;
import fr.zenkaismputilities.core.Settings;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;

/**
 * Interface profiles: a text to copy and send. It remembers the size of the original screen, and HudFit puts everything back at the right
 * size for whoever receives it. A damaged text changes nothing.
 */
public final class HudProfiles {
    private HudProfiles() {}

    public static final int MAX = 20, MAX_NAME = 24;
    /** The final dot shows that the text was copied entirely. */
    private static final Pattern CODE = Pattern.compile("ZHUD1-([A-Za-z0-9_-]+)\\.");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+"), SPACES = Pattern.compile("[\\s\\u200B]+");
    private static final int MAX_BYTES = 64 * 1024, MAX_PARTS = 200;
    private static final Gson GSON = new Gson();
    /** Elements nobody needs to move for them to be in the way. */
    private static final List<String> BASE = List.of(HudLayout.HOTBAR, "minecraft:player_health", "minecraft:food_level", "minecraft:experience_bar");

    /** What the text holds. e: dx, dy, size, opacity, anchor, hidden. z: the erased areas. */
    static final class Data {
        String name = "";
        int w, h;
        boolean bar, flight, story, side, hint, book, fight;
        double scale = 1, alpha = 1, fightScale = 1, fightAlpha = 1;
        Map<String, double[]> e = new HashMap<>();
        List<double[]> z = new ArrayList<>();
    }

    // ---- text ----

    static String encode(Data data) {
        Deflater zip = new Deflater(9);
        zip.setInput(GSON.toJson(data).getBytes(StandardCharsets.UTF_8));
        zip.finish();
        byte[] out = new byte[MAX_BYTES];
        int size = zip.deflate(out);
        zip.end();
        return "ZHUD1-" + Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(out, size)) + ".";
    }

    /** Null when this text is not a whole and healthy profile. It comes from another player: everything in it is checked. */
    static Data decode(String text) {
        if (text == null || text.length() > MAX_BYTES) return null;
        // Discord may split the text into several lines.
        Matcher m = CODE.matcher(SPACES.matcher(text).replaceAll(""));
        if (!m.find()) return null;
        Inflater zip = new Inflater();
        try {
            zip.setInput(Base64.getUrlDecoder().decode(m.group(1)));
            byte[] out = new byte[MAX_BYTES];
            int size = zip.inflate(out);
            if (!zip.finished()) return null;
            Data data = GSON.fromJson(new String(out, 0, size, StandardCharsets.UTF_8), Data.class);
            return valid(data) ? data : null;
        } catch (Exception e) {
            return null;
        } finally {
            zip.end();
        }
    }

    private static boolean valid(Data d) {
        if (d == null || d.e == null || d.z == null || d.w < 100 || d.h < 100 || d.w > 20_000 || d.h > 20_000) return false;
        if (d.e.size() > MAX_PARTS || d.z.size() > MAX_PARTS || !finite(d.scale, d.alpha, d.fightScale, d.fightAlpha)) return false;
        for (Map.Entry<String, double[]> e : d.e.entrySet()) {
            double[] v = e.getValue();
            if (e.getKey().length() > 100 || !ID.matcher(e.getKey()).matches() || v == null || v.length != 6 || !finite(v)
                    || Math.abs(v[0]) > 4
                    || Math.abs(v[1]) > 4) return false;
        }
        for (double[] v : d.z) if (v == null || v.length != 6 || !finite(v)) return false;
        d.name = name(d.name);
        return true;
    }

    private static boolean finite(double... values) {
        for (double v : values) if (!Double.isFinite(v) || Math.abs(v) > 100_000) return false;
        return true;
    }

    static String name(String typed) {
        if (typed == null) return "";
        String clean = typed.replaceAll("[\\p{Cntrl}\u00A7]", "").trim();
        return clean.length() > MAX_NAME ? clean.substring(0, MAX_NAME).trim() : clean;
    }

    // ---- player's interface ----

    private static double round(double v) {
        return Math.round(v * 1e5) / 1e5;
    }

    static Data current(String name) {
        Settings s = Settings.get();
        Data d = new Data();
        var window = Minecraft.getInstance().getWindow();
        d.name = name(name);
        d.w = window.getGuiScaledWidth();
        d.h = window.getGuiScaledHeight();
        d.bar = s.hud.hotbarVertical;
        d.scale = round(s.hud.hudScale);
        d.alpha = round(s.hud.hudOpacity);
        d.flight = s.hud.hideFlightIcon;
        d.story = s.hud.hideStoryQuest;
        d.side = s.hud.hideSideQuest;
        d.hint = s.hud.hideMissionsHint;
        d.book = s.hud.hideMissionsBook;
        d.fight = s.hud.announceCombat;
        d.fightScale = round(s.hud.announceScale);
        d.fightAlpha = round(s.hud.announceAlpha);
        s.hud.layout.forEach((id, e) -> {
            if (moved(e) || e.hidden || e.alpha != 1 || e.anchor >= 0) {
                d.e.put(id, new double[]{round(e.dx), round(e.dy), round(e.scale), round(e.alpha), e.anchor, e.hidden ? 1 : 0});
            }
        });
        for (HudSettings.Zone z : s.hud.zones) d.z.add(new double[]{z.ax, z.ay, round(z.x), round(z.y), round(z.w), round(z.h)});
        return d;
    }

    private static boolean moved(HudSettings.Element e) {
        return e.dx != 0 || e.dy != 0 || e.scale != 1;
    }

    /** Replaces the player's interface; the former one stays in hudUndo. */
    static void apply(Data d) {
        Settings s = Settings.get();
        String before = encode(current(""));
        s.hud.hotbarVertical = d.bar;
        s.hud.hudScale = d.scale;
        s.hud.hudOpacity = d.alpha;
        s.hud.hideFlightIcon = d.flight;
        s.hud.hideStoryQuest = d.story;
        s.hud.hideSideQuest = d.side;
        s.hud.hideMissionsHint = d.hint;
        s.hud.hideMissionsBook = d.book;
        s.hud.announceCombat = d.fight;
        s.hud.announceScale = d.fightScale;
        s.hud.announceAlpha = d.fightAlpha;
        s.hud.layout.clear();
        d.e.forEach((id, v) -> {
            HudSettings.Element e = s.hud.element(id);
            e.dx = v[0];
            e.dy = v[1];
            e.scale = v[2];
            e.alpha = v[3];
            e.anchor = (int) v[4];
            e.hidden = v[5] != 0;
        });
        s.hud.zones.clear();
        for (double[] v : d.z) s.hud.zones.add(new HudSettings.Zone(v[0], v[1], v[2], v[3], v[4], v[5]));
        s.sanitize();
        var window = Minecraft.getInstance().getWindow();
        adapt(s, d.w, d.h, window.getGuiScaledWidth(), window.getGuiScaledHeight());
        s.hud.hudUndo = before;
        s.save();
    }

    private static void adapt(Settings s, int w1, int h1, int w2, int h2) {
        if (w1 == w2 && h1 == h2) return;
        List<HudFit.Box> shown = new ArrayList<>();
        Set<String> all = new HashSet<>(s.hud.layout.keySet());
        all.addAll(BASE);
        Map<String, HudFit.Spot> spots = new HashMap<>();
        for (String id : all) {
            HudSettings.Element e = s.hud.layout.get(id);
            boolean moved = e != null && moved(e);
            // Unknown original place: the offset stays proportional to the screen.
            double[] from = HudPreview.natural(id, w1, h1), to = HudPreview.natural(id, w2, h2);
            if (from == null || to == null) continue;
            double[] r = HudLayout.place(id, from, w1, h1);
            HudFit.Box box = new HudFit.Box(id, r[0], r[1], r[2], r[3], !id.equals(HudLayout.CHAT),
                    moved ? null : HudLayout.place(id, to, w2, h2));
            if (e == null || !e.hidden) shown.add(box);
            else if (moved) spots.putAll(HudFit.fit(List.of(box), w1, h1, w2, h2));
        }
        spots.putAll(HudFit.fit(shown, w1, h1, w2, h2));
        spots.forEach((id, spot) -> {
            HudSettings.Element e = s.hud.layout.get(id);
            double[] old = HudLayout.place(id, HudPreview.natural(id, w1, h1), w1, h1);
            e.scale = Math.max(0.4, e.scale * spot.scale());
            e.dx = e.dy = 0;
            double[] r = HudLayout.place(id, HudPreview.natural(id, w2, h2), w2, h2);
            double x = HudFit.inside(spot.x() + (spot.w() - r[2]) * spot.sideX(), r[2], old[0], old[0] + old[2], w1, w2);
            double y = HudFit.inside(spot.y() + (spot.h() - r[3]) * spot.sideY(), r[3], old[1], old[1] + old[3], h1, h2);
            e.dx = (x - r[0]) / w2;
            e.dy = (y - r[1]) / h2;
        });
    }
}
