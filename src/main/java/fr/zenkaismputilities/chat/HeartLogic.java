package fr.zenkaismputilities.chat;

import java.util.List;

/** The little wink of the heart on the About page: its state and the timing of its animation. Without Minecraft. */
public final class HeartLogic {
    private HeartLogic() {}

    static final double SECONDS = 2.8;
    /** Name of the author, already written on the page. */
    private static final String AUTHOR = "Off_";

    static boolean broken(List<String> ignored) {
        for (String name : ignored) if (AUTHOR.equalsIgnoreCase(name)) return true;
        return false;
    }

    private static double part(double p, double from, double to) {
        double t = Math.max(0, Math.min(1, (p - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    /** p goes from 0, living heart, to 1, broken heart. The crack goes down, the two halves part, then the colour fades. */
    static double crack(double p) {
        return part(p, 0.05, 0.45);
    }

    static double split(double p) {
        return part(p, 0.42, 0.65);
    }

    public static double fade(double p) {
        return part(p, 0.55, 1);
    }

    /** Scribbled lines: they are crossed out one after the other. */
    public static double scribble(double p, int line, int lines) {
        double each = 0.6 / Math.max(1, lines);
        return part(p, 0.35 + line * each, 0.35 + line * each + 0.05 + each);
    }

    public static int mix(int from, int to, double t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            out |= (int) Math.round(a + (b - a) * t) << shift;
        }
        return out;
    }
}
