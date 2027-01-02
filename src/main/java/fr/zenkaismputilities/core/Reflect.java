package fr.zenkaismputilities.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;

/**
 * Access by name to the classes of ZenkaiExtra and DragonMineZ, which are not dependencies of the project. Each field and method is
 * looked up only once. A missing name throws a ReflectiveOperationException: the caller goes to rest.
 */
public final class Reflect {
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

    /** Field of this class or of a parent class, even private. */
    public static Field field(Class<?> type, String name) throws NoSuchFieldException {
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

    /** Method of this class, of a parent class or of an interface, even private. */
    public static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        String key = parameters.length == 0 ? name : name + Arrays.toString(parameters);
        Method known = METHODS.get(type).get(key);
        if (known != null) return known;
        Method found = null;
        for (Class<?> at = type; at != null && found == null; at = at.getSuperclass()) {
            try {
                found = at.getDeclaredMethod(name, parameters);
            } catch (NoSuchMethodException e) {
                // Perhaps in the parent class.
            }
        }
        if (found == null) found = type.getMethod(name, parameters);
        found.setAccessible(true);
        METHODS.get(type).put(key, found);
        return found;
    }

    /** Public method with this name and this number of parameters, whatever their types. */
    public static Method any(Class<?> type, String name, int parameters) throws NoSuchMethodException {
        for (Method method : type.getMethods()) if (method.getName().equals(name) && method.getParameterCount() == parameters) return method;
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    public static Object get(Object target, String name) throws ReflectiveOperationException {
        return field(target.getClass(), name).get(target);
    }

    public static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        field(target.getClass(), name).set(target, value);
    }

    /** Call without arguments. */
    public static Object call(Object target, String name) throws ReflectiveOperationException {
        return method(target.getClass(), name).invoke(target);
    }

    private static Capability<?> sheet;

    /** DragonMineZ sheet of a player (StatsData), carried by the entity; null until it has arrived. */
    public static Object stats(Player player) throws ReflectiveOperationException {
        if (sheet == null) sheet = (Capability<?>) Class.forName("com.dragonminez.common.stats.StatsCapability").getField("INSTANCE").get(null);
        return player.getCapability(sheet).resolve().orElse(null);
    }
}
