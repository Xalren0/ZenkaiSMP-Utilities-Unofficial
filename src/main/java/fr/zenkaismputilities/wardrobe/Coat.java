package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;

/**
 * Long coat (Gambler's coat) worn under a cape. ZenkaiExtra computes the cape against the bare body: it went through the coat. The cloth
 * of the cape now avoids the volume of the coat and its back tail; the collar and shoulder pads, hidden below, are no longer drawn.
 */
public final class Coat {
    /** Added to CapaPose. */
    public interface Pose {
        float[] zenkaismp$boxes();

        float[] zenkaismp$trunk();
    }

    /** Added to CapaEstado: the coat under this cape, read by the thread that computes it. */
    public interface Holder {
        void zenkaismp$coat(Coat coat);
    }

    /** Added to SobretudoFisica: the points of the coat tail. */
    public interface Cloth {
        double[] zenkaismp$points();
    }

    private static final int ROWS = 9, COLUMNS = 13;
    private static final long OLD = 500_000_000L;
    /** Extent of the coat drawing on a body of normal size, in sixteenths: trunk, then sleeves (x counted from the trunk). */
    private static final float[] TRUNK = {-4.75F, 12F, -3F, 4.75F, 24F, 2.85F}, SLEEVE = {4F, 12F, -2.7F, 8.75F, 24.5F, 2.85F};
    private static final float MARGIN = 0.4F, DEEP = 2.2F;
    /** Top of the collar and shoulder pads in the model; everything that sticks out is hidden by the cape. */
    private static final float TOP = 26.65F / 16F;
    private static final Map<Player, Coat> WORN = new WeakHashMap<>();
    private static MethodHandle cape;
    private static boolean noCape;
    private static Player drawing;
    private static boolean covered;
    /** The coat of the player whose cape is being drawn, on the game thread. */
    private static Coat current;
    /** CapeWork gives the coat to the cape itself: it may be computed by another thread. */
    private static boolean handed;

    private final double[] at, normal;
    private final float[][] boxes = new float[3][];
    /** Widening of the coat by the armour: the collar and the clasp of the cape follow, otherwise they stay hidden below. */
    private final float wide, deep;
    private final long time = System.nanoTime();

    private Coat(double[] points, float hipY, float hipZ, float[][] body) {
        at = new double[ROWS * COLUMNS * 3];
        normal = new double[at.length];
        for (int i = 0; i < at.length; i += 3) {
            // The cape counts x the other way.
            at[i] = -points[i];
            at[i + 1] = points[i + 1] + hipY * 16;
            at[i + 2] = points[i + 2] + hipZ * 16;
        }
        for (int row = 0; row < ROWS; row++) for (int column = 0; column < COLUMNS; column++) {
            int left = 3 * (row * COLUMNS + Math.max(0, column - 1)), right = 3 * (row * COLUMNS + Math.min(COLUMNS - 1, column + 1));
            int up = 3 * (Math.max(0, row - 1) * COLUMNS + column), down = 3 * (Math.min(ROWS - 1, row + 1) * COLUMNS + column);
            double ax = at[right] - at[left], ay = at[right + 1] - at[left + 1], az = at[right + 2] - at[left + 2];
            double bx = at[down] - at[up], by = at[down + 1] - at[up + 1], bz = at[down + 2] - at[up + 2];
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double length = Math.max(1.0E-9, Math.sqrt(nx * nx + ny * ny + nz * nz));
            int i = 3 * (row * COLUMNS + column);
            normal[i] = nx / length;
            normal[i + 1] = ny / length;
            normal[i + 2] = nz / length;
        }
        // "Outwards" direction: the one of the middle of the back, at the top of the tail.
        if (normal[3 * (COLUMNS / 2) + 2] < 0) for (int i = 0; i < normal.length; i++) normal[i] = -normal[i];
        wide = Math.max(1, (body[0][3] - body[0][0]) * 2);
        deep = Math.max(1, (body[0][5] - body[0][2]) * 4);
        for (int part = 0; part < 3; part++) {
            float[] b = body[part], shape = part == 0 ? TRUNK : SLEEVE;
            // A wider body model stretches the coat by as much. Right arm: x from 4 to 8; left: the opposite.
            float[] normalBody = part == 0 ? new float[]{-4, 12, -2, 4, 24, 2} : part == 1 ? new float[]{4, 12, -2, 8, 24, 2}
                    : new float[]{-8, 12, -2, -4, 24, 2};
            float[] mesh = part == 2 ? new float[]{-shape[3], shape[1], shape[2], -shape[0], shape[4], shape[5]} : shape;
            float[] box = new float[6];
            for (int axis = 0; axis < 3; axis++) {
                float low = b[axis] * 16, stretch = (b[axis + 3] * 16 - low) / (normalBody[axis + 3] - normalBody[axis]);
                float from = low + (mesh[axis] - normalBody[axis]) * stretch, to = low + (mesh[axis + 3] - normalBody[axis]) * stretch;
                box[axis] = axis == 0 ? -(from + to) / 2 : (from + to) / 2;
                box[axis + 3] = (to - from) / 2;
            }
            boxes[part] = box;
        }
    }

    // ------------------------------------------------------------------ the coat is drawn

    public static void begin(Player player) {
        drawing = player;
        covered = caped(player);
        if (!covered) WORN.remove(player);
    }

    /** After the tail is computed. body: trunk, right arm, left arm, armour included, in blocks. */
    public static void shaped(double[] points, float hipY, float hipZ, float[][] body) {
        if (covered && drawing != null) WORN.put(drawing, new Coat(points, hipY, hipZ, body));
    }

    /** True for a face of the collar or of a shoulder pad, under a cape. */
    public static boolean hides(int[] vertices) {
        if (!covered) return false;
        int step = vertices.length / 4;
        for (int i = 0; i < 4; i++) if (Float.intBitsToFloat(vertices[i * step + 1]) > TOP) return true;
        return false;
    }

    private static boolean caped(Player player) {
        if (noCape) return false;
        try {
            if (cape == null) {
                Method method = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.capas.ClientCapas").getMethod("de", Player.class);
                cape = MethodHandles.lookup().unreflect(method).asType(MethodType.methodType(String.class, Player.class));
            }
            return (String) cape.invokeExact(player) != null;
        } catch (Throwable e) {
            noCape = true;
            ZenkaiSMPUtilities.LOGGER.warn("Capes of ZenkaiExtra not readable", e);
            return false;
        }
    }

    // ------------------------------------------------------------------ the cape is drawn

    /** Before the cape is computed: the cloth will avoid the coat instead of the body. */
    public static void wear(Player player, Object pose) {
        Coat coat = WORN.get(player);
        current = coat != null && System.nanoTime() - coat.time < OLD ? coat : null;
        if (current == null || !(pose instanceof Pose body)) return;
        float[] boxes = body.zenkaismp$boxes();
        for (int part = 0; part < 3; part++) {
            // CapaPose stores the trunk, the head, the right arm, the left arm, then the legs.
            int to = 18 * (part == 0 ? 0 : part + 1) + 12;
            System.arraycopy(coat.boxes[part], 0, boxes, to, 6);
        }
        float[] trunk = body.zenkaismp$trunk();
        for (int row = 0; row < 12; row += 4) {
            trunk[row] *= coat.wide;
            trunk[row + 2] *= coat.deep;
        }
        for (int leg = 4; leg < 6; leg++) {
            boxes[18 * leg + 15] += 0.6F;
            boxes[18 * leg + 17] += 1F;
        }
    }

    /** The cape is computed by CapeWork: it receives its coat now, whichever thread does the rest. */
    public static void hand(Object cape) {
        handed = true;
        if (cape instanceof Holder holder) holder.zenkaismp$coat(current);
    }

    /** CapaEstado computed directly by ZenkaiExtra, on the game thread. */
    public static void direct(Holder cape) {
        if (!handed) cape.zenkaismp$coat(current);
    }

    /** Last touch-up of the displayed points: even attached to the neck or one frame late, they stay outside. */
    public void push(float[] points, Pose pose) {
        float[] boxes = pose.zenkaismp$boxes(), t = pose.zenkaismp$trunk();
        for (int i = 0; i + 2 < points.length; i += 3) {
            for (int part = 0; part < 3; part++) out(points, i, boxes, 18 * (part == 0 ? 0 : part + 1));
            double x = points[i] - t[3], y = points[i + 1] - t[7], z = points[i + 2] - t[11];
            double bx = (t[0] * x + t[4] * y + t[8] * z) / wide, by = t[1] * x + t[5] * y + t[9] * z,
                    bz = (t[2] * x + t[6] * y + t[10] * z) / deep;
            double all = 0, near = 1.0E9, ax = 0, ay = 0, az = 0, nx = 0, ny = 0, nz = 0;
            for (int k = 0; k < at.length; k += 3) {
                double dx = bx - at[k], dy = by - at[k + 1], dz = bz - at[k + 2], d = dx * dx + dy * dy + dz * dz;
                if (d > 25) continue;
                near = Math.min(near, d);
                double w = 1 / ((d + 0.2) * (d + 0.2));
                all += w;
                ax += w * at[k];
                ay += w * at[k + 1];
                az += w * at[k + 2];
                nx += w * normal[k];
                ny += w * normal[k + 1];
                nz += w * normal[k + 2];
            }
            // Above the waist, the volume of the trunk is enough; far from the tail, nothing to avoid.
            if (near > 9 || by > at[1] + 0.5) continue;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length < 1.0E-9) continue;
            nx /= length;
            ny /= length;
            nz /= length;
            double outside = (bx - ax / all) * nx + (by - ay / all) * ny + (bz - az / all) * nz, miss = 0.75 + MARGIN - outside;
            if (miss <= 0 || miss > 4) continue;
            nx *= miss / wide;
            ny *= miss;
            nz *= miss / deep;
            points[i] += (float) (t[0] * nx + t[1] * ny + t[2] * nz);
            points[i + 1] += (float) (t[4] * nx + t[5] * ny + t[6] * nz);
            points[i + 2] += (float) (t[8] * nx + t[9] * ny + t[10] * nz);
        }
    }

    /** Takes a point out of a volume, through the closest face. Very deep inside (arm raised through the cape): left as before. */
    private static void out(float[] points, int i, float[] m, int s) {
        float x = points[i] - m[s + 3], y = points[i + 1] - m[s + 7], z = points[i + 2] - m[s + 11];
        float best = 1.0E9F, push = 0;
        int axis = -1;
        for (int k = 0; k < 3; k++) {
            float d = m[s + k] * x + m[s + 4 + k] * y + m[s + 8 + k] * z - m[s + 12 + k], miss = m[s + 15 + k] + MARGIN - Math.abs(d);
            if (miss <= 0) return;
            if (miss < best) {
                best = miss;
                push = d < 0 ? -miss : miss;
                axis = k;
            }
        }
        if (best > DEEP) return;
        points[i] += m[s + axis] * push;
        points[i + 1] += m[s + 4 + axis] * push;
        points[i + 2] += m[s + 8 + axis] * push;
    }
}
