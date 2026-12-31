package fr.zenkaismputilities;

import java.util.Arrays;

/** Parties du corps cachées, sans rien de Minecraft : valeur envoyée aux autres joueurs du mod, et coupe d'une face. */
final class LimbLogic {
    private LimbLogic() {}

    static final int RIGHT_ARM = 0, LEFT_ARM = 1, RIGHT_LEG = 2, LEFT_LEG = 3, COUNT = 4;
    /** Pour un bras : rien de caché, l'avant-bras, tout. Pareil pour une jambe. */
    static final int SHOWN = 0, HALF = 1, WHOLE = 2;
    private static final int[] POWER = {1, 3, 9, 27};
    static final int VALUES = 81;

    static int limb(String bone) {
        return switch (bone) {
            case "right_arm" -> RIGHT_ARM;
            case "left_arm" -> LEFT_ARM;
            case "right_leg" -> RIGHT_LEG;
            case "left_leg" -> LEFT_LEG;
            default -> -1;
        };
    }

    static int with(int value, int limb, int level) {
        return value + (level - level(value, limb)) * POWER[limb];
    }

    static int level(int value, int limb) {
        return value / POWER[limb] % 3;
    }

    /** Sommet : x, y, z, u, v. */
    static final int SIZE = 5;

    /**
     * Garde d'une face de quatre sommets ce qui est au-dessus de la coupe. above : hauteur de chaque sommet par rapport à elle.
     * Rend zéro, une ou deux faces de quatre sommets.
     */
    static float[] clip(float[] points, int from, float[] above) {
        float[] kept = new float[SIZE * 6];
        int n = 0;
        for (int i = 0; i < 4; i++) {
            int next = i + 1 & 3;
            float a = above[i], b = above[next];
            if (a >= 0) System.arraycopy(points, from + i * SIZE, kept, n++ * SIZE, SIZE);
            if (a > 0 && b < 0 || a < 0 && b > 0) {
                float t = a / (a - b);
                for (int k = 0; k < SIZE; k++) {
                    float p = points[from + i * SIZE + k], q = points[from + next * SIZE + k];
                    kept[n * SIZE + k] = p + (q - p) * t;
                }
                n++;
            }
        }
        boolean flat = true;
        for (float h : above) flat &= h <= 0;
        if (n < 3 || flat) return new float[0];
        // Trois sommets : le dernier compte deux fois. Cinq : une deuxième face pour le coin.
        int[] order = n == 3 ? new int[]{0, 1, 2, 2} : n == 4 ? new int[]{0, 1, 2, 3} : new int[]{0, 1, 2, 3, 0, 3, 4, 4};
        float[] out = new float[order.length * SIZE];
        for (int i = 0; i < order.length; i++) System.arraycopy(kept, order[i] * SIZE, out, i * SIZE, SIZE);
        return out;
    }

    /** Hauteur d'une boîte de modèle après la coupe : {haut, hauteur, marge}, avec la même image à la même échelle. Null : rien ne reste. */
    static float[] shorten(float y, float height, float grow, float cut) {
        float top = y - grow, full = height + 2 * grow;
        if (cut <= top) return null;
        if (cut >= top + full) return new float[]{y, height, grow};
        float left = cut - top, rows = left * height / full, margin = (left - rows) / 2;
        return new float[]{top + margin, rows, margin};
    }

    static int check(int value) {
        return value * 37 + 11 & 0xFF;
    }

    static boolean valid(int value) {
        return value >= 0 && value < VALUES;
    }

    static float middle(float[] heights) {
        float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
        for (float h : heights) {
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        return (low + high) / 2;
    }

    static int[] levels(int value) {
        int[] all = new int[COUNT];
        Arrays.setAll(all, i -> level(value, i));
        return all;
    }
}
