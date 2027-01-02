package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;

/** Mod camera, its three modes and the zoom. */
public final class CameraSettings extends Section {
    public static final double MIN_DISTANCE = 0.8, MAX_DISTANCE = 60.0;

    public static final class Profile {
        public double distance, screenPos, fov, smoothing, side;

        public Profile() {}

        Profile(double distance, double screenPos, double fov, double smoothing) {
            this.distance = distance;
            this.screenPos = screenPos;
            this.fov = fov;
            this.smoothing = smoothing;
        }
    }

    @Kept
    public String lastView;
    /** Main switch: false leaves the game camera and F5 untouched. */
    public boolean cameraModule = true;
    public boolean enabled = true;
    public boolean alignBody = true;
    public boolean lockView = true;
    /** Mod camera off: still keep the chosen F5 view, and free look. */
    public boolean gameViewLock = false, gameFreeView = false;
    public boolean zoomNeedsCtrl = true;
    public boolean invertZoom;
    public boolean zoomLocked;
    public boolean freeViewToggle = true;
    public double zoomStep = 0.15;
    /** Zoom key + wheel: goes smoothly from first person to the mod camera, and back. */
    public boolean zoomFromFirst = true;
    /** Without shaking: neither walking bob, nor shaking from hits and attacks. Works without the mod camera too. */
    public boolean steadyCamera;
    /** Third person: sounds heard from the player, not from the camera (Hearing). */
    public boolean hearFromHead;
    /** Shake-free fights: hits, attacks, explosions, and a lock-on view that turns smoothly (LockView). Walking does not change. */
    public boolean smoothFights = true;
    /** Strength of the OptiFine-like zoom. */
    public double zoomPower = 4;
    public int mode = 0;
    public Profile[] profiles = defaults();

    @Override
    public void sanitize() {
        if (profiles == null || profiles.length != 3) profiles = defaults();
        for (int i = 0; i < 3; i++) if (profiles[i] == null) profiles[i] = defaults()[i];
        // Same bounds as the sliders of the menus.
        for (Profile p : profiles) {
            p.distance = clamp(p.distance, MIN_DISTANCE, MAX_DISTANCE);
            p.screenPos = clamp(p.screenPos, 0, 0.9);
            p.side = clamp(p.side, -0.6, 0.6);
            p.fov = clamp(p.fov, 30, 110);
            p.smoothing = clamp(p.smoothing, 2, 30);
        }
        mode = Math.floorMod(mode, 3);
        zoomStep = clamp(zoomStep, 0.05, 0.4);
        zoomPower = clamp(zoomPower, Zoom.MIN, Zoom.MAX);
    }

    private static Profile[] defaults() {
        return new Profile[]{
                new Profile(5.5, 0.62, 65, 5),
                new Profile(8.0, 0.55, 85, 18),
                new Profile(6.0, 0.62, 70, 12)
        };
    }

    public Profile profile() {
        return profiles[mode];
    }

    public void resetCurrent() {
        profiles[mode] = defaults()[mode];
    }

    /** Camera distance after a few wheel notches, within the limits. */
    public double zoomed(double distance, double steps) {
        return clamp(distance * Math.pow(1.0 - zoomStep, steps), MIN_DISTANCE, MAX_DISTANCE);
    }
}
