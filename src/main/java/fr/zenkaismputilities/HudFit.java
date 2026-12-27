package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Décisions pures, sans Minecraft : replacer une interface réglée sur un écran dans un écran d'une autre taille.
 * Les éléments qui se touchent bougent ensemble. Un groupe près d'un bord ou du centre garde sa distance ; les autres gardent
 * leur place en proportion. Tout est réduit, juste assez, si des éléments se chevauchent alors que ce n'était pas le cas.
 */
final class HudFit {
    private HudFit() {}

    /** target pas null : élément laissé à sa place d'origine, il sert seulement d'obstacle. solid : compte dans les chevauchements. */
    record Box(String id, double x, double y, double w, double h, boolean solid, double[] target) {}

    /** Place voulue ; sideX et sideY : le côté à respecter si la taille change (0, 0.5 ou 1). */
    record Spot(double x, double y, double w, double h, double scale, double sideX, double sideY) {}

    private static final double TOUCH = 6, NEAR = 0.12;

    static Map<String, Spot> fit(List<Box> boxes, double w1, double h1, double w2, double h2) {
        List<List<Box>> groups = groups(boxes);
        double least = Math.min(1, Math.min(w2 / w1, h2 / h1));
        Map<String, Spot> best = null;
        int bad = Integer.MAX_VALUE;
        for (double s = 1; ; s = Math.max(least, s - 0.05)) {
            Map<String, Spot> spots = new HashMap<>();
            for (List<Box> group : groups) place(group, spots, s, w1, h1, w2, h2);
            int count = conflicts(boxes, spots, w1, h1, w2, h2);
            if (count < bad) {
                bad = count;
                best = spots;
            }
            if (count == 0 || s <= least) return best;
        }
    }

    private static List<List<Box>> groups(List<Box> boxes) {
        List<Box> left = new ArrayList<>(boxes);
        left.removeIf(box -> box.target != null);
        List<List<Box>> groups = new ArrayList<>();
        while (!left.isEmpty()) {
            List<Box> group = new ArrayList<>(List.of(left.remove(left.size() - 1)));
            for (int i = 0; i < group.size(); i++) {
                Box one = group.get(i);
                left.removeIf(two -> one.solid && two.solid && cross(one.x, one.y, one.w, one.h, two.x, two.y, two.w, two.h, -TOUCH) && group.add(two));
            }
            groups.add(group);
        }
        return groups;
    }

    /** Les deux zones se croisent de plus de margin sur les deux axes ; négatif : elles sont seulement proches. */
    private static boolean cross(double ax, double ay, double aw, double ah, double bx, double by, double bw, double bh, double margin) {
        return Math.min(ax + aw, bx + bw) - Math.max(ax, bx) > margin && Math.min(ay + ah, by + bh) - Math.max(ay, by) > margin;
    }

    private static void place(List<Box> group, Map<String, Spot> spots, double s, double w1, double h1, double w2, double h2) {
        double x1 = Double.MAX_VALUE, y1 = Double.MAX_VALUE, x2 = -Double.MAX_VALUE, y2 = -Double.MAX_VALUE;
        for (Box box : group) {
            x1 = Math.min(x1, box.x);
            y1 = Math.min(y1, box.y);
            x2 = Math.max(x2, box.x + box.w);
            y2 = Math.max(y2, box.y + box.h);
        }
        double[] h = axis(x1, x2, s, w1, w2), v = axis(y1, y2, s, h1, h2);
        for (Box box : group) {
            double w = box.w * s, t = box.h * s;
            spots.put(box.id, new Spot(inside(h[0] + (box.x - x1) * s, w, box.x, box.x + box.w, w1, w2),
                    inside(v[0] + (box.y - y1) * s, t, box.y, box.y + box.h, h1, h2), w, t, s, h[1], v[1]));
        }
    }

    /** Début du groupe sur le nouvel écran, et son côté. */
    private static double[] axis(double from, double to, double s, double old, double now) {
        double size = (to - from) * s, start = from, end = old - to, middle = (from + to) / 2 - old / 2;
        double near = Math.min(Math.abs(middle), Math.min(start, end)), at, side;
        if (near > old * NEAR) {
            at = (from + to) / 2 / old * now - size / 2;
            side = 0.5;
        } else if (Math.abs(middle) <= near) {
            at = now / 2 + middle * s - size / 2;
            side = 0.5;
        } else if (start <= end) {
            at = start * s;
            side = 0;
        } else {
            at = now - end * s - size;
            side = 1;
        }
        // Le groupe reste entier plutôt que d'être écrasé contre le bord.
        return new double[]{inside(at, size, from, to, old, now), side};
    }

    /** Garde la zone à l'écran, sauf ce qui dépassait déjà. */
    static double inside(double at, double size, double from, double to, double old, double now) {
        double low = Math.min(0, from), high = now - size + Math.max(0, to - old);
        return Math.max(low, Math.min(Math.max(low, high), at));
    }

    /** Chevauchements qui n'existaient pas, et éléments trop grands pour l'écran. */
    private static int conflicts(List<Box> boxes, Map<String, Spot> spots, double w1, double h1, double w2, double h2) {
        int count = 0;
        for (int i = 0; i < boxes.size(); i++) {
            Box a = boxes.get(i);
            double[] p = now(a, spots);
            if (a.target == null && (a.w <= w1 && p[2] > w2 + 0.01 || a.h <= h1 && p[3] > h2 + 0.01)) count++;
            for (int j = i + 1; a.solid && j < boxes.size(); j++) {
                Box b = boxes.get(j);
                if (!b.solid || a.target != null && b.target != null || cross(a.x, a.y, a.w, a.h, b.x, b.y, b.w, b.h, 1)) continue;
                double[] q = now(b, spots);
                if (cross(p[0], p[1], p[2], p[3], q[0], q[1], q[2], q[3], 1.5)) count++;
            }
        }
        return count;
    }

    private static double[] now(Box box, Map<String, Spot> spots) {
        if (box.target != null) return box.target;
        Spot spot = spots.get(box.id);
        return new double[]{spot.x, spot.y, spot.w, spot.h};
    }
}
