package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Keeps the F5 view chosen by the player: only the F5 key (or free look) changes it. */
public final class ViewLock {
    private ViewLock() {}

    private static CameraType chosen;
    /** F5 was just pressed with the game camera: the resulting view is the player's choice. */
    private static boolean pressed;

    public static void pressed() {
        pressed = true;
    }

    /** With the game camera, the view is only kept when the player asked for it. */
    private static boolean locks(Settings s) {
        return s.camera.cameraModule ? s.camera.lockView : s.camera.gameViewLock;
    }

    public static void choose(CameraType type) {
        chosen = type;
        Settings.get().camera.lastView = type.name();
        Minecraft.getInstance().options.setCameraType(type);
    }

    /** End of tick: accept the player's choice or undo a forced change. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        boolean picked = pressed && !s.camera.cameraModule;
        pressed = false;
        if (mc.player == null || !s.camera.cameraModule && !s.camera.gameViewLock) {
            chosen = null;
            return;
        }
        if (chosen == null && locks(s) && s.camera.lastView != null) {
            // Back in game: restore the view used last time.
            for (CameraType type : CameraType.values()) {
                if (type.name().equals(s.camera.lastView)) {
                    // The front view does not exist with our camera: it becomes our camera.
                    choose(s.camera.cameraModule && type == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK : type);
                }
            }
        }
        if (chosen == null || !locks(s) || picked && !FreeLook.active()) {
            chosen = mc.options.getCameraType();
            s.camera.lastView = chosen.name();
        } else {
            restore();
        }
    }

    public static void restore() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        if (mc.player != null && chosen != null && locks(s)
                && mc.options.getCameraType() != chosen) {
            mc.options.setCameraType(chosen);
        }
    }
}
