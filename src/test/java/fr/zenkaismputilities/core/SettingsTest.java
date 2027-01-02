package fr.zenkaismputilities.core;

import fr.zenkaismputilities.combat.CombatSettings;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** A settings file that is damaged or from another version must never prevent the game from starting. */
public class SettingsTest {
    private static Settings fresh() {
        Settings s = new Settings();
        s.sanitize();
        return s;
    }

    /** Each field in turn, emptied or pushed out of bounds: repaired, and the repair no longer moves afterwards. */
    @Test
    public void repairsEveryField() throws IllegalAccessException {
        int tried = 0;
        for (Section section : new Settings().sections()) for (Field field : Section.fields(section.getClass())) {
            Class<?> type = field.getType();
            Object[] values = type == boolean.class ? new Object[0]
                    : type == int.class ? new Object[]{Integer.MIN_VALUE, -1, Integer.MAX_VALUE}
                    : type == long.class ? new Object[]{Long.MIN_VALUE, Long.MAX_VALUE}
                    : type == double.class ? new Object[]{-1e9, 1e9, Double.NaN, Double.POSITIVE_INFINITY}
                    : type == String.class ? new Object[]{null, "", "\u00a7?/..", "x".repeat(5000)} : new Object[]{null};
            for (Object value : values) {
                Settings s = fresh();
                try {
                    for (Section own : s.sections()) if (own.getClass() == section.getClass()) field.set(own, value);
                    s.sanitize();
                    String once = s.json();
                    s.sanitize();
                    assertEquals(field.getName(), once, s.json());
                    if (once.contains("NaN") || once.contains("Infinity")) fail(field.getName() + " keeps an impossible number");
                } catch (RuntimeException e) {
                    throw new AssertionError(field.getName() + " = " + value, e);
                }
                tried++;
            }
        }
        if (tried < 50) fail("too few fields tried: " + tried);
    }

    /** A player's settings go through a save without losing anything. */
    @Test
    public void survivesASave() {
        String saved = fresh().json();
        Settings read = Settings.parse(saved);
        assertNotNull(read);
        read.sanitize();
        assertEquals(saved, read.json());
    }

    /** The file keeps the names of every version, side by side: an older version of the mod still reads it. */
    @Test
    public void theFileStaysFlat() {
        JsonObject file = JsonParser.parseString(fresh().json()).getAsJsonObject();
        for (String name : List.of("language", "zoomStep", "layout", "tabs", "lockKey", "spellStyle", "homes", "recipes", "vaultStacks", "sellSort",
                "skinPresets", "kiWeaponView", "theme", "favorites", "wheels", "sagaFollow")) assertTrue(name, file.has(name));
        for (Section section : new Settings().sections()) assertFalse(file.has(section.getClass().getSimpleName()));
    }

    /** A reset gives the values of a new install, and nothing of what the player made disappears. */
    @Test
    public void aResetKeepsWhatThePlayerMade() {
        Settings s = fresh();
        s.camera.zoomStep = 0.3;
        s.chat.chatHistory = 500;
        s.general.language = "fr";
        s.travel.npcFavorites.add("spawn");
        s.wardrobe.skinPresets.put("a", new ArrayList<>());
        s.camera.reset();
        s.chat.reset();
        s.general.reset();
        s.travel.reset();
        assertEquals(new Settings().camera.zoomStep, s.camera.zoomStep, 0);
        assertEquals(1000, s.chat.chatHistory);
        assertEquals("fr", s.general.language);
        assertEquals(List.of("spawn"), s.travel.npcFavorites);
        assertTrue(s.wardrobe.skinPresets.containsKey("a"));
    }

    @Test
    public void readsAnEmptyFile() {
        Settings read = Settings.parse("{}");
        read.sanitize();
        assertNotNull(read.wheel.wheels);
    }
    /** Options joined in the 3.0: nobody ends up with an automatic teleport they had not chosen. */
    @Test
    public void joinsTheFormerOptions() {
        int[][] cases = {{0, 0, CombatSettings.TRIP_NO}, {1, 0, CombatSettings.TRIP_ASK}, {0, 1, CombatSettings.TRIP_ALWAYS},
                {1, 1, CombatSettings.TRIP_ALWAYS}};
        for (int[] each : cases) {
            Settings s = fresh();
            s.combat.fightPopup = each[0] == 1;
            s.combat.fightTravel = each[1] == 1;
            assertEquals(each[2], s.combat.fightTrip());
        }
        Settings s = fresh();
        assertEquals("as before", CombatSettings.TRIP_ASK, s.combat.fightTrip());
        for (int trip = 0; trip < CombatSettings.TRIPS; trip++) {
            s.combat.fightTrip(trip);
            assertEquals(trip, s.combat.fightTrip());
        }
        s.wheel.wheelOpacity = 0.9;
        s.menu.favorites = new ArrayList<>(List.of("4:Automatic teleport", "2:Whole wheel", "4:Join my clan", "4:Teleport window", "2:Opacity",
                "12:Beerus in HD", "12:All armors in HD", "6:Auto vault", "0:Zoom key"));
        s.sanitize();
        assertEquals(List.of("4:Tournament teleport", "2:Opacity", "4:Join my clan", "12:All armors in HD", "4:Auto vault", "11:Zoom key"),
                s.menu.favorites);
        assertEquals("the wheel keeps its look", 0.9, s.wheel.wheelOpacity, 0);
    }
}
