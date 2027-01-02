package fr.zenkaismputilities.slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** What separates two characters, and what the server asks to go from one to the other. Without Minecraft. */
public final class SlotLogic {
    private SlotLogic() {}

    public static final int MAX = 12, MAX_HAIR = 60000;
    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{6}"), ID = Pattern.compile("[a-z0-9_+]{0,64}");

    /** NOTHING: everything can be put on right away. CLASS: a class change is enough. RACE: only a race reset opens the creation again. */
    public enum Need { NOTHING, CLASS, RACE }

    /** Parts of the creation that differ. */
    public enum Part { RACE, CLASS, BODY, FACE, HAIR, COLORS, AURA }

    public static List<Part> differences(Sheet now, Sheet to) {
        List<Part> parts = new ArrayList<>();
        if (!now.race.equals(to.race)) parts.add(Part.RACE);
        if (!now.cls.equals(to.cls)) parts.add(Part.CLASS);
        if (now.body != to.body || !now.gender.equals(to.gender) || Math.abs(now.chest - to.chest) > 0.01f && to.gender.equals("female"))
            parts.add(Part.BODY);
        if (now.eyes != to.eyes || now.nose != to.nose || now.mouth != to.mouth || now.tattoo != to.tattoo) parts.add(Part.FACE);
        // The server cleans the hair it receives: compared as text, one's own hair would differ from itself.
        if (now.hair != to.hair || !now.bone.equals(to.bone)) parts.add(Part.HAIR);
        if (!same(now.skin, to.skin) || !same(now.skin2, to.skin2) || !same(now.skin3, to.skin3) || !same(now.hairColor, to.hairColor)
                || !same(now.eye1, to.eye1) || !same(now.eye2, to.eye2)) parts.add(Part.COLORS);
        if (!same(now.aura, to.aura)) parts.add(Part.AURA);
        return parts;
    }

    private static boolean same(String a, String b) {
        return a.equalsIgnoreCase(b);
    }

    public static Need need(List<Part> parts) {
        return parts.isEmpty() ? Need.NOTHING : parts.size() == 1 && parts.get(0) == Part.CLASS ? Need.CLASS : Need.RACE;
    }

    /** "#rrggbb", or the other value when it is not a color. */
    static String color(String text, String otherwise) {
        if (text == null) return otherwise;
        String read = text.startsWith("#") ? text : "#" + text;
        return COLOR.matcher(read).matches() ? read.toUpperCase(Locale.ROOT) : otherwise;
    }

    static String id(String text, String otherwise) {
        return text != null && ID.matcher(text).matches() ? text : otherwise;
    }

    /** A file written by hand or by another version never gives DragonMineZ a value it cannot draw. */
    static void clean(Sheet s) {
        s.race = id(s.race, "human");
        if (s.race.isEmpty()) s.race = "human";
        s.cls = id(s.cls, "warrior");
        s.gender = "female".equals(s.gender) ? "female" : "male";
        if (s.bone == null || s.bone.length() > 64) s.bone = "";
        s.hair = bound(s.hair);
        s.body = bound(s.body);
        s.eyes = bound(s.eyes);
        s.nose = bound(s.nose);
        s.mouth = bound(s.mouth);
        s.tattoo = bound(s.tattoo);
        s.chest = Float.isNaN(s.chest) ? 1 : Math.max(0.75f, Math.min(1.25f, s.chest));
        s.skin = color(s.skin, "#F5D5A6");
        s.skin2 = color(s.skin2, s.skin);
        s.skin3 = color(s.skin3, s.skin);
        s.hairColor = color(s.hairColor, "#000000");
        s.eye1 = color(s.eye1, "#000000");
        s.eye2 = color(s.eye2, s.eye1);
        s.aura = color(s.aura, "#FFFFFF");
        if (s.custom == null || s.custom.length() > MAX_HAIR) s.custom = "";
    }

    private static int bound(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /** "horns2" and "horns1" are two choices of the same thing: one replaces the other. */
    private static String kind(String bone) {
        return bone.replaceFirst("[0-9]+$", "");
    }

    /** One of the extra bones of the head (horns, ears) is added or removed; the hair counts as one of them. */
    static String toggle(String bones, String bone) {
        List<String> all = new ArrayList<>();
        for (String one : bones.split("\\+")) if (!one.isEmpty()) all.add(one);
        boolean worn = all.contains(bone);
        all.removeIf(one -> kind(one).equals(kind(bone)));
        if (!worn) all.add(bone);
        return String.join("+", all);
    }
}
