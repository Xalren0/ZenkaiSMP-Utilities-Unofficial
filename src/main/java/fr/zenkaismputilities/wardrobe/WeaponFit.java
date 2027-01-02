package fr.zenkaismputilities.wardrobe;

import java.util.Arrays;

/**
 * Orientation of a weapon from its shape, without Minecraft. Once in hand, the 46 server skins all have their handle at the origin and
 * their tip upwards (Y): what remains is finding their flat, their edge and their thickness.
 */
final class WeaponFit {
    /** Beyond this, the weight is at the tip: axe, scythe, hammer. These weapons are stored head up. */
    private static final double HEAVY = 0.58;
    /** Share ignored on each side of the thickness: a guard or a horn does not lift the weapon off the back. */
    private static final double EDGE = 0.04;

    /** along: from the handle to the tip; across: towards the edge; out: thickness. Right-handed axes. */
    final double[] along = {0, 1, 0}, across, out;
    /** Middle of the length and width; back side for the thickness. */
    final double[] rest = new double[3];
    final double length, thick, heavy;
    /** What sticks out of the flat on each side, like a guard: inner face, then outer face. */
    final double inner, outer;
    final boolean headUp;

    /** points: x, y, z in a row, the hand at the origin; weights: the surface of each one. */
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
        // The flat of the weapon: the direction in which it is the widest, seen from the tip.
        double angle = Math.atan2(2 * xz, xx - zz) / 2;
        double[] side = {Math.cos(angle), 0, Math.sin(angle)};
        // The edge is on the side where the weapon moves away from its grip, in the hand.
        if (mx * side[0] + mz * side[2] < 0) side = new double[]{-side[0], 0, -side[2]};
        across = side;
        out = new double[]{side[2], 0, -side[0]};
        double[] wide = range(points, weights, across, 0), flat = range(points, weights, out, EDGE);
        thick = flat[1] - flat[0];
        double[] whole = range(points, weights, out, 0);
        inner = flat[0] - whole[0];
        outer = whole[1] - flat[1];
        for (int i = 0; i < 3; i++) rest[i] = along[i] * (tall[0] + tall[1]) / 2
                + across[i] * (headUp ? 0 : (wide[0] + wide[1]) / 2) + out[i] * flat[0];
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
