package fr.zenkaismputilities.combat;

/** Decisions for a stat raised to the maximum (StatMax), without anything from the game. */
public final class StatLogic {
    private StatLogic() {}

    /** Largest amount asked at once: the last step of the menu of the server. */
    static final int MOST = 100_000;

    /** True when the + of a stat has something to do. */
    static boolean possible(int allowed, int pending, float points, int cost) {
        return allowed > 0 && (pending > 0 || points > 0 && points >= cost);
    }

    /** Cost of one point at this level. */
    interface Cost {
        int at(int level) throws ReflectiveOperationException;
    }

    /** Lots sent before the answer of the server to the first one. */
    static final int AHEAD = 40;

    /**
     * Amount to ask, the largest one the server can count. It gives as many points as the TP can pay, but it adds up the cost in an int:
     * with more TP than an int can hold, the whole lot must stay under that limit. The cost only goes up with the level, so the one at the
     * end of the lot is never too low. steps: only the steps of the multiplier of the menu.
     */
    static int step(double points, int level, boolean steps, Cost cost) throws ReflectiveOperationException {
        if (points < Integer.MAX_VALUE / 2d) return MOST;
        int step = MOST;
        if (steps || counts(step, level, cost)) {
            while (step > 1 && !counts(step, level, cost)) step /= 10;
            return step;
        }
        int low = 1;
        while (step - low > 1) {
            int middle = (low + step) / 2;
            if (counts(middle, level, cost)) low = middle;
            else step = middle;
        }
        return low;
    }

    private static boolean counts(int step, int level, Cost cost) throws ReflectiveOperationException {
        return (long) step * Math.max(1, cost.at(level + step)) < Integer.MAX_VALUE;
    }

    /** Step of the multiplier of the menu that looks the most like this amount, without going over it. */
    static int shown(int step) {
        int shown = 1;
        while (shown < MOST && shown * 10 <= step) shown *= 10;
        return shown;
    }

    /** From 0 to 1: the closer of the two ends, no TP left or a full stat. */
    static double progress(double startPoints, double points, int startRoom, int room) {
        double spent = startPoints <= 0 ? 0 : 1 - points / startPoints, filled = startRoom <= 0 ? 0 : 1 - room / (double) startRoom;
        return Math.max(0, Math.min(1, Math.max(spent, filled)));
    }

    /** Seconds left at the same pace, -1 as long as nothing serious can be said. */
    static int left(double progress, long elapsedMs) {
        return progress < 0.005 || elapsedMs < 1000 ? -1 : (int) Math.ceil(elapsedMs * (1 - progress) / progress / 1000);
    }

    /** True when one more lot can leave before the answers: room in the stat and TP left for it, and no earned points, given first. */
    static boolean ahead(int sent, int points, int room, double left, int cost, int pending) {
        return sent < AHEAD && pending <= 0 && points < room && left >= cost;
    }
}
