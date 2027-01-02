package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Lock.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Beards and moustaches: locks planted on the face, like the strands of the hair editor of DragonMineZ, which only lets them grow from the
 * skull. The ready-made ones are lists of the same locks as those of the players, who can start from them. Places are in pixels of the
 * head: y goes up from the neck, the face is at z = -4.
 */
final class Beard {
    private Beard() {}

    /** Numbers sent to the other players: a new one goes at the end. 0: none. 1: painted on the skin (stubble). OWN: made by the player. */
    static final int BEARDS = 12, MOUSTACHES = 8, STUBBLE = 1, OWN = 15;
    /** Numbers of one corner: place, image, normal, shade, then how much it moves and with which group of Sway. */
    static final int CORNER = 11;
    private static final float FACE = -4, EDGE = 3.95f;

    /** Writes the ready-made ones down as locks. */
    private static final class Styles {
        private final List<Lock> locks = new ArrayList<>();

        /** The same lock on both halves of the face. */
        void pair(double x, double y, double z, double side, double out, double curl, double wide, double deep, double tall, double end) {
            add(true, x, y, z, side, 0, out, curl, wide, deep, tall, end);
        }

        void lock(double x, double y, double z, double side, double out, double curl, double wide, double deep, double tall, double end) {
            add(false, x, y, z, side, 0, out, curl, wide, deep, tall, end);
        }

        /** A lock that turns on its way, on both halves of the face. */
        void bent(double x, double y, double z, double side, double turn, double out, double curl, double wide, double deep, double tall,
                double end) {
            add(true, x, y, z, side, turn, out, curl, wide, deep, tall, end);
        }

        private void add(boolean both, double x, double y, double z, double side, double turn, double out, double curl, double wide,
                double deep, double tall, double end) {
            locks.add(new Lock().set(Field.X, x).set(Field.Y, y).set(Field.Z, z).set(Field.SIDE, side).set(Field.TURN, turn)
                    .set(Field.OUT, out).set(Field.CURL, curl).set(Field.WIDE, wide).set(Field.DEEP, deep).set(Field.TALL, tall)
                    .set(Field.END, end).set(Field.BOTH, both ? 1 : 0));
        }
    }

    /** How much longer the locks are for this length of the beard. */
    private static double longer(int length) {
        return 0.4 + length / 7.0 * 0.6 + Math.max(0, length - 7) * 0.13;
    }

    private static int parts(double tall, double bend) {
        int parts = (int) Math.round(Math.max(tall / 1.4, bend / 15));
        return Math.max(tall < 1.2 ? 1 : 2, Math.min(6, parts));
    }

    /** Points of a lock from its root to its end, in pixels of the head, as it is drawn. half: 1, or -1 for the other half of the face. */
    static double[][] path(Lock lock, int half, int length) {
        double longer = longer(length), x = lock.get(Field.X) * half, y = lock.get(Field.Y), z = lock.get(Field.Z), tall = lock.get(Field.TALL),
                turn = lock.get(Field.TURN), curl = lock.get(Field.CURL);
        if (y < 0) y *= longer;
        int parts = parts(tall, Math.abs(turn) + Math.abs(curl));
        double[][] path = new double[parts + 1][];
        for (int i = 0; ; i++) {
            path[i] = new double[]{x, y, z};
            if (i == parts) return path;
            double t = parts == 1 ? 0.5 : i / (double) (parts - 1), s = Math.toRadians(lock.get(Field.SIDE) + turn * t),
                    o = Math.toRadians(lock.get(Field.OUT) + curl * t), step = tall * longer / parts;
            x += Math.sin(s) * Math.cos(o) * step * half;
            y -= Math.cos(s) * Math.cos(o) * step;
            z -= Math.sin(o) * step;
        }
    }

    /** Turns locks into faces. */
    private static final class Shape {
        private float[] out = new float[4096];
        private int size, boxes, group;
        /** Pixels between the skin and the box being made, and the way the lock goes. */
        private double before;
        private double[] way;
        private final double length, volume;
        private final boolean far;

        Shape(int length, int volume, boolean far) {
            this.length = longer(length);
            this.volume = 0.65 + volume / 7.0 * 0.35 + Math.max(0, volume - 7) * 0.05;
            this.far = far;
        }

        void grow(Lock lock) {
            grow(lock, 1);
            if (lock.both()) grow(lock, -1);
        }

        private void grow(Lock lock, int half) {
            double x = lock.get(Field.X) * half, y = lock.get(Field.Y), z = lock.get(Field.Z), side = lock.get(Field.SIDE) * half,
                    turn = lock.get(Field.TURN) * half, out = lock.get(Field.OUT), curl = lock.get(Field.CURL), end = lock.get(Field.END),
                    wide = lock.get(Field.WIDE) * volume, deep = lock.get(Field.DEEP) * volume, tall = lock.get(Field.TALL);
            // Hanging under the chin, like the knots of a braid: it follows the lock that holds it.
            before = 0;
            if (y < 0) {
                y *= length;
                before = 1.1 - y;
            }
            int face = Math.abs(x) > 3.7 && z > -3.8 ? x > 0 ? 1 : 2 : 0;
            group = face * Sway.PHASES + Math.floorMod(Math.round(x * 3 + z), Sway.PHASES);
            double bend = Math.abs(turn) + Math.abs(curl);
            int parts = parts(tall, bend);
            if (far) parts = Math.max(1, Math.min(3, (int) Math.round(bend / 30)));
            tall *= length;
            double step = tall / parts;
            for (int i = 0; i < parts; i++) {
                double t = parts == 1 ? 0.5 : i / (double) (parts - 1), s = Math.toRadians(side + turn * t),
                        o = Math.toRadians(out + curl * t), k = 1 + (end - 1) * t;
                // Along the lock, then across it.
                double[] down = {Math.sin(s) * Math.cos(o), -Math.cos(s) * Math.cos(o), -Math.sin(o)}, right = {Math.cos(s), Math.sin(s), 0},
                        front = cross(right, down);
                way = down;
                box(x, y, z, right, down, front, wide * k / 2, deep * k / 2, i == 0 ? 0 : -0.12, step, 0.8 + 0.2 * (i + 0.5) / parts,
                        i == 0, i == parts - 1);
                before += step;
                x += down[0] * step;
                y += down[1] * step;
                z += down[2] * step;
            }
        }

        private static double[] cross(double[] a, double[] b) {
            return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
        }

        private void box(double x, double y, double z, double[] r, double[] d, double[] f, double w, double h, double from, double to,
                double shade, boolean first, boolean last) {
            double[] o = {x, y, z};
            // Two faces at the same place would flicker: each lock is a hair thicker than the next.
            double thin = boxes++ % 7 * 0.006;
            w += thin;
            h += thin;
            side(o, r, d, f, w, h, from, to, shade);
            side(o, f, d, r, h, w, from, to, shade * 0.86);
            side(o, neg(f), d, neg(r), h, w, from, to, shade * 0.86);
            // What touches the skin, and the ends inside the lock, are never seen from afar.
            if (!far) side(o, neg(r), d, neg(f), w, h, from, to, shade * 0.72);
            if (last && !far) quad(o, r, f, d, w, h, to, shade * 0.7);
            if (first) quad(o, r, neg(f), neg(d), w, h, -from, shade * 0.95);
        }

        private static double[] neg(double[] a) {
            return new double[]{-a[0], -a[1], -a[2]};
        }

        /** Side facing n: w on each side of a, from one end to the other of d. */
        private void side(double[] o, double[] a, double[] d, double[] n, double w, double far, double from, double to, double shade) {
            double u = Math.floorMod(Math.round(o[0] * 7 + o[1] * 3), 16);
            corner(o, a, -w, d, from, n, far, u, 0, shade);
            corner(o, a, w, d, from, n, far, u + 2 * w, 0, shade);
            corner(o, a, w, d, to, n, far, u + 2 * w, to - from, shade);
            corner(o, a, -w, d, to, n, far, u, to - from, shade);
        }

        private void quad(double[] o, double[] a, double[] b, double[] n, double w, double h, double far, double shade) {
            corner(o, a, -w, b, -h, n, far, 0, 0, shade);
            corner(o, a, w, b, -h, n, far, 2 * w, 0, shade);
            corner(o, a, w, b, h, n, far, 2 * w, 2 * h, shade);
            corner(o, a, -w, b, h, n, far, 0, 2 * h, shade);
        }

        private void corner(double[] o, double[] a, double i, double[] b, double j, double[] n, double k, double u, double v, double shade) {
            if (size + CORNER > out.length) out = Arrays.copyOf(out, out.length * 2);
            for (int c = 0; c < 3; c++) out[size + c] = (float) ((o[c] + a[c] * i + b[c] * j + n[c] * k) / 16);
            out[size + 3] = (float) (u / 16);
            out[size + 4] = (float) (v / 16);
            for (int c = 0; c < 3; c++) out[size + 5 + c] = (float) n[c];
            out[size + 8] = (float) Math.min(1, shade);
            double along = before;
            for (int c = 0; c < 3; c++) along += (a[c] * i + b[c] * j + n[c] * k) * way[c];
            out[size + 9] = Sway.weight(along);
            out[size + 10] = group;
            size += CORNER;
        }
    }

    /**
     * Corners four by four, CORNER numbers each, in blocks from the neck. Empty for a smooth face. own: locks of the player, for OWN. far:
     * the same shape with far fewer faces, for a player seen from a distance.
     */
    static float[] shape(int beard, int moustache, List<Lock> own, int length, int volume, boolean far) {
        Shape shape = new Shape(length, volume, far);
        if (beard == OWN) own.forEach(shape::grow);
        if (beard != OWN || moustache != 0) {
            Styles styles = new Styles();
            beard(styles, beard);
            styles.locks.forEach(shape::grow);
            // The moustache keeps its length under a very long beard: it would hide the eyes.
            Shape above = new Shape(Math.min(length, 9), volume, far);
            above.out = shape.out;
            above.size = shape.size;
            above.boxes = shape.boxes;
            styles = new Styles();
            moustache(styles, moustache);
            styles.locks.forEach(above::grow);
            shape = above;
        }
        return Arrays.copyOf(shape.out, shape.size);
    }

    /** The locks of a ready-made beard and moustache, for the player to change. */
    static List<Lock> locks(int beard, int moustache) {
        Styles styles = new Styles();
        beard(styles, beard);
        moustache(styles, moustache);
        return styles.locks;
    }

    /** Locks along the jaw, from the ear to the chin. */
    private static void jaw(Styles s, double from, double to, double tall, double out, double curl, double deep) {
        for (int i = 0; i < 4; i++) {
            double z = from + (to - from) * i / 3.0, t = i / 3.0;
            s.pair(EDGE + 0.05, 2.9 - t * 1.0, z, 0, 0, curl * 0.3, 0.9, 2, 1.7 + tall * (0.3 + t * 0.6), 0.8);
        }
        for (int i = 0; i < 3; i++) s.pair(3.3 - i * 1.25, 1.55 - i * 0.16, FACE - 0.05, i == 0 ? 3 : 0, out, curl, 1.4, deep, 1.5 + tall * (0.75 + i * 0.16),
                0.72);
    }

    private static void sideburns(Styles s, double low) {
        for (int i = 0; i < 2; i++) s.pair(EDGE + 0.02, 5.6 - i * 0.2, -2.1 + i * 1.5, 0, 0, 0, 0.7, 1.6, 5.6 - low, 1);
    }

    private static void beard(Styles s, int beard) {
        switch (beard) {
            // Goatee.
            case 2 -> {
                s.lock(0, 1.15, FACE - 0.05, 0, 6, 8, 2.1, 0.9, 2.2, 0.66);
                s.pair(0.95, 1.1, FACE, -6, 5, 6, 1, 0.8, 1.7, 0.6);
            }
            // Around the mouth.
            case 3 -> {
                s.lock(0, 1.1, FACE - 0.05, 0, 6, 8, 2.3, 0.9, 2.1, 0.7);
                s.pair(1.35, 1.25, FACE, -4, 5, 5, 1.1, 0.8, 1.8, 0.66);
                s.pair(1.85, 2.75, FACE + 0.1, 0, 2, 2, 0.75, 0.75, 2.3, 1);
            }
            // Short and full.
            case 4 -> {
                sideburns(s, 2.6);
                jaw(s, -0.6, -3.4, 0.5, 5, 4, 1);
                s.lock(0, 1.1, FACE - 0.1, 0, 6, 6, 1.9, 1.1, 1.9, 0.8);
            }
            // Long and full.
            case 5 -> {
                sideburns(s, 2.6);
                jaw(s, -0.6, -3.4, 2.4, 12, -6, 1.3);
                s.lock(0, 1.15, FACE - 0.2, 0, 14, -8, 2, 1.5, 5, 0.6);
                s.pair(1, 1.1, FACE - 0.15, -3, 13, -7, 1.5, 1.4, 4.5, 0.55);
                s.pair(2.1, 1.2, FACE, -7, 11, -5, 1.4, 1.3, 3.7, 0.55);
            }
            // Old master: thin sides, a long white point.
            case 6 -> {
                for (int i = 0; i < 3; i++) s.pair(EDGE, 2.4 - i * 0.55, -1.5 - i * 0.9, 0, 0, 0, 0.5, 1.2, 1.5, 0.8);
                s.pair(2.9, 0.9, FACE + 0.1, -14, 6, 4, 1.4, 0.8, 1.8, 0.6);
                s.lock(0, 1.05, FACE - 0.15, 0, 12, -4, 2, 1.2, 7.4, 0.3);
                s.pair(1.05, 0.95, FACE - 0.1, -5, 12, -5, 1.5, 1.1, 6, 0.3);
                s.pair(1.95, 0.95, FACE, -10, 10, -4, 1.2, 1, 4, 0.35);
            }
            // Braid: full short beard, then knots.
            case 7 -> {
                sideburns(s, 2.6);
                jaw(s, -0.6, -3.4, 0.9, 8, 2, 1.1);
                s.lock(0, 1.1, FACE - 0.2, 0, 12, -6, 2.2, 1.5, 2.6, 0.85);
                double y = -1.1, z = FACE - 0.62;
                for (int i = 0; i < 4; i++) {
                    double k = 1.5 - i * 0.16, step = 1.05;
                    s.lock(0, y - i * 0.95, z - i * 0.1, i % 2 == 0 ? 16 : -16, 10, 0, k, 1.25 - i * 0.1, step, 0.75);
                }
                s.lock(0, y - 3.8, z - 0.4, 0, 8, 0, 0.6, 0.6, 1.2, 1.7);
            }
            // Mutton chops.
            case 8 -> {
                for (int i = 0; i < 3; i++) s.pair(EDGE + 0.1, 5.5 - i * 0.3, -0.4 - i * 1.2, 0, 0, 0, 1, 1.5, 3.9 + i * 0.3, 1.1);
                s.pair(3.45, 3, FACE - 0.02, 7, 7, 8, 1.3, 0.9, 2.9, 0.75);
                s.pair(2.45, 2.2, FACE, 4, 5, 8, 0.95, 0.7, 1.9, 0.6);
            }
            // Point.
            case 9 -> {
                sideburns(s, 2.9);
                jaw(s, -0.6, -3.4, 0.2, 6, 4, 0.9);
                s.lock(0, 1.15, FACE - 0.15, 0, 14, 22, 2.1, 1.3, 4.2, 0.28);
                s.pair(1.05, 1.1, FACE - 0.1, -12, 13, 18, 1.5, 1.1, 3.1, 0.3);
            }
            // Two points.
            case 10 -> {
                sideburns(s, 2.6);
                jaw(s, -0.6, -3.4, 0.6, 8, 2, 1);
                s.pair(0.85, 1.15, FACE - 0.15, 5, 13, -4, 1.6, 1.3, 4.6, 0.3);
                s.pair(1.75, 1.1, FACE - 0.05, 2, 10, -3, 1.3, 1.1, 3.6, 0.35);
            }
            // Wild: locks of a warrior, in every direction.
            case 11 -> {
                sideburns(s, 2.4);
                for (int i = 0; i < 4; i++) s.pair(EDGE + 0.1, 3 - i * 0.45, -0.3 - i * 0.95, 14 + i * 2, 0, 8, 1, 1.9, 2.5 + i * 0.35, 0.3);
                double[] tall = {3.9, 3.2, 3.5, 2.8};
                for (int i = 0; i < 4; i++) s.pair(0.35 + i * 1.02, 1.6 - i % 2 * 0.25, FACE - 0.1, 4 + i * 8, 18 - i * 2, 14, 1.5, 1.2, tall[i], 0.2);
            }
            default -> {}
        }
    }

    private static void moustache(Styles s, int moustache) {
        double y = 2.55, z = FACE - 0.1;
        switch (moustache) {
            // Thin.
            case 1 -> s.pair(0.15, y - 0.1, z, 82, 4, 0, 0.42, 0.5, 2, 0.5);
            // Thick.
            case 2 -> {
                s.pair(0.1, y, z, 74, 7, 0, 1.05, 0.9, 2.3, 0.7);
                s.pair(0.55, y, z - 0.05, 30, 7, 0, 0.9, 0.8, 1.15, 0.8);
            }
            // Handlebar.
            case 3 -> s.bent(0.1, y, z, 66, 92, 6, 0, 0.9, 0.85, 4, 0.35);
            // Wide and straight.
            case 4 -> {
                s.pair(0.1, y + 0.1, z, 60, 6, 0, 1.15, 0.8, 2.5, 0.55);
                s.pair(0.1, y - 0.35, z + 0.05, 66, 6, 0, 0.8, 0.7, 2.1, 0.6);
            }
            // Horseshoe.
            case 5 -> {
                s.pair(0.1, y, z, 78, 6, 0, 0.95, 0.8, 2.1, 0.95);
                s.pair(2.05, y + 0.15, z, 3, 4, 0, 0.95, 0.8, 3.7, 0.7);
            }
            // Two long falling points.
            case 6 -> {
                s.pair(0.1, y, z, 72, 8, 0, 0.7, 0.65, 1.7, 0.95);
                s.bent(1.6, y - 0.35, z - 0.15, 38, -34, 10, -6, 0.62, 0.6, 6.4, 0.25);
            }
            // Walrus.
            case 7 -> {
                for (int i = 0; i < 4; i++) s.pair(0.3 + i * 0.62, y + 0.15 - i * 0.05, z - 0.1 + i * 0.03, 6 + i * 11, 12, 4, 0.95, 0.9, 1.7 + i * 0.12, 0.55);
            }
            default -> {}
        }
    }
}
