package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Finds the real buffers behind a VertexConsumer. A transformed player is drawn into two buffers at once: their own, and the DragonMineZ
 * mask, which keeps the places but imposes the colour, light and normal. The Angel aura has its own (AngelMask).
 */
public final class CrowdTargets {
    /** Added to VertexMultiConsumer.Double. */
    public interface Twin {
        VertexConsumer zenkaismp$first();

        VertexConsumer zenkaismp$second();
    }

    /** Added to the DragonMineZ mask. */
    public interface Mask {
        VertexConsumer zenkaismp$target();

        int zenkaismp$color();

        default int zenkaismp$overlay() {
            return 0;
        }

        default int zenkaismp$light() {
            return 0;
        }

        /** True when the normal is always (0, 1, 0). */
        default boolean zenkaismp$up() {
            return true;
        }

        /** False: this piece must go through the original code. */
        default boolean zenkaismp$open() {
            return true;
        }

        /** Place of the body to grow with these vertices (AngelMask), or null. */
        default float[] zenkaismp$place() {
            return null;
        }
    }

    static final int MAX = 4;
    static final CrowdBuffer[] BUFFERS = new CrowdBuffer[MAX];
    static final boolean[] MASKED = new boolean[MAX];
    static final int[] COLORS = new int[MAX], OVERLAYS = new int[MAX], LIGHTS = new int[MAX];
    static final boolean[] UP = new boolean[MAX];
    static final float[][] PLACES = new float[MAX][];
    private static VertexConsumer known;
    private static boolean plain;
    private static int count;

    private CrowdTargets() {}

    /** Number of buffers to fill, or 0 when one of them is unknown. */
    static int find(VertexConsumer consumer) {
        count = 0;
        return into(consumer) ? count : 0;
    }

    private static boolean into(VertexConsumer consumer) {
        if (consumer instanceof Twin twin) return into(twin.zenkaismp$first()) && into(twin.zenkaismp$second());
        Mask mask = consumer instanceof Mask one ? one : null;
        VertexConsumer target = mask != null ? mask.zenkaismp$target() : consumer;
        if (count == MAX || !(target instanceof CrowdBuffer buffer) || mask != null && !mask.zenkaismp$open()) return false;
        // Twice the same buffer: the faces would be interleaved there, the game is left in charge.
        for (int i = 0; i < count; i++) if (BUFFERS[i] == buffer) return false;
        BUFFERS[count] = buffer;
        MASKED[count] = mask != null;
        COLORS[count] = mask != null ? mask.zenkaismp$color() : 0;
        OVERLAYS[count] = mask != null ? mask.zenkaismp$overlay() : 0;
        LIGHTS[count] = mask != null ? mask.zenkaismp$light() : 0;
        UP[count] = mask != null && mask.zenkaismp$up();
        PLACES[count++] = mask != null ? mask.zenkaismp$place() : null;
        return true;
    }

    /** True when a vertex sent at once gives the same thing here as the seven separate calls. */
    public static boolean whole(VertexConsumer consumer) {
        if (consumer instanceof BufferBuilder) return true;
        if (consumer != known) {
            known = consumer;
            plain = simple(consumer);
        }
        return plain;
    }

    private static boolean simple(VertexConsumer consumer) {
        if (consumer instanceof Twin twin) return simple(twin.zenkaismp$first()) && simple(twin.zenkaismp$second());
        return consumer instanceof BufferBuilder || consumer instanceof Mask;
    }
}
