package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

/** Un fichier de réglages abîmé ou venu d'une autre version ne doit jamais empêcher le jeu de démarrer. */
public class SettingsTest {
    private static final Gson GSON = new GsonBuilder().serializeSpecialFloatingPointValues().create();

    private static Settings fresh() {
        Settings s = new Settings();
        s.sanitize();
        return s;
    }

    /** Chaque champ à son tour, vidé ou poussé hors limites : réparé, et la réparation ne bouge plus ensuite. */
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
                    if (once.contains("NaN") || once.contains("Infinity")) fail(field.getName() + " garde un nombre impossible");
                } catch (RuntimeException e) {
                    throw new AssertionError(field.getName() + " = " + value, e);
                }
                tried++;
            }
        }
        if (tried < 50) fail("trop peu de champs essayés : " + tried);
    }

    /** Les réglages d'un joueur traversent un enregistrement sans rien perdre. */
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
}
