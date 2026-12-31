package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;

/** Sort of transparent faces, from the farthest to the closest. Same order as the game and Embeddium, ties included. */
public final class DepthSort {
    private static final int BITS = 11, SIZE = 1 << BITS, MASK = SIZE - 1;

    private DepthSort() {}

    /** The game sort for a given distance (shadows, menus), but faster. Call set by CompatPlugin. */
    public static VertexSorting over(VertexSorting game, VertexSorting.DistanceFunction distance) {
        return new Flat(game, distance);
    }

    /** A sort by any distance, even negative. */
    record Flat(VertexSorting game, VertexSorting.DistanceFunction distance) implements VertexSorting {
        @Override
        public int[] sort(Vector3f[] points) {
            int n = points.length;
            if (n < 256) return game.sort(points);
            float[] keys = new float[n];
            for (int i = 0; i < n; i++) keys[i] = distance.apply(points[i]);
            int[] order = any(keys);
            return order != null ? order : game.sort(points);
        }
    }

    /** The order of the keys, or null when one of them is not a number. */
    static int[] any(float[] keys) {
        int n = keys.length;
        int[] bits = new int[n];
        for (int i = 0; i < n; i++) {
            if (keys[i] != keys[i]) return null;
            // Same order as Float.compare, from the largest key to the smallest.
            int raw = Float.floatToRawIntBits(keys[i]);
            bits[i] = raw < 0 ? raw : ~raw & 0x7FFFFFFF;
        }
        return order(bits);
    }

    /** The order of the keys, or null when one of them is not an ordinary distance: the original sort then takes care of it. */
    public static int[] far(float[] keys) {
        int n = keys.length;
        int[] bits = new int[n];
        for (int i = 0; i < n; i++) {
            int raw = Float.floatToRawIntBits(keys[i]);
            // Negative, infinite or NaN.
            if (raw < 0 || raw >= 0x7F800000) return null;
            // Largest distance first.
            bits[i] = 0x7F800000 - raw;
        }
        return order(bits);
    }

    /** From the smallest to the largest, unsigned. */
    private static int[] order(int[] bits) {
        int[] a = new int[SIZE], b = new int[SIZE], c = new int[SIZE];
        for (int key : bits) {
            a[key & MASK]++;
            b[key >>> BITS & MASK]++;
            c[key >>> 2 * BITS]++;
        }
        int[] order = pass(null, bits, a, 0);
        order = pass(order, bits, b, BITS);
        return pass(order, bits, c, 2 * BITS);
    }

    /** One radix sort pass, which keeps the order of ties. */
    private static int[] pass(int[] from, int[] bits, int[] count, int shift) {
        int n = bits.length;
        if (from != null && n > 0 && count[bits[0] >>> shift & MASK] == n) return from;
        for (int i = 0, sum = 0; i < SIZE; i++) {
            int here = count[i];
            count[i] = sum;
            sum += here;
        }
        int[] to = new int[n];
        for (int i = 0; i < n; i++) {
            int at = from == null ? i : from[i];
            to[count[bits[at] >>> shift & MASK]++] = at;
        }
        return to;
    }
}
