package fr.zenkaismputilities.emote;

/**
 * Elbow or knee, without anything from Minecraft: the limb is one straight box, its lower half turns around the middle and both halves
 * meet on a slanted plane, without a hole or an overlap. Distances in blocks, in the space of the model.
 */
final class BendLogic {
    /** More than this, the slanted plane would reach the shoulder or the hip. */
    private static final double MOST = Math.toRadians(125);

    private final float x, y, z, toX, toZ, sin, cos, half;

    /**
     * @param x,y,z     middle of the limb
     * @param ahead,side how much it bends, in degrees, towards the front of the body and towards its left
     */
    BendLogic(float x, float y, float z, float ahead, float side) {
        double turn = Math.toRadians(Math.hypot(ahead, side)), way = Math.atan2(side, ahead);
        turn = Math.min(turn, MOST);
        this.x = x;
        this.y = y;
        this.z = z;
        toX = (float) Math.sin(way);
        toZ = (float) -Math.cos(way);
        sin = (float) Math.sin(turn);
        cos = (float) Math.cos(turn);
        half = (float) Math.tan(turn / 2);
    }

    /** Height above the joint, before the bend. */
    float above(float height) {
        float h = height - y;
        return Math.abs(h) < 1e-4f ? 0 : h;
    }

    /** Moves a point of the upper half, which only follows the slanted plane, or of the lower one, which turns. */
    void bend(float[] points, int at, boolean lower) {
        float ox = points[at] - x, oz = points[at + 2] - z, h = above(points[at + 1]);
        float s = ox * toX + oz * toZ, plane = s * half;
        if (!lower) {
            points[at + 1] = y + (h == 0 ? plane : Math.max(h, plane));
            return;
        }
        h = h == 0 ? -plane : Math.min(h, -plane);
        float far = s * cos - h * sin - s;
        points[at] += far * toX;
        points[at + 1] = y + s * sin + h * cos;
        points[at + 2] += far * toZ;
    }

    /** Axis of the turn, which goes with {@link #angle}: for what is held in the hand, and for the light on the faces. */
    float axisX() {
        return -toZ;
    }

    float axisZ() {
        return toX;
    }

    /** Radians, around the axis. */
    float angle() {
        return (float) Math.atan2(sin, cos);
    }

    float x() {
        return x;
    }

    float y() {
        return y;
    }

    float z() {
        return z;
    }
}
