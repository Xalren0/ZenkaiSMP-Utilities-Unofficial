package fr.zenkaismputilities.session;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/** Pure decisions, without Minecraft: what was earned since the start, how fast, and how long before a goal. */
public final class SessionLogic {
    private SessionLogic() {}

    static final long HOUR = 3_600_000L, MINUTE = 60_000L;
    /** The rate follows the last minutes: an hour of rest does not hide a good farm. */
    static final long WINDOW = 15 * MINUTE, STEP = 10_000L;
    /** Zero for a moment when the lobby changes, and before the first answer of the server: a real zero lasts longer. */
    static final long BLINK = 10_000L;

    /** A value of the server (money, TP, mastery), followed through its ups and downs. */
    static final class Meter {
        private record Point(long at, double gained) {}

        private final Deque<Point> points = new ArrayDeque<>();
        private double last;
        private long zeroSince;
        private boolean known;
        double gained, spent;

        void read(double value, long now) {
            if (Double.isNaN(value) || value < 0) return;
            if (value == 0 && (!known || last > 0)) {
                if (zeroSince == 0) zeroSince = now;
                if (now - zeroSince < BLINK) return;
            }
            zeroSince = 0;
            if (known && value > last) gained += value - last;
            if (known && value < last) spent += last - value;
            known = true;
            last = value;
            if (points.isEmpty() || now - points.getLast().at >= STEP) points.addLast(new Point(now, gained));
            while (points.size() > 2 && now - points.getFirst().at > WINDOW) points.removeFirst();
        }

        boolean known() {
            return known;
        }

        double value() {
            return last;
        }

        /** Earned per hour at the current pace; 0 during the first minute, a single sale would announce billions. */
        double perHour(long now) {
            if (points.isEmpty()) return 0;
            Point first = points.getFirst();
            long time = now - first.at;
            return time < MINUTE ? 0 : (gained - first.gained) * HOUR / time;
        }

        /** Milliseconds before this value at the current pace, -1 when it does not move. */
        long before(double goal, long now) {
            double pace = perHour(now);
            return goal <= last || pace <= 0 ? -1 : (long) Math.min((goal - last) / pace * HOUR, 999 * (double) HOUR);
        }
    }

    /** Time rifts open on the hour. */
    static long nextHour(long now) {
        return now - Math.floorMod(now, HOUR) + HOUR;
    }

    /** "2h 05m", "4m 09s", "12s". */
    public static String time(long ms) {
        long seconds = Math.max(0, (ms + 999) / 1000), minutes = seconds / 60, hours = minutes / 60;
        if (hours > 0) return String.format(Locale.ROOT, "%dh %02dm", hours, minutes % 60);
        return minutes > 0 ? String.format(Locale.ROOT, "%dm %02ds", minutes, seconds % 60) : seconds + "s";
    }

    /** "950", "12.4K", "3.05M", "1.2B". */
    public static String amount(double value) {
        if (value < 1000) return value < 100 && value != Math.rint(value) ? String.format(Locale.ROOT, "%.1f", value)
                : "" + Math.round(value);
        String units = "KMBTQ";
        int unit = -1;
        while (value >= 999.5 && unit < units.length() - 1) {
            value /= 1000;
            unit++;
        }
        String text = String.format(Locale.ROOT, value < 9.995 ? "%.2f" : value < 99.95 ? "%.1f" : "%.0f", value);
        if (text.indexOf('.') >= 0) text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        return text + units.charAt(unit);
    }
}
