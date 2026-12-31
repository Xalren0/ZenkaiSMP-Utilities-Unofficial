package fr.zenkaismputilities;

import java.util.Arrays;

/**
 * Sens d'une arme d'après sa forme, sans Minecraft. Une fois en main, les 46 skins du serveur ont tous leur manche à l'origine et leur
 * bout vers le haut (Y) : il reste à trouver leur plat, leur tranchant et leur épaisseur.
 */
final class WeaponFit {
    /** Au-delà, le poids est au bout : hache, faux, marteau. Ces armes se rangent la tête en haut. */
    private static final double HEAVY = 0.58;
    /** Part ignorée de chaque côté de l'épaisseur : une garde ou une corne ne décolle pas l'arme du dos. */
    private static final double EDGE = 0.04;

    /** along : du manche vers le bout ; across : vers le tranchant ; out : épaisseur. Repère direct. */
    final double[] along = {0, 1, 0}, across, out;
    /** Milieu de la longueur et de la largeur ; côté du dos pour l'épaisseur. */
    final double[] rest = new double[3];
    final double length, thick, heavy;
    final boolean headUp;

    /** points : x, y, z à la suite, la main à l'origine ; weights : la surface de chacun. */
    WeaponFit(double[] points, double[] weights) {
        double total = 0, mx = 0, my = 0, mz = 0, xx = 0, xz = 0, zz = 0;
        for (int n = 0; n < weights.length; n++) {
            total += weights[n];
            mx += points[n * 3] * weights[n];
            my += points[n * 3 + 1] * weights[n];
            mz += points[n * 3 + 2] * weights[n];
        }
        mx /= total;
        my /= total;
        mz /= total;
        for (int n = 0; n < weights.length; n++) {
            double x = points[n * 3] - mx, z = points[n * 3 + 2] - mz;
            xx += x * x * weights[n];
            xz += x * z * weights[n];
            zz += z * z * weights[n];
        }
        double[] tall = range(points, weights, along, 0);
        length = tall[1] - tall[0];
        heavy = (my - tall[0]) / Math.max(length, 1e-6);
        headUp = heavy > HEAVY;
        // Le plat de l'arme : la direction où elle est la plus large, vue par le bout.
        double angle = Math.atan2(2 * xz, xx - zz) / 2;
        double[] side = {Math.cos(angle), 0, Math.sin(angle)};
        // Le tranchant est du côté où l'arme s'écarte de sa poignée, dans la main.
        if (mx * side[0] + mz * side[2] < 0) side = new double[]{-side[0], 0, -side[2]};
        across = side;
        out = new double[]{side[2], 0, -side[0]};
        double[] wide = range(points, weights, across, 0), flat = range(points, weights, out, EDGE);
        thick = flat[1] - flat[0];
        for (int i = 0; i < 3; i++) rest[i] = along[i] * (tall[0] + tall[1]) / 2 + across[i] * (headUp ? 0 : (wide[0] + wide[1]) / 2) + out[i] * flat[0];
    }

    private static double[] range(double[] points, double[] weights, double[] axis, double cut) {
        double[][] all = new double[weights.length][];
        double total = 0;
        for (int n = 0; n < weights.length; n++) {
            all[n] = new double[]{points[n * 3] * axis[0] + points[n * 3 + 1] * axis[1] + points[n * 3 + 2] * axis[2], weights[n]};
            total += weights[n];
        }
        Arrays.sort(all, (a, b) -> Double.compare(a[0], b[0]));
        double low = all[0][0], high = all[all.length - 1][0], seen = 0;
        if (cut > 0) for (double[] point : all) {
            double before = seen;
            seen += point[1];
            if (before <= total * cut && seen > total * cut) low = point[0];
            if (before < total * (1 - cut) && seen >= total * (1 - cut)) high = point[0];
        }
        return new double[]{low, high};
    }
}
