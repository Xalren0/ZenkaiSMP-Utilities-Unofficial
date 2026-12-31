package fr.zenkaismputilities.world;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Dragon Balls: server sentences about the summoning, distances and closest known place. Without Minecraft. */
public final class DragonLogic {
    private DragonLogic() {}

    public static final int EARTH = 0, NAMEK = 1, BLACK = 2;
    /** A home is only worth the trip when it really brings the player closer. */
    static final double WORTH = 150;

    /** Where a home of the player is. */
    public static final class Spot {
        String dim;
        int x, z;

        Spot() {}

        Spot(String dim, int x, int z) {
            this.dim = dim;
            this.x = x;
            this.z = z;
        }

        public boolean valid() {
            return dim != null && dim.length() <= 100;
        }
    }

    /** Rest of a dragon: its name, and the minutes before the next summoning. */
    record Rest(String dragon, int minutes) {}

    /** Always at the start of the line: a player who copies the sentence has their name in front. */
    private static final Pattern SUMMONED =
            Pattern.compile("^\\W*(\\w+)\\W+\\w{2,16} has summoned the Eternal Dragon\\..* in (\\d{1,4}) minutes?.*$"),
            RESTING = Pattern.compile("^\\W*(\\w+) was summoned moments ago and is still resting\\. Try again in (\\d{1,4}) minutes?.*$");

    static Rest read(String line) {
        String text = line.trim();
        for (Pattern pattern : new Pattern[]{SUMMONED, RESTING}) {
            Matcher found = pattern.matcher(text);
            if (found.matches()) return new Rest(found.group(1).toLowerCase(Locale.ROOT), Integer.parseInt(found.group(2)));
        }
        return null;
    }

    static boolean taken(String line) {
        return line.trim().startsWith("Someone else got to this Dragon Ball first");
    }

    static int set(String dim, boolean black) {
        return black ? BLACK : dim.contains("namek") ? NAMEK : EARTH;
    }

    static double far(double ax, double az, double bx, double bz) {
        return Math.sqrt((ax - bx) * (ax - bx) + (az - bz) * (az - bz));
    }

    /**
     * Home closest to the ball, or null when none brings the player close enough. now: current distance, infinite when the player is in
     * another world.
     */
    static String nearest(Map<String, Spot> homes, String dim, int x, int z, double now) {
        String best = null;
        double least = now - WORTH;
        for (Map.Entry<String, Spot> home : homes.entrySet()) {
            Spot spot = home.getValue();
            if (!spot.dim.equals(dim)) continue;
            double far = far(spot.x, spot.z, x, z);
            if (far < least) {
                least = far;
                best = home.getKey();
            }
        }
        return best;
    }

    /** "4:05", or "1 h 12" beyond an hour. */
    static String clock(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return s >= 3600 ? s / 3600 + " h " + String.format(Locale.ROOT, "%02d", s % 3600 / 60)
                : s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    static String metres(double far) {
        return far >= 10_000 ? String.format(Locale.ROOT, "%.1f km", far / 1000) : Math.round(far) + " m";
    }
}
