package fr.zenkaismputilities.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.body.BodySettings;
import fr.zenkaismputilities.camera.CameraSettings;
import fr.zenkaismputilities.chat.ChatSettings;
import fr.zenkaismputilities.combat.CombatSettings;
import fr.zenkaismputilities.craft.CraftSettings;
import fr.zenkaismputilities.emote.EmoteSettings;
import fr.zenkaismputilities.hud.HudSettings;
import fr.zenkaismputilities.item.ItemSettings;
import fr.zenkaismputilities.market.MarketSettings;
import fr.zenkaismputilities.menu.MenuSettings;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.quality.QualitySettings;
import fr.zenkaismputilities.render.EffectSettings;
import fr.zenkaismputilities.session.SessionSettings;
import fr.zenkaismputilities.spell.SpellSettings;
import fr.zenkaismputilities.travel.TravelSettings;
import fr.zenkaismputilities.ui.LookSettings;
import fr.zenkaismputilities.wardrobe.WardrobeSettings;
import fr.zenkaismputilities.wheel.WheelSettings;
import fr.zenkaismputilities.world.WorldSettings;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * All the settings, one section per domain. The file stays a flat list of names, whatever the section: it is the one of every version of
 * the mod, in both directions.
 */
public final class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings instance;
    /** Last text handed to the disk. Empty: to be written again. */
    private static volatile String written = "";

    public final GeneralSettings general;
    public final CameraSettings camera;
    public final HudSettings hud;
    public final ChatSettings chat;
    public final CombatSettings combat;
    public final SpellSettings spell;
    public final TravelSettings travel;
    public final CraftSettings craft;
    public final ItemSettings item;
    public final MarketSettings market;
    public final WardrobeSettings wardrobe;
    public final EffectSettings effects;
    public final LookSettings look;
    public final MenuSettings menu;
    public final WheelSettings wheel;
    public final WorldSettings world;
    public final SessionSettings session;
    public final QualitySettings quality;
    public final EmoteSettings emote;
    public final BodySettings body;
    private final List<Section> sections;
    /** Section of each line of the file. */
    private final Map<String, Section> owners = new HashMap<>();

    public Settings() {
        this(new JsonObject());
    }

    private Settings(JsonObject file) {
        general = part(GeneralSettings.class, file);
        camera = part(CameraSettings.class, file);
        hud = part(HudSettings.class, file);
        chat = part(ChatSettings.class, file);
        combat = part(CombatSettings.class, file);
        spell = part(SpellSettings.class, file);
        travel = part(TravelSettings.class, file);
        craft = part(CraftSettings.class, file);
        item = part(ItemSettings.class, file);
        market = part(MarketSettings.class, file);
        wardrobe = part(WardrobeSettings.class, file);
        effects = part(EffectSettings.class, file);
        look = part(LookSettings.class, file);
        menu = part(MenuSettings.class, file);
        wheel = part(WheelSettings.class, file);
        world = part(WorldSettings.class, file);
        session = part(SessionSettings.class, file);
        quality = part(QualitySettings.class, file);
        emote = part(EmoteSettings.class, file);
        body = part(BodySettings.class, file);
        sections = List.of(general, camera, hud, chat, combat, spell, travel, craft, item,
                market, wardrobe, effects, look, menu, wheel, world, session, quality, emote, body);
        for (Section section : sections) for (Field field : Section.fields(section.getClass())) {
            if (owners.put(field.getName(), section) != null)
                throw new IllegalStateException("Setting in two sections: " + field.getName());
        }
    }

    private static <T extends Section> T part(Class<T> type, JsonObject file) {
        return GSON.fromJson(file, type);
    }

    /** Null for an empty file. An unreadable one throws. */
    static Settings parse(String text) {
        JsonElement file = JsonParser.parseString(text);
        return file.isJsonNull() ? null : new Settings(file.getAsJsonObject());
    }

    String json() {
        JsonObject file = new JsonObject();
        for (Section section : sections) GSON.toJsonTree(section).getAsJsonObject().entrySet().forEach(line -> file.add(line.getKey(),
                line.getValue()));
        file.addProperty("origin", Origin.MARK);
        return GSON.toJson(file);
    }

    public List<Section> sections() {
        return sections;
    }

    public void sanitize() {
        sections.forEach(Section::sanitize);
    }

    /** What the player made (presets, recipes) and what the mod remembers is kept, like the language. */
    public void reset() {
        sections.forEach(Section::reset);
    }

    /** One setting takes the value it has in the other settings. */
    public void copy(String name, Settings from) {
        Section section = owners.get(name);
        if (section == null) throw new IllegalArgumentException("No setting " + name);
        try {
            Field field = section.getClass().getField(name);
            field.set(section, from.value(field));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    Object value(Field field) {
        try {
            return field.get(owners.get(field.getName()));
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(field.getName(), e);
        }
    }

    /** Settings of a new install, to compare. */
    public static Settings fresh() {
        Settings fresh = new Settings();
        fresh.sanitize();
        return fresh;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + ".json");
    }

    /** Copy outside the instance: survives a reinstallation of the modpack. */
    private static Path backup() {
        return Disk.home("settings.json");
    }

    private static Settings read(Path path) {
        return Disk.read(path, Settings::parse);
    }

    public static Settings get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Settings load() {
        Settings s = read(file());
        if (s == null) s = read(backup());
        if (s == null) s = new Settings();
        s.sanitize();
        if (s.menu.setupDone && s.menu.seenVersion != null) return s;
        // A modpack update may replace the config: the copy is the reference.
        Settings copy = read(backup());
        if (copy == null) return s;
        if (copy.menu.setupDone) s.menu.setupDone = true;
        if (s.menu.seenVersion == null && NewsLogic.valid(copy.menu.seenVersion)) {
            s.menu.seenVersion = copy.menu.seenVersion;
            s.menu.seenNews = copy.menu.seenNews;
        }
        return s;
    }

    /** Only writes when something has changed. */
    public void save() {
        String json = json();
        if (json.equals(written)) return;
        written = json;
        Disk.later("settings", () -> {
            boolean main = Disk.write(file(), json);
            boolean copy = Disk.write(backup(), json);
            if (!main && !copy) written = "";
        });
    }
}
