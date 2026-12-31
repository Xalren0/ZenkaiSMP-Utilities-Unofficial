package fr.zenkaismputilities;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.system.MemoryUtil;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Silhouette de l'aura des Angel, dessinée par ZenkaiExtra en plus du joueur. Son tampon n'était pas connu du rendu rapide : un Angel
 * avec son aura était donc écrit sommet par sommet, sur un seul cœur. Elle relève aussi la place du corps, qu'un autre cœur mesure ici.
 */
public final class AngelMask {
    private AngelMask() {}

    /** Ajouté à CapturaAngel : l'épaisseur du contour, rangée dans la couleur. */
    public interface Paint {
        int zenkaismp$paint();
    }

    /** Valeurs imposées par ZenkaiExtra : overlay (0, 10) et lumière (240, 240). */
    public static final int OVERLAY = 10 << 16, LIGHT = 240 | 240 << 16;
    /** Corps suivis au plus par ComposicaoAura. */
    private static final int BODIES = 8;
    public static Paint paint;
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
            LogManager.getLogger("ZenkaiSMP Utilities (Unofficial)").warn("Rendu rapide : aura des Angel laissee a ZenkaiExtra", e);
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

    /** Faux tant que ce corps n'a aucun point : le premier morceau passe par ZenkaiExtra, qui commence la mesure. */
    public static boolean open() {
        if (PLACES == null || paint == null) return false;
        try {
            return (boolean) OPEN.invokeExact() || (int) COUNT.invokeExact() >= BODIES;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Place du corps en cours : x, y, z les plus petits, puis les plus grands. Null : trop de corps, ZenkaiExtra n'en mesure plus. */
    public static float[] place() {
        try {
            int at = (int) COUNT.invokeExact();
            return at < BODIES ? PLACES[at] : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Un seul sommet, sur le fil du jeu. */
    public static void point(float x, float y, float z) {
        try {
            POINT.invokeExact((double) x, (double) y, (double) z);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** Plus petits et plus grands x, y, z de ces sommets. Peut tourner sur n'importe quel fil. */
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

    /** Agrandit la place du corps. Fil du jeu. */
    static void widen(float[] place, float[] by) {
        for (int i = 0; i < 3; i++) {
            if (by[i] < place[i]) place[i] = by[i];
            if (by[i + 3] > place[i + 3]) place[i + 3] = by[i + 3];
        }
    }
}
