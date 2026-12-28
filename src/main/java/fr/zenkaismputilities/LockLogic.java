package fr.zenkaismputilities;

/** Décisions pures du lock-on : un appui verrouille, un appui plus long déverrouille. */
final class LockLogic {
    /** TRY : durée d'essai après un appui qui n'a rien trouvé. BACK : cible perdue de vue. */
    static final long TRY = 1000, BACK = 1500;
    /** Écart accepté entre le viseur et le bord de la cible, en degrés. */
    static final double CONE = 15;

    enum Act { NONE, LOCK, UNLOCK }

    private boolean down, armed;
    private long pressedAt, tryUntil, hold;

    /** Appui réel, jamais la répétition du clavier. hold : durée qui déverrouille ; à 0, l'appui suffit. */
    void press(long now, boolean locked, long hold) {
        down = true;
        this.hold = hold;
        pressedAt = now;
        // L'appui qui verrouille ne déverrouille pas, même tenu longtemps.
        armed = locked;
        tryUntil = locked ? 0 : now + TRY;
    }

    Act tick(long now, boolean locked, boolean held) {
        // Sans appui long, une touche déjà relâchée compte quand même.
        if (!held && hold > 0) down = armed = false;
        if (!locked) {
            armed = false;
            return now < tryUntil ? Act.LOCK : Act.NONE;
        }
        tryUntil = 0;
        if (!armed || !down || now - pressedAt < hold) return Act.NONE;
        armed = false;
        return Act.UNLOCK;
    }

    void reset() {
        down = armed = false;
        tryUntil = 0;
    }

    /** Écart en degrés entre un regard et le bord d'une cible : négatif quand le viseur est dessus. */
    static double gap(double dot, double distance, double radius) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))) - Math.atan2(radius, distance));
    }
}
