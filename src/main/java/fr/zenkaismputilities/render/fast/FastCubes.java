package fr.zenkaismputilities.render.fast;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.emote.Bends;
import fr.zenkaismputilities.wardrobe.BigBody;
import fr.zenkaismputilities.wardrobe.Limbs;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Cubes of GeckoLib models (players, halos, pets, armour): same vertices, without redoing on every frame the computations that only
 * depend on the model, and spread over several cores by {@link CrowdWork}. CompatPlugin sets the call in GeoRenderer.renderCubesOfBone,
 * when GeckoLib is the one that was checked.
 */
public final class FastCubes {
    /** Added to GeoBone: keeps its fixed copy, which disappears with it. */
    public interface Bone {
        CubeShape zenkaismp$shape();

        void zenkaismp$shape(CubeShape shape);
    }

    private static final MethodHandle HIDDEN, CUBES;
    private static boolean broken;

    static {
        MethodHandle hidden = null, cubes = null;
        try {
            Class<?> bone = Class.forName("software.bernie.geckolib.cache.object.GeoBone");
            hidden = MethodHandles.publicLookup().findVirtual(bone, "isHidden", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            cubes = MethodHandles.publicLookup().findVirtual(bone, "getCubes", MethodType.methodType(List.class))
                    .asType(MethodType.methodType(List.class, Object.class));
        } catch (Throwable t) {
            broken = true;
        }
        HIDDEN = hidden;
        CUBES = cubes;
    }

    /** A renderer that has its own way of drawing a cube keeps it. */
    private static final ClassValue<Boolean> PLAIN = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Method method : type.getMethods()) {
                String name = method.getName();
                if ((name.equals("renderCube") || name.equals("createVerticesOfQuad"))
                        && !method.getDeclaringClass().getName().equals("software.bernie.geckolib.renderer.GeoRenderer")) return false;
            }
            return true;
        }
    };

    private FastCubes() {}

    /** Replaces bone.isHidden(): true when there is nothing left to draw for this bone. */
    public static boolean done(Object bone, Object renderer, PoseStack stack, VertexConsumer consumer, int light, int overlay,
            float r, float g,
            float b, float a) throws Throwable {
        if ((boolean) HIDDEN.invokeExact(bone) || Limbs.whole()) return true;
        CubeShape cut = Limbs.hidden() ? Limbs.cut(bone) : null;
        if (cut != null && !fast(cut, bone, renderer, stack, consumer, light, overlay, r, g, b, a))
            Limbs.emit(cut, stack, consumer, light, overlay, r, g, b, a);
        if (cut == null && bent(bone, stack, consumer, light, overlay, r, g, b, a)) return true;
        return cut != null || fast(null, bone, renderer, stack, consumer, light, overlay, r, g, b, a);
    }

    /** Elbow or knee of an emote: the faces are cut and written one by one. */
    private static boolean bent(Object bone, PoseStack stack, VertexConsumer consumer, int light, int overlay, float r, float g,
            float b, float a) throws Throwable {
        VertexConsumer to = bone instanceof Bone ? Bends.cubes(bone, stack, consumer) : null;
        CubeShape shape = to == null ? null : shape((Bone) bone, (List<?>) CUBES.invokeExact(bone));
        if (shape == null) return false;
        Limbs.emit(shape, stack, to, light, overlay, r, g, b, a);
        return true;
    }

    private static boolean fast(CubeShape shape, Object bone, Object renderer, PoseStack stack, VertexConsumer consumer, int light,
            int overlay,
            float r, float g, float b, float a) throws Throwable {
        if (broken || !(bone instanceof Bone keeper) || !RenderSystem.isOnRenderThread() || !PLAIN.get(renderer.getClass())) return false;
        if (shape == null) shape = BigBody.trimmed(bone) ? trimmed(bone, (List<?>) CUBES.invokeExact(bone))
                : shape(keeper, (List<?>) CUBES.invokeExact(bone));
        if (shape == null) return false;
        if (shape.quads == 0) return true;
        int buffers = CrowdTargets.find(consumer);
        for (int i = 0; i < buffers; i++) if (!CrowdTargets.BUFFERS[i].zenkaismp$ready()) return false;
        if (buffers == 0) return false;
        PoseStack.Pose pose = stack.last();
        int color = (int) (r * 255) & 255 | ((int) (g * 255) & 255) << 8 | ((int) (b * 255) & 255) << 16 | (int) (a * 255) << 24;
        for (int i = 0; i < buffers; i++) {
            CrowdBuffer buffer = CrowdTargets.BUFFERS[i];
            long at = buffer.zenkaismp$reserve(shape.quads);
            boolean extended = buffer.zenkaismp$extended(), masked = CrowdTargets.MASKED[i];
            CrowdWork.add(buffer, shape, at, pose.pose(), pose.normal(), extended, CrowdTargets.UP[i],
                    masked ? CrowdTargets.COLORS[i] : color,
                    masked ? CrowdTargets.OVERLAYS[i] : overlay,
                    masked ? CrowdTargets.LIGHTS[i] : light, extended ? FastVertex.ids() : 0,
                    extended ? FastVertex.item() : 0, CrowdTargets.PLACES[i]);
        }
        return true;
    }

    private static final Map<Object, CubeShape> TRIMMED = new MapMaker().weakKeys().makeMap(); // By identity, like BigBody.

    /** Separate copy: the same bone is also used to draw the skin and the other armour, with all its faces. */
    private static CubeShape trimmed(Object bone, List<?> cubes) throws ReflectiveOperationException {
        CubeShape shape = TRIMMED.get(bone);
        if (shape == null) {
            TRIMMED.put(bone, shape = copy(cubes));
        }
        return shape;
    }

    private static CubeShape copy(List<?> cubes) throws ReflectiveOperationException {
        CubeShape.Cube[] all = new CubeShape.Cube[cubes.size()];
        for (int i = 0; i < all.length; i++) all[i] = cube(cubes.get(i));
        return new CubeShape(all);
    }

    /** Fresh copy of the cubes of this bone. */
    public static CubeShape copy(Object bone) throws ReflectiveOperationException {
        return copy((List<?>) get(bone, "getCubes"));
    }

    private static CubeShape shape(Bone keeper, List<?> cubes) {
        CubeShape shape = keeper.zenkaismp$shape();
        if (shape != null && shape.cubes.length == cubes.size()) {
            int i = 0;
            while (i < shape.cubes.length && shape.cubes[i].source() == cubes.get(i)) i++;
            if (i == shape.cubes.length) return shape;
        }
        try {
            shape = copy(cubes);
            keeper.zenkaismp$shape(shape);
            return shape;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            FastLog.LOG.warn("Fast rendering: models left to GeckoLib", e);
            return null;
        }
    }

    private static CubeShape.Cube cube(Object cube) throws ReflectiveOperationException {
        Vec3 pivot = (Vec3) get(cube, "pivot"), turn = (Vec3) get(cube, "rotation"), size = (Vec3) get(cube, "size");
        Object[] quads = (Object[]) get(cube, "quads");
        int count = 0;
        for (Object quad : quads) if (quad != null) count++;
        float[] normals = new float[count * 3], points = new float[count * 20];
        int n = 0, k = 0;
        for (Object quad : quads) {
            if (quad == null) continue;
            Vector3f normal = (Vector3f) get(quad, "normal");
            normals[n++] = normal.x;
            normals[n++] = normal.y;
            normals[n++] = normal.z;
            Object[] vertices = (Object[]) get(quad, "vertices");
            if (vertices.length != 4) throw new IllegalStateException("face with " + vertices.length + " vertices");
            for (Object vertex : vertices) {
                Vector3f at = (Vector3f) get(vertex, "position");
                points[k++] = at.x;
                points[k++] = at.y;
                points[k++] = at.z;
                points[k++] = (float) get(vertex, "texU");
                points[k++] = (float) get(vertex, "texV");
            }
        }
        float x = (float) turn.x, y = (float) turn.y, z = (float) turn.z;
        return new CubeShape.Cube(cube, (float) (pivot.x / 16.0), (float) (pivot.y / 16.0), (float) (pivot.z / 16.0),
                (float) (-pivot.x / 16.0), (float) (-pivot.y / 16.0), (float) (-pivot.z / 16.0),
                z == 0 ? null : new Quaternionf().rotationXYZ(0f, 0f, z), y == 0 ? null : new Quaternionf().rotationXYZ(0f, y, 0f),
                x == 0 ? null : new Quaternionf().rotationXYZ(x, 0f, 0f), size.x == 0, size.y == 0, size.z == 0, normals, points);
    }

    private static Object get(Object from, String name) throws ReflectiveOperationException {
        return from.getClass().getMethod(name).invoke(from);
    }
}
