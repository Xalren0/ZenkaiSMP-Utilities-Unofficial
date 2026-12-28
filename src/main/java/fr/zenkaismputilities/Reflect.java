package fr.zenkaismputilities;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Accès par leur nom aux classes de ZenkaiExtra et de DragonMineZ, qui ne sont pas des dépendances du projet. Chaque champ et
 * chaque méthode n'est cherché qu'une fois. Un nom absent lève une ReflectiveOperationException : l'appelant se met en repos.
 */
final class Reflect {
    private Reflect() {}

    private static final ClassValue<Map<String, Field>> FIELDS = new ClassValue<>() {
        @Override
        protected Map<String, Field> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private static final ClassValue<Map<String, Method>> METHODS = new ClassValue<>() {
        @Override
        protected Map<String, Method> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    /** Champ de cette classe ou d'une classe parente, même privé. */
    static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field known = FIELDS.get(type).get(name);
        if (known != null) return known;
        for (Class<?> at = type; at != null; at = at.getSuperclass()) {
            for (Field found : at.getDeclaredFields()) {
                if (!found.getName().equals(name)) continue;
                found.setAccessible(true);
                FIELDS.get(type).put(name, found);
                return found;
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    /** Méthode de cette classe, d'une classe parente ou d'une interface, même privée. */
    static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        String key = parameters.length == 0 ? name : name + Arrays.toString(parameters);
        Method known = METHODS.get(type).get(key);
        if (known != null) return known;
        Method found = null;
        for (Class<?> at = type; at != null && found == null; at = at.getSuperclass()) {
            try {
                found = at.getDeclaredMethod(name, parameters);
            } catch (NoSuchMethodException e) {
                // Peut-être dans la classe parente.
            }
        }
        if (found == null) found = type.getMethod(name, parameters);
        found.setAccessible(true);
        METHODS.get(type).put(key, found);
        return found;
    }

    static Object get(Object target, String name) throws ReflectiveOperationException {
        return field(target.getClass(), name).get(target);
    }

    static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        field(target.getClass(), name).set(target, value);
    }

    /** Appel sans argument. */
    static Object call(Object target, String name) throws ReflectiveOperationException {
        return method(target.getClass(), name).invoke(target);
    }

    private static Capability<?> sheet;

    /** Fiche DragonMineZ d'un joueur (StatsData), portée par l'entité ; null tant qu'elle n'est pas arrivée. */
    static Object stats(Player player) throws ReflectiveOperationException {
        if (sheet == null) sheet = (Capability<?>) Class.forName("com.dragonminez.common.stats.StatsCapability").getField("INSTANCE").get(null);
        return player.getCapability(sheet).resolve().orElse(null);
    }
}
