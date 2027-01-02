package fr.zenkaismputilities.body;

import org.joml.Vector3f;

/** Places where a weapon is carried once put away, without Minecraft. In blocks, feet at 0; x: right of the character, z: its back. */
public final class WeaponPlace {
    private WeaponPlace() {}

    public static final int USUAL = 0, LEFT_SHOULDER = 1, RIGHT_SHOULDER = 2, UPRIGHT = 3, WAIST = 4, LEFT_HIP = 5, RIGHT_HIP = 6, HIDDEN = 7, COUNT = 8;
    /** Middle of the back, and surfaces of an armour: behind, and beside the hips. */
    private static final float MIDDLE = 1.05f, BEHIND = 0.2f, BESIDE = 0.31f;
    /** At the belt: part of the weapon that is in front of the hip. */
    private static final float FRONT = 0.28f;

    /**
     * at: where the middle of the weapon is. along: towards its tip. across: its heavy side, upwards, never into the legs. away: out of
     * the body.
     */
    public record Spot(Vector3f at, Vector3f along, Vector3f across, Vector3f away) {}

    public static int or(int place, int usual) {
        return place == USUAL ? usual : place;
    }

    /** Where a second weapon goes. */
    public static int other(int place) {
        return switch (place) {
            case LEFT_SHOULDER -> RIGHT_SHOULDER;
            case RIGHT_SHOULDER, UPRIGHT -> LEFT_SHOULDER;
            case LEFT_HIP -> RIGHT_HIP;
            case RIGHT_HIP -> LEFT_HIP;
            default -> UPRIGHT;
        };
    }

    /** Angle from which this place is seen in the page. */
    static float seen(int place) {
        return place == LEFT_HIP ? -60 : place == RIGHT_HIP ? 60 : place == HIDDEN ? 20 : 180;
    }

    /** headUp: an axe, whose head stays up or in front; a sword has its handle there. */
    public static Spot spot(int place, boolean headUp, float length) {
        Vector3f at = new Vector3f(0, MIDDLE, BEHIND), away = new Vector3f(0, 0, 1), down;
        switch (place) {
            case RIGHT_SHOULDER -> down = new Vector3f(-1, -1, 0);
            case UPRIGHT -> down = new Vector3f(0, -1, 0);
            case WAIST -> {
                down = new Vector3f(-1, -0.12f, 0);
                at.y = 0.84f;
            }
            case LEFT_HIP, RIGHT_HIP -> {
                int side = place == LEFT_HIP ? -1 : 1;
                down = new Vector3f(0, -0.35f, 1).normalize();
                away.set(side, 0, 0);
                at.set(side * BESIDE, 0.8f, 0).add(new Vector3f(down).mul(length * (0.5f - FRONT)));
            }
            default -> down = new Vector3f(1, -1, 0);
        }
        Vector3f along = down.normalize();
        if (headUp) along.negate();
        Vector3f across = new Vector3f(away).cross(along);
        if (across.y < -0.01f) across.negate();
        return new Spot(at, along, across, away);
    }
}
