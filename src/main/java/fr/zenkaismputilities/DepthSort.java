package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.VertexSorting;

/** Tri des faces transparentes, de la plus loin à la plus proche. Même ordre que celui du jeu et d'Embeddium, égalités comprises. */
public final class DepthSort {
    private static final int BITS = 11, SIZE = 1 << BITS, MASK = SIZE - 1;

    private DepthSort() {}

    /** Le tri du jeu pour une distance donnée (ombres, menus), en plus rapide. Appel posé par CompatPlugin. */
    public static VertexSorting over(VertexSorting game, VertexSorting.DistanceFunction distance) {
        return points -> {
            int n = points.length;
            if (n < 256) return game.sort(points);
            int[] bits = new int[n];
            for (int i = 0; i < n; i++) {
                float key = distance.apply(points[i]);
                if (key != key) return game.sort(points);
                // Même ordre que Float.compare, de la plus grande clé à la plus petite.
                int raw = Float.floatToRawIntBits(key);
                bits[i] = raw < 0 ? raw : ~raw & 0x7FFFFFFF;
            }
            return order(bits);
        };
    }

    /** L'ordre des clés, ou null si l'une d'elles n'est pas une distance ordinaire : le tri d'origine s'en charge alors. */
    public static int[] far(float[] keys) {
        int n = keys.length;
        int[] bits = new int[n];
        for (int i = 0; i < n; i++) {
            int raw = Float.floatToRawIntBits(keys[i]);
            // Négatif, infini ou NaN.
            if (raw < 0 || raw >= 0x7F800000) return null;
            // Plus grande distance d'abord.
            bits[i] = 0x7F800000 - raw;
        }
        return order(bits);
    }

    /** Du plus petit au plus grand, sans signe. */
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

    /** Un passage de tri par base, qui garde l'ordre des égalités. */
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
