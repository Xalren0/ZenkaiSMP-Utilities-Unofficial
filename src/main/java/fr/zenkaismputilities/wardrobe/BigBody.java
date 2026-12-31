package fr.zenkaismputilities.wardrobe;

import com.google.common.collect.MapMaker;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Collars of Champa and Beerus on a large body. Its torso is made of two cubes, the belly sticking out under the chest; the top of the
 * belly received the picture of the neck, hence a bar of coloured pieces across the torso. This face is no longer drawn (the skin is
 * below) and the collar stops at the joint, with a separate image.
 */
public final class BigBody {
    private BigBody() {}

    /** Top face of a cube wider than the one placed on it. */
    private record Ledge(Object[] quads, int index, Object quad) {}

    private static final Ledge NONE = new Ledge(null, 0, null);
    /** By identity: for GeckoLib, two bones with the same name are equal, even from two models. */
    private static final Map<Object, Ledge> LEDGES = new MapMaker().weakKeys().makeMap();
    private static Ledge open = NONE;
    private static Object bone;
    private static boolean broken;

    /** Before the torso of an armour: removes the extra face. end() must follow. */
    public static void begin(Object body, ResourceLocation texture) {
        end();
        String path = texture == null ? "" : texture.getPath(), name = path.substring(path.lastIndexOf('/') + 1);
        if (broken || !name.startsWith("beerus_") && !name.startsWith("champa_")) return;
        Ledge ledge = LEDGES.get(body);
        if (ledge == null) LEDGES.put(body, ledge = look(body));
        if (ledge == NONE) return;
        open = ledge;
        bone = body;
        ledge.quads[ledge.index] = null;
    }

    public static ResourceLocation texture(ResourceLocation texture) {
        return open == NONE ? texture : Skins.big(texture);
    }

    public static void end() {
        if (open == NONE) return;
        open.quads[open.index] = open.quad;
        open = NONE;
        bone = null;
    }

    /** True while this bone is drawn without its extra face: it needs its own fixed copy (FastCubes). */
    public static boolean trimmed(Object body) {
        return bone == body;
    }

    private static Ledge look(Object body) {
        try {
            List<?> cubes = (List<?>) get(body, "getCubes");
            Object[] low = null;
            float[] below = null, above = null;
            for (Object cube : cubes) {
                Object[] quads = (Object[]) get(cube, "quads");
                float[] box = box(quads);
                if (below == null || box[1] < below[1]) {
                    if (below != null && (above == null || below[1] > above[1])) above = below;
                    below = box;
                    low = quads;
                } else if (above == null || box[1] > above[1]) above = box;
            }
            if (cubes.size() != 2 || above == null || below[1] >= above[1] - 0.01f || below[2] - below[3] <= above[2] - above[3] + 0.001f
                    && below[4] - below[5] <= above[4] - above[5] + 0.001f) return NONE;
            for (int i = 0; i < low.length; i++) if (low[i] != null && top(low[i], below[1])) return new Ledge(low, i, low[i]);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Big body armor left as it is", e);
        }
        return NONE;
    }

    /** Are the four vertices of the face at the very top of the cube? */
    private static boolean top(Object quad, float height) throws ReflectiveOperationException {
        for (Object vertex : (Object[]) get(quad, "vertices"))
            if (Math.abs(((org.joml.Vector3f) get(vertex, "position")).y - height) > 0.0001f) return false;
        return true;
    }

    /** {-, top, x max, x min, z max, z min} */
    private static float[] box(Object[] quads) throws ReflectiveOperationException {
        float[] box = {0f, -1e9f, -1e9f, 1e9f, -1e9f, 1e9f};
        for (Object quad : quads) {
            if (quad == null) continue;
            for (Object vertex : (Object[]) get(quad, "vertices")) {
                org.joml.Vector3f at = (org.joml.Vector3f) get(vertex, "position");
                box[1] = Math.max(box[1], at.y);
                box[2] = Math.max(box[2], at.x);
                box[3] = Math.min(box[3], at.x);
                box[4] = Math.max(box[4], at.z);
                box[5] = Math.min(box[5], at.z);
            }
        }
        return box;
    }

    private static Object get(Object from, String name) throws ReflectiveOperationException {
        Method method = from.getClass().getMethod(name);
        return method.invoke(from);
    }
}
