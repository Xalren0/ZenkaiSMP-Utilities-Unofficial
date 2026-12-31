package fr.zenkaismputilities;

/** Décisions pures du lock-on : un appui verrouille, un autre passe à la cible suivante, un appui plus long déverrouille. */
final class LockLogic {
    /** TRY : durée d'essai après un appui qui n'a rien trouvé. BACK : cible perdue de vue. */
    static final long TRY = 1000, BACK = 1500;
    /** Écart accepté entre le viseur et le bord de la cible, en degrés. */
    static final double CONE = 15;

    enum Act { NONE, LOCK, UNLOCK, NEXT }

    private boolean down, armed, next;
    private long pressedAt, tryUntil, hold;

    /** Appui réel, jamais la répétition du clavier. hold : durée qui déverrouille ; à 0, l'appui suffit. next : relâché avant, il change de cible. */
    void press(long now, boolean locked, long hold, boolean next) {
        this.next = next && hold > 0;
        down = true;
        this.hold = hold;
        pressedAt = now;
        // L'appui qui verrouille ne déverrouille pas, même tenu longtemps.
        armed = locked;
        tryUntil = locked ? 0 : now + TRY;
    }

    Act tick(long now, boolean locked, boolean held) {
        // Sans appui long, une touche déjà relâchée compte quand même.
        if (!held && hold > 0) {
            boolean tapped = down && armed && next && locked && now - pressedAt < hold;
            down = armed = false;
            if (tapped) return Act.NEXT;
        }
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

    enum Seek { SAME, FORM, NEXT, STOP }

    /**
     * Que chercher quand un ennemi n'est plus verrouillé. gone : vaincu ou remplacé ; changing : il se transformait ; since : depuis combien de
     * temps. Encore là, on ne reprend que lui : fuir un ennemi ne doit pas en verrouiller un autre.
     */
    static Seek seek(boolean gone, boolean changing, long since) {
        if (!gone) return since < 10_000 ? Seek.SAME : Seek.STOP;
        if (changing && since < 2_000) return Seek.FORM;
        return since < 10_000 ? Seek.NEXT : Seek.STOP;
    }

    /** Ordre des cibles suivantes : la plus proche, et de préférence en face. angle : écart avec le regard, en degrés. */
    static double rank(double angle, double distance) {
        return (distance + 1) * (1 + Math.max(0, angle) / 45);
    }

    /** Durée du virage vers la cible, en secondes. Collé à elle, sa direction change d'un coup à chaque pas : le virage ralentit. */
    static double ease(double flat) {
        double near = Math.max(0, Math.min(1, (flat - 0.6) / 1.4));
        return 0.08 + 0.5 * (1 - near * near * (3 - 2 * near));
    }

    /** Un axe du regard qui part et s'arrête en douceur, à la même vitesse quel que soit le nombre d'images par seconde. */
    static final class Turn {
        private double speed;

        /** gap : degrés qui restent jusqu'à la cible. Retourne ceux à parcourir pendant dt secondes. */
        double step(double gap, double dt, double time) {
            if (dt <= 0) return 0;
            double pull = 2 / time, x = pull * dt, fade = 1 / (1 + x + 0.48 * x * x + 0.235 * x * x * x);
            double push = (speed - pull * gap) * dt;
            speed = (speed - pull * push) * fade;
            double moved = gap + (push - gap) * fade;
            // Jamais au-delà de la cible : la vue ne balance pas autour d'elle.
            if (gap >= 0 == moved > gap) {
                moved = gap;
                speed = 0;
            }
            return moved;
        }

        void stop() {
            speed = 0;
        }
    }

    /** Écart en degrés entre un regard et le bord d'une cible : négatif quand le viseur est dessus. */
    static double gap(double dot, double distance, double radius) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))) - Math.atan2(radius, distance));
    }
}
