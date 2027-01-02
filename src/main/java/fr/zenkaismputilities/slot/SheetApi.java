package fr.zenkaismputilities.slot;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Reflect;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;

/** Reads and writes the character sheet of DragonMineZ on this PC. Nothing here is sent to the server. */
final class SheetApi {
    private SheetApi() {}

    private static final String DMZ = "com.dragonminez.";
    /** Everything a drawing may change, put back as it was right after. */
    private static final String[] FIELDS = {"race", "gender", "characterClass", "hairId", "activeHeadBone", "bodyType", "eyesType", "noseType",
            "mouthType", "tattooType", "boobScale", "bodyColor", "bodyColor2", "bodyColor3", "hairColor", "eye1Color", "eye2Color", "auraColor",
            "rgbBodyColor", "rgbBodyColor2", "rgbBodyColor3", "rgbHairColor", "rgbEye1Color", "rgbEye2Color", "rgbAuraColor", "hasSaiyanTail",
            "renderHairBase", "activeFormGroup", "activeForm", "activeStackFormGroup", "activeStackForm", "demonEyeGrowth", "oozaruCached"};
    private static final int COLORS = 11, READ = 18;
    private static boolean broken;

    static void failed(Throwable why) {
        if (!broken) ZenkaiSMPUtilities.LOGGER.warn("Character slots: the sheet of DragonMineZ is unreadable", why);
        broken = true;
    }

    static boolean broken() {
        return broken;
    }

    /** Sheet of the player, null until the server has sent it. */
    static Object mine() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || broken) return null;
        try {
            Object stats = Reflect.stats(me);
            return stats == null ? null : Reflect.call(stats, "getCharacter");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    /** False while the server waits for the player to create the character. */
    static boolean created() {
        try {
            Object stats = Reflect.stats(Minecraft.getInstance().player);
            return stats != null && (boolean) Reflect.call(Reflect.call(stats, "getStatus"), "isHasCreatedCharacter");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    static Sheet read(Object from) {
        if (from == null) return null;
        try {
            Sheet s = new Sheet();
            s.race = (String) Reflect.call(from, "getRaceName");
            s.gender = text(from, "gender");
            s.cls = text(from, "characterClass");
            s.hair = (int) Reflect.get(from, "hairId");
            s.bone = text(from, "activeHeadBone");
            s.body = (int) Reflect.get(from, "bodyType");
            s.eyes = (int) Reflect.get(from, "eyesType");
            s.nose = (int) Reflect.get(from, "noseType");
            s.mouth = (int) Reflect.get(from, "mouthType");
            s.tattoo = (int) Reflect.get(from, "tattooType");
            s.chest = (float) Reflect.get(from, "boobScale");
            s.skin = text(from, "bodyColor");
            s.skin2 = text(from, "bodyColor2");
            s.skin3 = text(from, "bodyColor3");
            s.hairColor = text(from, "hairColor");
            s.eye1 = text(from, "eye1Color");
            s.eye2 = text(from, "eye2Color");
            s.aura = text(from, "auraColor");
            s.hairBase = (boolean) Reflect.get(from, "renderHairBase");
            Object own = hairs(from).get(base());
            if (own != null && !(boolean) Reflect.call(own, "isEmpty")) s.custom = Reflect.call(own, "save").toString();
            SlotLogic.clean(s);
            return s;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    private static String text(Object from, String field) throws ReflectiveOperationException {
        Object value = Reflect.get(from, field);
        return value == null ? "" : value.toString();
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> hairs(Object sheet) throws ReflectiveOperationException {
        return (Map<Object, Object>) Reflect.get(sheet, "hairStyles");
    }

    private static Object base() throws ReflectiveOperationException {
        return Class.forName(DMZ + "common.hair.HairStyleSlot").getField("BASE").get(null);
    }

    private static final Map<String, Object> HAIRS = new HashMap<>();

    /** Hair of the editor: read once, then the same object each time, since its drawing is kept by DragonMineZ. */
    private static Object hair(String text) throws ReflectiveOperationException {
        Object known = HAIRS.get(text);
        if (known != null) return known;
        Class<?> type = Class.forName(DMZ + "common.hair.CustomHair");
        Object made = null;
        if (!text.isEmpty()) try {
            made = Reflect.method(type, "fromTag", CompoundTag.class).invoke(null, TagParser.parseTag(text));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Hair of a character slot unreadable");
        }
        if (made == null) made = type.getConstructor().newInstance();
        if (HAIRS.size() > 64) HAIRS.clear();
        HAIRS.put(text, made);
        return made;
    }

    /** What was there before a change. */
    private static final class Before {
        private final Object[] values = new Object[FIELDS.length];
        private Object hair;
    }

    private static Before before(Object sheet) throws ReflectiveOperationException {
        Before kept = new Before();
        for (int i = 0; i < FIELDS.length; i++) kept.values[i] = Reflect.get(sheet, FIELDS[i]);
        kept.hair = hairs(sheet).get(base());
        return kept;
    }

    private static Object worn;
    private static Before kept;

    /** Until undress, the sheet of the player is this one. form: "group:form", or empty. Only around a drawing. */
    static boolean dress(Sheet s, String form) {
        undress();
        Object sheet = mine();
        if (sheet == null || s == null || config(s.race) == null) return false;
        try {
            kept = before(sheet);
            worn = sheet;
            write(sheet, s, false);
            int cut = form.indexOf(':');
            boolean known = cut > 0 && Reflect.method(manager(), "getForm", String.class, String.class, String.class)
                    .invoke(null, s.race, form.substring(0, cut), form.substring(cut + 1)) != null;
            Reflect.set(sheet, "activeFormGroup", known ? form.substring(0, cut) : "");
            Reflect.set(sheet, "activeForm", known ? form.substring(cut + 1) : "");
            Reflect.set(sheet, "activeStackFormGroup", "");
            Reflect.set(sheet, "activeStackForm", "");
            Reflect.set(sheet, "demonEyeGrowth", 1f);
            Reflect.call(sheet, "updateOozaruCache");
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            undress();
            failed(e);
            return false;
        }
    }

    static void undress() {
        if (worn == null) return;
        Object sheet = worn;
        worn = null;
        try {
            for (int i = 0; i < FIELDS.length; i++) Reflect.set(sheet, FIELDS[i], kept.values[i]);
            // A hair that was not there does not become an empty entry.
            if (kept.hair == null) hairs(sheet).remove(base());
            else hairs(sheet).put(base(), kept.hair);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
        kept = null;
    }

    /** The sheet takes these values, as the creation screen does. owned: the hair is a copy the game may change. */
    static void write(Object sheet, Sheet s, boolean owned) throws ReflectiveOperationException {
        Object[] values = {s.race, s.gender, s.cls, s.hair, s.bone, s.body, s.eyes, s.nose, s.mouth, s.tattoo, s.chest, s.skin, s.skin2, s.skin3,
                s.hairColor, s.eye1, s.eye2, s.aura};
        for (int i = 0; i < READ; i++) Reflect.set(sheet, FIELDS[i], values[i]);
        // Read again from the text of the color by DragonMineZ.
        for (int i = READ; i < READ + READ - COLORS; i++) Reflect.set(sheet, FIELDS[i], null);
        Object config = config(s.race);
        if (config != null) Reflect.set(sheet, "hasSaiyanTail", Boolean.TRUE.equals(Reflect.call(config, "getHasSaiyanTail")));
        Reflect.set(sheet, "renderHairBase", s.hairBase);
        Object hair = hair(s.custom);
        hairs(sheet).put(base(), owned ? Reflect.call(hair, "copy") : hair);
    }

    // ------------------------------------------------------------------ choices of DragonMineZ

    private static Class<?> manager() throws ClassNotFoundException {
        return Class.forName(DMZ + "common.config.ConfigManager");
    }

    private static Object config(String race) {
        try {
            return Reflect.method(manager(), "getRaceCharacter", String.class).invoke(null, race);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static List<String> list(Object from) {
        List<String> all = new ArrayList<>();
        if (from instanceof Collection<?> some) for (Object one : some) all.add(String.valueOf(one));
        return all;
    }

    static List<String> races() {
        try {
            return list(Reflect.method(manager(), "getLoadedRaces").invoke(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return List.of();
        }
    }

    static List<String> classes(String race) {
        try {
            return list(Reflect.call(Reflect.method(manager(), "getRaceStats", String.class).invoke(null, race), "getAllClasses"));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return List.of();
        }
    }

    private static final Map<String, String> NAMES = new HashMap<>();

    static String race(String id) {
        return name("race.dragonminez." + id, id);
    }

    static String cls(String id) {
        return name("class.dragonminez." + id, id);
    }

    private static String name(String key, String id) {
        String known = NAMES.get(key);
        if (known != null) return known;
        String read = ChatLogic.plain(Component.translatable(key).getString());
        if (read.equals(key)) read = id.isEmpty() ? "?" : Character.toUpperCase(id.charAt(0)) + id.substring(1);
        NAMES.put(key, read);
        return read;
    }

    private static String model(String race) {
        Object config = config(race);
        try {
            String custom = config == null ? null : (String) Reflect.call(config, "getCustomModel");
            return custom == null || custom.isEmpty() ? race : custom.toLowerCase(java.util.Locale.ROOT);
        } catch (ReflectiveOperationException e) {
            return race;
        }
    }

    enum Pick { BODY, EYES, NOSE, MOUTH, TATTOO, HAIR }

    private static int counted(String method, String race) {
        try {
            return Math.max(0, (int) Reflect.method(Class.forName(DMZ + "client.util.TextureCounter"), method, String.class).invoke(null, model(race)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 0;
        }
    }

    private static int bodies(Sheet s, String gender) {
        try {
            return 1 + Math.max(0, (int) Reflect.method(Class.forName(DMZ + "client.util.TextureCounter"), "getMaxBodyTypes", String.class, String.class)
                    .invoke(null, model(s.race), gender));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 1;
        }
    }

    /** Both genders follow one another, as in the creation screen. */
    static int count(Sheet s, Pick pick) {
        return switch (pick) {
            case BODY -> bodies(s, "male") + (gendered(s.race) ? bodies(s, "female") : 0);
            // Same numbers as the creation screen: the last one is included.
            case EYES -> Math.max(1, counted("getMaxEyesTypes", s.race)) + 1;
            case NOSE -> Math.max(1, counted("getMaxNoseTypes", s.race)) + 1;
            case MOUTH -> Math.max(1, counted("getMaxMouthTypes", s.race)) + 1;
            case TATTOO -> Math.max(1, counted("getMaxTattooTypes", s.race)) + 1;
            case HAIR -> 1 + bones(s.race).size() + (hairy(s) ? presets() : 0);
        };
    }

    static int value(Sheet s, Pick pick) {
        return switch (pick) {
            case BODY -> s.gender.equals("female") ? s.body + bodies(s, "male") : s.body;
            case EYES -> s.eyes;
            case NOSE -> s.nose;
            case MOUTH -> s.mouth;
            case TATTOO -> s.tattoo;
            case HAIR -> s.hair > 0 && s.bone.contains("hair") ? s.hair + bones(s.race).size() : s.bone.isEmpty() ? 0 : -1;
        };
    }

    /** True when this choice is the one worn. Several parts of the head can be worn together. */
    static boolean on(Sheet s, Pick pick, int value) {
        List<String> bones = pick == Pick.HAIR ? bones(s.race) : List.of();
        if (value >= 1 && value <= bones.size()) return List.of(s.bone.split("\\+")).contains(bones.get(value - 1));
        return value(s, pick) == value;
    }

    static void choose(Sheet s, Pick pick, int value) {
        switch (pick) {
            case BODY -> {
                int men = bodies(s, "male");
                s.gender = value >= men ? "female" : "male";
                s.body = value >= men ? value - men : value;
            }
            case EYES -> s.eyes = value;
            case NOSE -> s.nose = value;
            case MOUTH -> s.mouth = value;
            case TATTOO -> s.tattoo = value;
            case HAIR -> {
                List<String> bones = bones(s.race);
                if (value == 0) {
                    s.hair = 0;
                    s.bone = s.custom = "";
                } else if (value <= bones.size()) s.bone = SlotLogic.toggle(s.bone, bones.get(value - 1));
                else {
                    s.hair = value - bones.size();
                    s.custom = "";
                    if (!List.of(s.bone.split("\\+")).contains("hair")) s.bone = SlotLogic.toggle(s.bone, "hair");
                }
            }
        }
    }

    /** The first body of some races is the Minecraft skin of the player, with its own face. */
    static boolean skin(Sheet s) {
        Object config = config(s.race);
        try {
            return s.body == 0 && config != null && Boolean.TRUE.equals(Reflect.call(config, "getUseVanillaSkin"));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    static boolean gendered(String race) {
        Object config = config(race);
        try {
            return config != null && Boolean.TRUE.equals(Reflect.call(config, "getHasGender"));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static List<String> bones(String race) {
        List<String> all = new ArrayList<>();
        Object config = config(race);
        try {
            String[] bones = config == null ? null : (String[]) Reflect.call(config, "getHeadBones");
            if (bones != null) for (String bone : bones) if (bone != null && !bone.isEmpty() && !bone.equals("hair")) all.add(bone);
        } catch (ReflectiveOperationException e) {
            return all;
        }
        return all;
    }

    private static int presets() {
        try {
            return (int) Reflect.method(Class.forName(DMZ + "common.hair.HairManager"), "getPresetCount").invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 0;
        }
    }

    private static boolean hairy(Sheet s) {
        if (!dress(s, "")) return false;
        try {
            return (boolean) Reflect.method(Class.forName(DMZ + "common.hair.HairManager"), "canUseHair", worn.getClass()).invoke(null, worn);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        } finally {
            undress();
        }
    }

    /** Another race starts from its usual look, like in the creation screen. */
    static void race(Sheet s, String race) {
        Object config = config(race);
        if (config == null) return;
        try {
            s.race = race;
            s.gender = "male";
            s.body = number(config, "getDefaultBodyType");
            s.hair = number(config, "getDefaultHairType");
            s.eyes = number(config, "getDefaultEyesType");
            s.nose = number(config, "getDefaultNoseType");
            s.mouth = number(config, "getDefaultMouthType");
            s.tattoo = number(config, "getDefaultTattooType");
            s.skin = (String) Reflect.call(config, "getDefaultBodyColor");
            s.skin2 = (String) Reflect.call(config, "getDefaultBodyColor2");
            s.skin3 = (String) Reflect.call(config, "getDefaultBodyColor3");
            s.hairColor = (String) Reflect.call(config, "getDefaultHairColor");
            s.eye1 = (String) Reflect.call(config, "getDefaultEye1Color");
            s.eye2 = (String) Reflect.call(config, "getDefaultEye2Color");
            s.aura = (String) Reflect.call(config, "getDefaultAuraColor");
            s.chest = 1;
            s.custom = "";
            s.hairBase = true;
            List<String> bones = bones(race), classes = classes(race);
            s.bone = "hair";
            if (!hairy(s)) s.bone = bones.isEmpty() ? "" : bones.get(0);
            if (!classes.contains(s.cls) && !classes.isEmpty()) s.cls = classes.get(0);
            SlotLogic.clean(s);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
    }

    private static int number(Object config, String getter) throws ReflectiveOperationException {
        Object value = Reflect.call(config, getter);
        return value == null ? 0 : ((Number) value).intValue();
    }
}
