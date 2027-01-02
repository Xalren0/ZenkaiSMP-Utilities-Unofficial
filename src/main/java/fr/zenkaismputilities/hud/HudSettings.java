package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Interface of the game: place, size and visibility of its elements, names above the players. */
public final class HudSettings extends Section {
    /** Interface element: offset (fraction of the screen), size, anchor. */
    public static final class Element {
        public double dx, dy, scale = 1.0, alpha = 1.0;
        public boolean hidden;
        public int anchor = -1;
    }

    /** Saved interface: code is the text to share (HudProfiles). */
    public static final class HudProfile {
        public String name, code;

        public HudProfile() {}

        public HudProfile(String name, String code) {
            this.name = name;
            this.code = code;
        }
    }

    /** Erased area, in interface pixels relative to an anchor point. */
    public static final class Zone {
        public double ax, ay, x, y, w, h;

        public Zone() {}

        public Zone(double ax, double ay, double x, double y, double w, double h) {
            this.ax = ax;
            this.ay = ay;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    /** On-screen banners: size, opacity, and only in combat or all the time. */
    public double announceScale = 1.0, announceAlpha = 1.0;
    public boolean announceCombat = true;
    /** Current form and its mastery in place of the experience bar (MasteryBar). */
    public boolean masteryBar;
    /** The player's own name, rank and title hidden in F5; those of others stay. */
    public boolean hideOwnName;
    /** Above all players: name, tag (rank and clan), title (NameTags). */
    public boolean hideNames, hideTags, hideTitles;
    public double hudOpacity = 1.0;
    public boolean hotbarVertical;
    public double hudScale = 1.0;
    public boolean hideFlightIcon = true;
    /** Missions shown on the right by ZenkaiExtra, and its "Press O" message. */
    public boolean hideStoryQuest, hideSideQuest, hideMissionsHint;
    /** Mission book and its key, bottom right. */
    public boolean hideMissionsBook;
    public Map<String, Element> layout = new HashMap<>();
    public List<Zone> zones = new ArrayList<>();
    @Kept
    public List<HudProfile> hudProfiles = new ArrayList<>();
    /** The interface from before the last profile used. */
    @Kept
    public String hudUndo = "";
    /** Editor panel: place on the screen (0 to 1) and size. */
    public double editorX = 0.5, editorY = 0.02, editorScale = 1;
    /** Preview of the elements missing from the screen in the editor. */
    public boolean editorPreview = true;

    @Override
    public void sanitize() {
        announceScale = clamp(announceScale, 0.3, 1.0);
        announceAlpha = clamp(announceAlpha, 0, 1.0);
        hudOpacity = clamp(hudOpacity, 0.1, 1.0);
        hudScale = clamp(hudScale, 0.5, 2.0);
        if (layout == null) layout = new HashMap<>();
        layout.values().removeIf(Objects::isNull);
        // Element from an old version.
        layout.remove("zenkaiutils:minimap");
        for (Element e : layout.values()) {
            e.scale = clamp(e.scale, 0.4, 2.5);
            e.alpha = clamp(e.alpha, 0.1, 1.0);
            e.anchor = clamp(e.anchor, -1, 8);
        }
        if (zones == null) zones = new ArrayList<>();
        zones.removeIf(Objects::isNull);
        if (hudUndo == null) hudUndo = "";
        if (hudProfiles == null) hudProfiles = new ArrayList<>();
        hudProfiles.removeIf(p -> p == null || p.name == null || p.code == null);
        cut(hudProfiles, HudProfiles.MAX);
        editorX = clamp(editorX, 0, 1);
        editorY = clamp(editorY, 0, 1);
        editorScale = clamp(editorScale, 0.5, 1.5);
    }

    public Element element(String id) {
        return layout.computeIfAbsent(id, k -> new Element());
    }

    public void setHidden(String id, boolean hidden) {
        element(id).hidden = hidden;
    }

    public boolean isHidden(String id) {
        Element e = layout.get(id);
        return e != null && e.hidden;
    }
}
