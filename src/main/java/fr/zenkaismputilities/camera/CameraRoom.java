package fr.zenkaismputilities.camera;

/**
 * Share of the camera distance left free by the blocks, without a pump effect, and without Minecraft so that it can be tested. A camera
 * grazing the ground in a fight touches it several times per second: pulled in at once and let out at once, it zoomed in and out.
 * In a fight it comes in at once (never through a wall), waits until nothing touches it any more, then backs away gently. If it touches
 * again right after, it waits longer the next time. Out of a fight it never waits: in a doorway or a corridor, the view stayed stuck
 * against the character.
 */
public final class CameraRoom {
    /** Seconds without contact before backing away: the first time, then at most when it keeps touching. */
    static final double HOLD = 0.4, LONGEST = 2;
    /** Seconds without contact after which the first wait applies again. */
    private static final double FORGET = 5;
    /** Difference still counted as a contact. */
    private static final double MARGIN = 0.03;
    /** Speed of the way back, reached little by little so that it does not start with a jerk. */
    private static final double RATE = 4, GAIN = 8;

    /** Out of a fight: back in about a tenth of a second, just enough not to jump. */
    private static final double QUICK = 20;
    /** Distance in blocks under which the character fills the screen: even in a fight, the camera does not stay there. */
    private static final double NEAR = 2;

    private double room = 1, hold = HOLD, calm, rate;

    public void reset() {
        room = 1;
        hold = HOLD;
        calm = rate = 0;
    }

    /** Out of a fight: in at once, and out as soon as the blocks allow it. */
    public double quick(double free, double dt) {
        hold = HOLD;
        calm = rate = 0;
        return room = free <= room ? free : room + (free - room) * (1 - Math.exp(-QUICK * dt));
    }

    /** In a fight. free: share of the distance without any block, from 0 to 1. length: that distance. dt: seconds since the last frame. */
    public double next(double free, double length, double dt) {
        if (free > room && room * length < NEAR) return quick(free, dt);
        if (free < room || free < 1 && free < room + MARGIN) {
            room = Math.min(room, free);
            if (rate > 0) hold = Math.min(LONGEST, hold * 2.5);
            calm = rate = 0;
            return room;
        }
        calm += dt;
        if (calm > FORGET) hold = HOLD;
        if (calm > hold) {
            rate = Math.min(RATE, rate + GAIN * dt);
            room += (free - room) * (1 - Math.exp(-rate * dt));
        }
        return room;
    }

    /** Without the smoothing: the camera follows the blocks exactly. */
    public double at(double free) {
        reset();
        return room = free;
    }
}
