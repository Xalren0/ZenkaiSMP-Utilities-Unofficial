package fr.zenkaismputilities;

/** Décisions pures, sans Minecraft : quelle technique le geste de la souris a visée. */
final class SpellLogic {
    private SpellLogic() {}

    /** Longueur du geste, en déplacement de souris du jeu (sensibilité comprise). */
    static final int MIN_FLICK = 15, MAX_FLICK = 240;
    /** Pointeur immobile sur une part : le choix est fait, la souris revient à la caméra. */
    static final int REST_MS = 160;
    /** La main continue un peu après le geste : la caméra ne doit pas partir avec elle. */
    static final int AFTER_MS = 90;
    /** Une technique encore en cours peut finir avant la suivante ; au-delà, le geste est oublié. */
    static final int WAIT_MS = 800;
    /** Lectures de la touche par DragonMineZ avant de pouvoir la relâcher : un geste très bref reste un vrai appui. */
    static final int POLLS = 2;

    /** Part visée, la première en haut puis dans le sens des aiguilles d'une montre ; -1 sans direction. */
    static int pick(double x, double y, int count) {
        if (count < 1 || x == 0 && y == 0) return -1;
        return Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(y, x)) + 90) * count / 360), count);
    }

    static boolean far(double x, double y, double flick) {
        return x * x + y * y >= flick * flick;
    }

    /** Ce que la touche fictive répond à DragonMineZ. */
    static boolean down(int polls, boolean held) {
        return held || polls < POLLS;
    }

    /** Numéro d'emplacement (0 à 7) d'une touche de DragonMineZ, ou -1. */
    static int slot(String key) {
        String start = "key.dragonminez.technique_slot_";
        if (!key.startsWith(start) || key.length() != start.length() + 1) return -1;
        int slot = key.charAt(start.length()) - '1';
        return slot < 0 || slot > 7 ? -1 : slot;
    }
}
