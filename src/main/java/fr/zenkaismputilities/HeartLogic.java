package fr.zenkaismputilities;

import java.util.List;

/** Le petit clin d'œil du cœur de la page À propos : son état et les temps de son animation. Sans Minecraft. */
final class HeartLogic {
    private HeartLogic() {}

    static final double SECONDS = 2.8;
    /** Pseudo de l'auteur, déjà écrit sur la page. */
    private static final String AUTHOR = "Off_";

    static boolean broken(List<String> ignored) {
        for (String name : ignored) if (AUTHOR.equalsIgnoreCase(name)) return true;
        return false;
    }

    private static double part(double p, double from, double to) {
        double t = Math.max(0, Math.min(1, (p - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    /** p va de 0, cœur vivant, à 1, cœur brisé. La fissure descend, les deux moitiés s'écartent, puis la couleur s'en va. */
    static double crack(double p) {
        return part(p, 0.05, 0.45);
    }

    static double split(double p) {
        return part(p, 0.42, 0.65);
    }

    static double fade(double p) {
        return part(p, 0.55, 1);
    }

    /** Rature des lignes : elles se gribouillent l'une après l'autre. */
    static double scribble(double p, int line, int lines) {
        double each = 0.6 / Math.max(1, lines);
        return part(p, 0.35 + line * each, 0.35 + line * each + 0.05 + each);
    }

    static int mix(int from, int to, double t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            out |= (int) Math.round(a + (b - a) * t) << shift;
        }
        return out;
    }
}
