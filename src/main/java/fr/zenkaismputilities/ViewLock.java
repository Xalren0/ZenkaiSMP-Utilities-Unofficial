package fr.zenkaismputilities;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Garde la vue F5 choisie par le joueur : seul la touche F5 (ou la vue libre) la change. */
public final class ViewLock {
    private ViewLock() {}

    private static CameraType chosen;
    /** F5 vient d'être appuyé avec la caméra du jeu : la vue qui en sort est le choix du joueur. */
    private static boolean pressed;

    static void pressed() {
        pressed = true;
    }

    /** Avec la caméra du jeu, la vue n'est gardée que si le joueur l'a demandé. */
    private static boolean locks(Settings s) {
        return s.cameraModule ? s.lockView : s.gameViewLock;
    }

    public static void choose(CameraType type) {
        chosen = type;
        Settings.get().lastView = type.name();
        Minecraft.getInstance().options.setCameraType(type);
    }

    /** Fin de tick : on valide le choix du joueur ou on annule un changement forcé. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        boolean picked = pressed && !s.cameraModule;
        pressed = false;
        if (mc.player == null || !s.cameraModule && !s.gameViewLock) {
            chosen = null;
            return;
        }
        if (chosen == null && locks(s) && s.lastView != null) {
            // Retour en jeu : on reprend la vue de la dernière fois.
            for (CameraType type : CameraType.values()) {
                if (type.name().equals(s.lastView)) {
                    // La vue de face n'existe pas avec notre caméra : elle devient notre caméra.
                    choose(s.cameraModule && type == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK : type);
                }
            }
        }
        if (chosen == null || !locks(s) || picked && !FreeLook.active()) {
            chosen = mc.options.getCameraType();
            s.lastView = chosen.name();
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
