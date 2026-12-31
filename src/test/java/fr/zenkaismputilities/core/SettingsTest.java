package fr.zenkaismputilities.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

/** A settings file that is damaged or from another version must never prevent the game from starting. */
public class SettingsTest {
    private static final Gson GSON = new GsonBuilder().serializeSpecialFloatingPointValues().create();

    private static Settings fresh() {
        Settings s = new Settings();
        s.sanitize();
        return s;
    }

    /** Each field in turn, emptied or pushed out of bounds: repaired, and the repair no longer moves afterwards. */
    @Test
    public void repairsEveryField() throws IllegalAccessException {
        int tried = 0;
        for (Field field : Settings.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) continue;
            field.setAccessible(true);
            Class<?> type = field.getType();
            Object[] values = type == boolean.class ? new Object[0]
                    : type == int.class ? new Object[]{Integer.MIN_VALUE, -1, Integer.MAX_VALUE}
                    : type == long.class ? new Object[]{Long.MIN_VALUE, Long.MAX_VALUE}
                    : type == double.class ? new Object[]{-1e9, 1e9, Double.NaN, Double.POSITIVE_INFINITY}
                    : type == String.class ? new Object[]{null, "", "\u00a7?/..", "x".repeat(5000)} : new Object[]{null};
            for (Object value : values) {
                Settings s = fresh();
                try {
                    field.set(s, value);
                    s.sanitize();
                    String once = GSON.toJson(s);
                    s.sanitize();
                    assertEquals(field.getName(), once, GSON.toJson(s));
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
        String saved = GSON.toJson(fresh());
        Settings read = GSON.fromJson(saved, Settings.class);
        assertNotNull(read);
        read.sanitize();
        assertEquals(saved, GSON.toJson(read));
    }

    @Test
    public void readsAnEmptyFile() {
        Settings read = GSON.fromJson("{}", Settings.class);
        read.sanitize();
        assertNotNull(read.wheels);
    }
    /** Options joined in the 3.0: nobody ends up with an automatic teleport they had not chosen. */
    @Test
    public void joinsTheFormerOptions() {
        int[][] cases = {{0, 0, Settings.TRIP_NO}, {1, 0, Settings.TRIP_ASK}, {0, 1, Settings.TRIP_ALWAYS}, {1, 1, Settings.TRIP_ALWAYS}};
        for (int[] each : cases) {
            Settings s = fresh();
            s.fightPopup = each[0] == 1;
            s.fightTravel = each[1] == 1;
            assertEquals(each[2], s.fightTrip());
        }
        Settings s = fresh();
        assertEquals("as before", Settings.TRIP_ASK, s.fightTrip());
        for (int trip = 0; trip < Settings.TRIPS; trip++) {
            s.fightTrip(trip);
            assertEquals(trip, s.fightTrip());
        }
        s.wheelOpacity = 0.9;
        s.favorites = new ArrayList<>(List.of("4:Automatic teleport", "2:Whole wheel", "4:Join my clan", "4:Teleport window", "2:Opacity",
                "12:Beerus in HD", "12:All armors in HD", "6:Auto vault", "0:Zoom key"));
        s.sanitize();
        assertEquals(List.of("4:Tournament teleport", "2:Opacity", "4:Join my clan", "12:All armors in HD", "4:Auto vault", "11:Zoom key"), s.favorites);
        assertEquals("the wheel keeps its look", 0.9, s.wheelOpacity, 0);
    }
}
