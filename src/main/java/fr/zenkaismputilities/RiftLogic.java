package fr.zenkaismputilities;

/** Décisions pures, sans Minecraft : quand revenir aux timerifts, quand masquer l'écran et avec quelle barre. */
public final class RiftLogic {
    /** DELAY_MS est la valeur de base du délai : c'est la ligne à changer dans une prochaine version. */
    public static final long ARMED_MS = 120_000, DELAY_MS = 0, MAX_DELAY_MS = 5_000;
    /** Temps laissé après l'arrivée, et durée maximale si l'arrivée ne vient jamais. */
    public static final long SETTLE_MS = 450, TIMEOUT_MS = 6_000;
    /** Un chargement trop bref ressemblerait à un bug : durée minimale, puis fondu de sortie. */
    public static final long MIN_COVER_MS = 1_500, FADE_MS = 250;
    /** /exit automatique : attente maximale de l'arrivée au spawn, le serveur mettant quelques secondes. */
    public static final long EXIT_TIMEOUT_MS = 12_000;
    private static final long NEVER = -1_000_000_000L;

    private long armedAt = NEVER, fireAt = NEVER, coverUntil = NEVER;
    private long coverStart = NEVER, arrivedAt = NEVER, exitAt = NEVER;
    private boolean waiting, exiting;
    /** Vitesse de la barre : plus lente quand on attend aussi le /exit. */
    private double pace = 800.0;

    /**
     * Annonce exacte du serveur. Elle doit commencer la ligne : un message de joueur
     * commence par son grade et son pseudo, il ne peut donc pas la déclencher.
     */
    public static boolean isCleared(String line) {
        return ChatLogic.plain(line).trim().startsWith("[Rift] You cleared the Time Rift:");
    }

    public void cleared(long now) {
        armedAt = now;
    }

    /** Victoire avec /exit automatique : la commande partira après ce délai. */
    public void cleared(long now, long exitDelay) {
        cleared(now);
        exitAt = now + exitDelay;
    }

    /** Vrai une seule fois, au moment d'envoyer /exit ; le masque commence ici. */
    public boolean shouldExit(long now) {
        if (exitAt == NEVER || now < exitAt) return false;
        exitAt = NEVER;
        exiting = true;
        pace = 2_000.0;
        coverStart = now;
        arrivedAt = NEVER;
        coverUntil = now + EXIT_TIMEOUT_MS;
        return true;
    }

    /** Changement de monde ou grande téléportation : c'est le départ vers le spawn. */
    public void teleport(long now, long delay) {
        if (now - armedAt < ARMED_MS) {
            armedAt = NEVER;
            fireAt = now + delay;
            // Après un /exit automatique le chargement continue, sans repartir de zéro.
            if (!(exiting && covering(now))) {
                coverStart = now;
                pace = 800.0;
            }
            exiting = false;
            exitAt = NEVER;
            coverUntil = fireAt + TIMEOUT_MS;
            arrivedAt = NEVER;
            waiting = false;
        }
    }

    /** Vrai entre l'envoi de la commande et l'arrivée. */
    public boolean waiting(long now) {
        return waiting && now < coverUntil;
    }

    public void arrived(long now) {
        if (waiting(now)) {
            waiting = false;
            arrivedAt = now;
            coverUntil = Math.max(now + SETTLE_MS, coverStart + MIN_COVER_MS);
        }
    }

    /** Faut-il garder l'écran masqué ? */
    public boolean covering(long now) {
        return now < coverUntil;
    }

    /** Opacité du masque : pleine pendant le trajet, puis fondu. */
    public double alpha(long now) {
        if (covering(now)) return 1;
        return Math.max(0, 1 - (now - coverUntil) / (double) FADE_MS);
    }

    /** Remplissage de la barre : ralentit tant qu'on n'est pas arrivé, puis va au bout. */
    public double progress(long now) {
        if (arrivedAt == NEVER) return estimate(now);
        double from = estimate(arrivedAt);
        double span = Math.max(1, (coverUntil - arrivedAt) * 0.8);
        return from + (1 - from) * Math.min(1, (now - arrivedAt) / span);
    }

    private double estimate(long now) {
        return 0.92 * (1 - Math.exp(-Math.max(0, now - coverStart) / pace));
    }

    public void cancel() {
        armedAt = NEVER;
        fireAt = NEVER;
        coverUntil = NEVER;
        arrivedAt = NEVER;
        exitAt = NEVER;
        exiting = false;
        waiting = false;
    }

    /** Vrai une seule fois, au moment d'envoyer la commande. */
    public boolean shouldFire(long now, boolean ready) {
        if (fireAt == NEVER || now < fireAt || !ready) return false;
        fireAt = NEVER;
        waiting = true;
        coverUntil = now + TIMEOUT_MS;
        return true;
    }
}
