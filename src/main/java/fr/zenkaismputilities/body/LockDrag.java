package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Lock.Field;

/**
 * A lock follows the mouse, from wherever the head is seen: among the values a lock can have, those that bring the held point closest to
 * the mouse, and that change the rest the least. Without Minecraft.
 */
final class LockDrag {
    private LockDrag() {}

    static final int ROOT = 0, MIDDLE = 1, TIP = 2;

    /** Place on the screen of a point of the head (in its pixels): x, y, then how close to the viewer. */
    interface Eye {
        double[] see(double x, double y, double z);
    }

    /** Point held for this handle. */
    static double[] point(Lock lock, int half, int length, int handle) {
        double[][] path = Beard.path(lock, half, length);
        double at = handle / 2.0 * (path.length - 1);
        int i = Math.min(path.length - 2, (int) at);
        double[] out = new double[3];
        for (int c = 0; c < 3; c++) out[c] = path[i][c] + (path[i + 1][c] - path[i][c]) * (at - i);
        return out;
    }

    static double[] see(Eye eye, double[] point) {
        return eye.see(point[0], point[1], point[2]);
    }

    /** True when the side of the head where a lock is planted looks towards the viewer. */
    static boolean visible(Eye eye, double around) {
        double x = 0, z = 0;
        if (Math.abs(around) <= 4) z = -1;
        else x = around < 0 ? -1 : 1;
        return eye.see(x, 4, z)[2] > eye.see(0, 4, 0)[2];
    }

    private static double off(Eye eye, double[] point, double mx, double my) {
        double[] at = see(eye, point);
        return (at[0] - mx) * (at[0] - mx) + (at[1] - my) * (at[1] - my);
    }

    /** The same lock with this handle under the mouse. half: 1, or -1 for the copy on the other half of the face. */
    static Lock drag(Lock lock, int half, int length, int handle, Eye eye, double mx, double my) {
        return switch (handle) {
            case ROOT -> root(lock, half, length, eye, mx, my);
            case MIDDLE -> middle(lock, half, length, eye, mx, my);
            default -> tip(lock, half, length, eye, mx, my);
        };
    }

    private static Lock root(Lock lock, int half, int length, Eye eye, double mx, double my) {
        // A lock on both halves stays on its own one.
        boolean left = lock.both() && lock.around() < 0;
        double away = lock.away(), from = lock.both() && !left ? 0 : -8, to = left ? 0 : 8, low = Math.min(0, lock.get(Field.Y)), high = 8, step = 0.4;
        Lock best = lock;
        double least = Double.MAX_VALUE;
        for (int pass = 0; pass < 3; pass++, step /= 5) {
            double a0 = from, a1 = to, y0 = low, y1 = high;
            if (pass > 0) {
                a0 = Math.max(from, best.around() - step * 5);
                a1 = Math.min(to, best.around() + step * 5);
                y0 = Math.max(low, best.get(Field.Y) - step * 5);
                y1 = Math.min(high, best.get(Field.Y) + step * 5);
            }
            for (double a = a0; a <= a1 + 1e-9; a += step) {
                if (!visible(eye, a * half)) continue;
                for (double y = y0; y <= y1 + 1e-9; y += step) {
                    Lock next = lock.copy();
                    next.place(a, away);
                    next.set(Field.Y, y);
                    double cost = off(eye, point(next, half, length, ROOT), mx, my);
                    if (cost < least) {
                        least = cost;
                        best = next;
                    }
                }
            }
        }
        return best;
    }

    private static Lock tip(Lock lock, int half, int length, Eye eye, double mx, double my) {
        Search search = new Search(lock);
        for (Field way : new Field[]{Field.SIDE, Field.OUT}) for (int i = 0; i <= way.most(); i++) for (int k = 0; k <= Field.TALL.most(); k++) {
            Lock next = search.next(way, i, Field.TALL, k);
            search.keep(next, off(eye, point(next, half, length, TIP), mx, my));
        }
        return search.best;
    }

    /** The lock bends, and its end stays where it is. */
    private static Lock middle(Lock lock, int half, int length, Eye eye, double mx, double my) {
        Search search = new Search(lock);
        double[] end = point(lock, half, length, TIP);
        for (Field way : new Field[]{Field.SIDE, Field.OUT}) {
            Field bend = way == Field.SIDE ? Field.TURN : Field.CURL;
            for (int i = 0; i <= way.most(); i++) for (int k = 0; k <= bend.most(); k++) {
                Lock next = search.next(way, i, bend, k);
                double[] tip = point(next, half, length, TIP);
                double moved = 0;
                for (int c = 0; c < 3; c++) moved += (tip[c] - end[c]) * (tip[c] - end[c]);
                search.keep(next, off(eye, point(next, half, length, MIDDLE), mx, my) + moved * search.scale(eye) * 2);
            }
        }
        return search.best;
    }

    private static final class Search {
        private final Lock from;
        private Lock best;
        private double least = Double.MAX_VALUE, scale;
        private int changed;

        Search(Lock from) {
            this.from = best = from;
        }

        Lock next(Field a, int i, Field b, int k) {
            Lock next = from.copy();
            next.set(a, a.zero + i * a.step);
            next.set(b, b.zero + k * b.step);
            // Two ways to the same point: the one that changes the direction the least, in whole turns of 8 degrees.
            double turn = Math.abs(next.get(a) - from.get(a));
            changed = (int) Math.round(Math.min(turn, 360 - turn) / 8);
            return next;
        }

        void keep(Lock next, double cost) {
            cost += changed * 0.05;
            if (cost >= least) return;
            least = cost;
            best = next;
        }

        /** Square of the pixels of the screen for one of the head. */
        double scale(Eye eye) {
            if (scale == 0) {
                double[] a = eye.see(0, 0, 0), b = eye.see(0, 8, 0);
                scale = Math.max(1, ((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])) / 64);
            }
            return scale;
        }
    }
}
