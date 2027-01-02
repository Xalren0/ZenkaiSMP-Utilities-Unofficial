package fr.zenkaismputilities.core;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings of one domain. Each public field is one line of the settings file, under its own name: names are therefore unique across all
 * sections, and a field that changes section changes nothing for the player.
 */
public abstract class Section {
    /** Repairs what was read from the file: a damaged file or one from another version must never prevent the game from starting. */
    public abstract void sanitize();

    /** Back to the values of a new install, except what is marked as kept. */
    public void reset() {
        try {
            Section fresh = getClass().getConstructor().newInstance();
            for (Field field : fields(getClass())) if (!field.isAnnotationPresent(Kept.class)) field.set(this, field.get(fresh));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(getClass().getName(), e);
        }
    }

    static List<Field> fields(Class<? extends Section> type) {
        List<Field> fields = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) if (Modifier.isPublic(field.getModifiers())
                && !Modifier.isStatic(field.getModifiers())) fields.add(field);
        return fields;
    }

    /**
     * An impossible number (NaN) would slip through the bounds and prevent the settings from being saved: 1, the normal size and
     * opacity.
     */
    protected static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) value = 1;
        return Math.max(min, Math.min(max, value));
    }

    protected static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** The first ones are kept. */
    protected static void cut(List<?> list, int most) {
        while (list.size() > most) list.remove(list.size() - 1);
    }
}
