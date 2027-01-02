package fr.zenkaismputilities.item;

/** Pure decisions, without Minecraft: time played in a row, and when the next break is due. */
final class BreakLogic {
    static final long HOUR = 3_600_000L;
    /** Away for that long (menu, game closed by the sleep of the PC): that was the break, counting starts again. */
    static final long AWAY = 15 * 60_000L;

    private long played, seen, told;

    /** In a world. A lobby change is part of the game, and so is its loading. */
    void play(long now) {
        long gap = now - seen;
        if (seen == 0 || gap < 0 || gap > AWAY) played = told = 0;
        else played += gap;
        seen = now;
    }

    /** Whole hours to announce, 0 when nothing is due. It stays due until told. */
    double due(double every) {
        return played - told >= (long) (every * HOUR) ? played / (double) HOUR : 0;
    }

    void told() {
        told = played;
    }

    /** 2, 2.5, 4: to the nearest half. */
    static String hours(double hours) {
        double half = Math.round(hours * 2) / 2.0;
        return half == Math.rint(half) ? String.valueOf((long) half) : String.valueOf(half);
    }
}
