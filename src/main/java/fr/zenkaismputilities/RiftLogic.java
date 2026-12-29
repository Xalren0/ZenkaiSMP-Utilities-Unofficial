package fr.zenkaismputilities;

/** Décisions pures, sans Minecraft : quand revenir aux timerifts, quand masquer l'écran et avec quelle barre. */
public final class RiftLogic {
    /** DELAY_MS est la valeur de base du délai : c'est la ligne à changer dans une prochaine version. */
    public static final long ARMED_MS = 120_000, DELAY_MS = 0, MAX_DELAY_MS = 5_000;
    /** Temps laissé après l'arrivée, et durée maximale si l'arrivée ne vient jamais. */
    public static final long SETTLE_MS = 600, TIMEOUT_MS = 6_000;
    /** Un chargement trop bref ressemblerait à un bug : durée minimale, puis fondu de sortie. */
    public static final long MIN_COVER_MS = 1_500, FADE_MS = 500;
    /** Fondu d'entrée : au départ de la timerift, ou plus court quand le spawn est déjà là. */
    public static final long LEAVE_MS = 400, SUDDEN_MS = 120;
    /** /exit automatique : attente maximale de l'arrivée au spawn, le serveur mettant quelques secondes. */
    public static final long EXIT_TIMEOUT_MS = 12_000;
    /** Arrivée au spawn pas vue après notre /exit : la warp est demandée quand même. Trop tôt, le /exit l'annulerait en arrivant. */
    public static final long EXIT_BLIND_MS = 7_000;
    /** Le serveur répond « Teleporting to warp » tout de suite : sans réponse, ou s'il annule, la demande est refaite. */
    public static final long ANSWER_MS = 4_000, AGAIN_MS = 500;
    public static final int MAX_TRIES = 3;
    /** Bouger annule la téléportation : on attend que le joueur soit resté immobile STAND_MS, pendant MOVING_MS au plus après une annulation. */
    public static final long STAND_MS = 400, MOVING_MS = 10_000;
    /** Première demande : au-delà, elle part même si le joueur bouge encore (chute, vol). */
    public static final long LAND_MS = 2_500;
    /** Le joueur retrouve ses touches après ce temps, quoi qu'il arrive. */
    public static final long LOCK_MS = 25_000;
    /** Une victoire aussi récente n'est pas oubliée si le joueur tombe à zéro en même temps que le boss. */
    public static final long FRESH_MS = 20_000;
    private static final long NEVER = -1_000_000_000L;

    private long armedAt = NEVER, fireAt = NEVER, coverUntil = NEVER;
    private long coverStart = NEVER, arrivedAt = NEVER, exitAt = NEVER;
    private long clearedAt = NEVER, exitedAt = NEVER, askedAt = NEVER, cancelledAt = NEVER;
    private long fadeIn = SUDDEN_MS;
    private int tries;
    private boolean waiting, exiting, counting;
    /** Vitesse de la barre : plus lente quand on attend aussi le /exit. */
    private double pace = 800.0;

    /**
     * Annonce exacte du serveur. Elle doit commencer la ligne : un message de joueur
     * commence par son grade et son pseudo, il ne peut donc pas la déclencher.
     */
    public static boolean isCleared(String line) {
        return ChatLogic.plain(line).trim().startsWith("[Rift] You cleared the Time Rift:");
    }

    /** Ouverture encore bonne à annoncer pendant ce temps, si le joueur était occupé. */
    public static final long CALL_MS = 10 * 60_000L;
    private static final java.util.regex.Pattern OPEN = java.util.regex.Pattern.compile("The Time Rift: ([^\u00bb]{1,40}?) is now OPEN! Head to /warp timerift.*");

    /** Nom de la timerift que le serveur annonce ouverte, ou null. La ligne entière est comparée : un joueur ne peut pas l'imiter. */
    public static String opened(String line) {
        var found = OPEN.matcher(ChatLogic.plain(line).trim());
        return found.matches() ? found.group(1) : null;
    }

    /** Ce que le serveur dit d'une téléportation. seconds : le décompte annoncé. */
    public enum Trip { COUNT, DONE, CANCELLED }
    public record Travel(Trip trip, int seconds) {}
    private static final java.util.regex.Pattern COUNT = java.util.regex.Pattern.compile("Teleporting to [^\u00bb]{1,60} in (\\d{1,2})s\\. Don't move\\.");

    /** Ligne exacte du serveur, ou null : celle d'un joueur commence par son grade ou son pseudo, et contient un \u00bb. */
    public static Travel travel(String line) {
        if (!line.contains("Telepor")) return null;
        String text = ChatLogic.plain(line).trim();
        if (text.startsWith("Teleport cancelled")) return new Travel(Trip.CANCELLED, 0);
        if (text.startsWith("Teleported to ") && text.indexOf('\u00bb') < 0) return new Travel(Trip.DONE, 0);
        var found = COUNT.matcher(text);
        return found.matches() ? new Travel(Trip.COUNT, Integer.parseInt(found.group(1))) : null;
    }

    public void cleared(long now) {
        armedAt = clearedAt = now;
        exitedAt = NEVER;
    }

    public boolean fresh(long now) {
        return now - clearedAt < FRESH_MS;
    }

    /** /exit envoyé, par le joueur ou par nous. Le nôtre ne sert plus ; après une victoire, le masque et l'arrêt commencent ici. */
    public void left(long now) {
        exitAt = NEVER;
        if (exiting && covering(now) || now - armedAt >= ARMED_MS) return;
        leave(now, TIMEOUT_MS);
    }

    private void leave(long now, long longest) {
        exiting = true;
        pace = 2_000.0;
        coverStart = now;
        fadeIn = LEAVE_MS;
        arrivedAt = NEVER;
        coverUntil = now + longest;
    }

    /** Réponse du serveur à notre demande. */
    public void answer(Travel travel, long now) {
        if (!waiting) return;
        switch (travel.trip()) {
            case COUNT -> {
                counting = true;
                coverUntil = Math.max(coverUntil, now + travel.seconds() * 1000L + 3_000);
            }
            case DONE -> arrived(now);
            case CANCELLED -> {
                counting = false;
                cancelledAt = now;
                askedAt = now + AGAIN_MS - ANSWER_MS;
            }
        }
    }

    /** Vrai quand la demande est à refaire : pas de réponse, ou annulée. stood : depuis combien de temps le joueur est immobile. */
    public boolean shouldRetry(long now, long stood) {
        if (!waiting || counting || now - askedAt < ANSWER_MS) return false;
        if (cancelledAt != NEVER && stood < STAND_MS) {
            // Il marche encore : une nouvelle demande serait annulée aussi. S'il continue, il a choisi d'aller ailleurs.
            if (now - cancelledAt > MOVING_MS) cancel();
            return false;
        }
        if (tries >= MAX_TRIES) {
            cancel();
            return false;
        }
        ask(now);
        return true;
    }

    /** Déplacé alors que le serveur n'a pas encore répondu : c'est l'arrivée au spawn, plus tardive que prévu. */
    public boolean unanswered() {
        return waiting && !counting;
    }

    public void askSoon(long now) {
        askedAt = now + AGAIN_MS - ANSWER_MS;
    }

    private void ask(long now) {
        waiting = true;
        counting = false;
        cancelledAt = NEVER;
        tries++;
        askedAt = now;
        coverUntil = now + TIMEOUT_MS;
    }

    /** Aucun mouvement du /exit jusqu'à l'arrivée : bouger annulerait la téléportation. */
    public boolean still(long now) {
        return arrivedAt == NEVER && covering(now) && now - coverStart < LOCK_MS;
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
        exitedAt = now;
        leave(now, EXIT_TIMEOUT_MS);
        return true;
    }

    /** Changement de monde ou grande téléportation : c'est le départ vers le spawn. */
    public void teleport(long now, long delay) {
        // Notre /exit n'est pas encore parti : le boss ou la timerift a déplacé le joueur, il est toujours dedans.
        if (exitAt != NEVER) return;
        if (now - armedAt < ARMED_MS) {
            armedAt = exitedAt = NEVER;
            tries = 0;
            fireAt = now + delay;
            // Après un /exit automatique le chargement continue, sans repartir de zéro.
            if (!(exiting && covering(now))) {
                coverStart = now;
                fadeIn = SUDDEN_MS;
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

    /** Opacité du masque : fondu d'entrée, plein pendant le trajet, puis fondu de sortie. */
    public double alpha(long now) {
        double part = Math.min((now - coverStart) / (double) fadeIn, covering(now) ? 1 : 1 - (now - coverUntil) / (double) FADE_MS);
        part = Math.max(0, Math.min(1, part));
        return part * part * (3 - 2 * part);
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
        clearedAt = exitedAt = cancelledAt = NEVER;
        exiting = false;
        waiting = false;
    }

    /** Vrai une seule fois, au moment d'envoyer la commande. stood : depuis combien de temps le joueur est immobile. */
    public boolean shouldFire(long now, boolean ready, long stood) {
        if (!ready) return false;
        boolean blind = exitedAt != NEVER && now - exitedAt > EXIT_BLIND_MS;
        if (blind) {
            armedAt = exitedAt = NEVER;
            exiting = false;
            tries = 0;
        } else if (fireAt == NEVER || now < fireAt || stood < STAND_MS && now - fireAt < LAND_MS) return false;
        fireAt = NEVER;
        ask(now);
        return true;
    }
}
