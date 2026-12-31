package fr.zenkaismputilities.camera;

/** Pure computations, without Minecraft, so that they can be tested. */
public final class CameraMath {
    private CameraMath() {}

    public static double tanHalf(double fovDegrees) {
        return Math.tan(Math.toRadians(fovDegrees) / 2.0);
    }

    /**
     * Camera offset along its "up" axis so that the centre of the body appears at screenPos (0 = middle of the screen, 1 = bottom edge).
     * bodyUp / bodyForward: position of the body centre (relative to the eyes) on the camera axes.
     */
    public static double verticalOffset(double screenPos, double distance, double fov,
                                        double bodyUp, double bodyForward) {
        double depth = Math.max(0.3, distance + bodyForward);
        return screenPos * depth * tanHalf(fov) + bodyUp;
    }

    /** Sideways offset (to the left) that places the character at sidePos (-1 = left edge, 1 = right edge). */
    public static double sideOffset(double sidePos, double distance, double fov, double aspect, double bodyForward) {
        double depth = Math.max(0.3, distance + bodyForward);
        return sidePos * depth * tanHalf(fov) * aspect;
    }
}
