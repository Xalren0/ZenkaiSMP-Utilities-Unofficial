package fr.zenkaismputilities.render.fast;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.lwjgl.system.MemoryUtil;

/**
 * Silhouette of the Angel aura, drawn by ZenkaiExtra on top of the player. Its buffer was unknown to the fast rendering: an Angel with
 * their aura was therefore written vertex by vertex, on a single core. It also records the place of the body, which another core measures
 * here.
 */
public final class AngelMask {
    private AngelMask() {}

    /** Added to CapturaAngel: the thickness of the outline, stored in the colour. */
    public interface Paint {
        int zenkaismp$paint();
    }

    /** Values imposed by ZenkaiExtra: overlay (0, 10) and light (240, 240). */
    public static final int OVERLAY = 10 << 16, LIGHT = 240 | 240 << 16;
    /** Most bodies followed by ComposicaoAura. */
    private static final int BODIES = 8;
    private static Paint paint;
    private static final MethodHandle COUNT, OPEN, POINT;
    private static final float[][] PLACES;

    static {
        MethodHandle count = null, open = null, point = null;
        float[][] places = null;
        try {
            Class<?> type = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.ComposicaoAura");
            MethodHandles.Lookup look = MethodHandles.lookup();
            count = look.unreflectGetter(field(type, "quantos"));
            open = look.unreflectGetter(field(type, "abertoTemPonto"));
            Method add = type.getMethod("somarPonto", double.class, double.class, double.class);
            point = look.unreflect(add).asType(MethodType.methodType(void.class, double.class, double.class, double.class));
            places = (float[][]) field(type, "CAIXA").get(null);
            if (places.length != BODIES) places = null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            FastLog.LOG.warn("Fast rendering: Angel aura left to ZenkaiExtra", e);
        }
        COUNT = count;
        OPEN = open;
        POINT = point;
        PLACES = places;
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** ZenkaiExtra created its silhouette: there is only one. */
    public static void created(Paint silhouette) {
        paint = silhouette;
    }

    public static int color() {
        return paint.zenkaismp$paint();
    }

    /** False as long as this body has no point: the first piece goes through ZenkaiExtra, which starts the measurement. */
    public static boolean open() {
        if (PLACES == null || paint == null) return false;
        try {
            return (boolean) OPEN.invokeExact() || (int) COUNT.invokeExact() >= BODIES;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Place of the current body: smallest x, y, z, then largest. Null: too many bodies, ZenkaiExtra no longer measures any. */
    public static float[] place() {
        try {
            int at = (int) COUNT.invokeExact();
            return at < BODIES ? PLACES[at] : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** A single vertex, on the game thread. */
    public static void point(float x, float y, float z) {
        try {
            POINT.invokeExact((double) x, (double) y, (double) z);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** Smallest and largest x, y, z of these vertices. May run on any thread. */
    static void measure(float[] into, long from, int vertices, int size) {
        float x0 = Float.POSITIVE_INFINITY, y0 = x0, z0 = x0, x1 = Float.NEGATIVE_INFINITY, y1 = x1, z1 = x1;
        for (long p = from, end = from + (long) vertices * size; p < end; p += size) {
            float x = MemoryUtil.memGetFloat(p), y = MemoryUtil.memGetFloat(p + 4), z = MemoryUtil.memGetFloat(p + 8);
            if (x < x0) x0 = x;
            if (x > x1) x1 = x;
            if (y < y0) y0 = y;
            if (y > y1) y1 = y;
            if (z < z0) z0 = z;
            if (z > z1) z1 = z;
        }
        into[0] = x0;
        into[1] = y0;
        into[2] = z0;
        into[3] = x1;
        into[4] = y1;
        into[5] = z1;
    }

    /** Grows the place of the body. Game thread. */
    static void widen(float[] place, float[] by) {
        for (int i = 0; i < 3; i++) {
            if (by[i] < place[i]) place[i] = by[i];
            if (by[i + 3] > place[i + 3]) place[i + 3] = by[i + 3];
        }
    }
}
