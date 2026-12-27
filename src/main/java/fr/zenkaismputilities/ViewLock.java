package fr.zenkaismputilities;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Garde la vue F5 choisie par le joueur : seul la touche F5 (ou la vue libre) la change. */
public final class ViewLock {
    private ViewLock() {}

    private static CameraType chosen;

    public static void choose(CameraType type) {
        chosen = type;
        Settings.get().lastView = type.name();
        Minecraft.getInstance().options.setCameraType(type);
    }

    /** Fin de tick : on valide le choix du joueur ou on annule un changement forcé. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        if (mc.player == null || !s.cameraModule) {
            chosen = null;
            return;
        }
        if (chosen == null && s.lockView && s.lastView != null) {
            // Retour en jeu : on reprend la vue de la dernière fois.
            for (CameraType type : CameraType.values()) {
                if (type.name().equals(s.lastView)) {
                    // La vue de face n'existe plus : elle devient notre caméra.
                    choose(type == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK : type);
                }
            }
        }
        if (chosen == null || !s.lockView) {
            chosen = mc.options.getCameraType();
            s.lastView = chosen.name();
        } else {
            restore();
        }
    }

    public static void restore() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        if (mc.player != null && chosen != null && s.cameraModule && s.lockView
                && mc.options.getCameraType() != chosen) {
            mc.options.setCameraType(chosen);
        }
    }
}
