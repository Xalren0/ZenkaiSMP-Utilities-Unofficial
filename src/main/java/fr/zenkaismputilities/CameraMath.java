package fr.zenkaismputilities;

/** Calculs purs, sans Minecraft, pour pouvoir les tester. */
public final class CameraMath {
    private CameraMath() {}

    public static double tanHalf(double fovDegrees) {
        return Math.tan(Math.toRadians(fovDegrees) / 2.0);
    }

    /**
     * Décalage de la caméra le long de son axe "haut" pour que le centre du corps
     * apparaisse à screenPos (0 = milieu de l'écran, 1 = bord bas).
     * bodyUp / bodyForward : position du centre du corps (relative aux yeux) sur les axes caméra.
     */
    public static double verticalOffset(double screenPos, double distance, double fov,
                                        double bodyUp, double bodyForward) {
        double depth = Math.max(0.3, distance + bodyForward);
        return screenPos * depth * tanHalf(fov) + bodyUp;
    }

    /** Décalage latéral (vers la gauche) pour placer le personnage à sidePos (-1 = bord gauche, 1 = bord droit). */
    public static double sideOffset(double sidePos, double distance, double fov, double aspect, double bodyForward) {
        double depth = Math.max(0.3, distance + bodyForward);
        return sidePos * depth * tanHalf(fov) * aspect;
    }
}
