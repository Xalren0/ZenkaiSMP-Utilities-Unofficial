package fr.zenkaismputilities;

/**
 * Vision nocturne (/nv) perdue à une téléportation : le serveur la croit encore allumée. La commande est refaite, une fois si elle
 * suffit, deux fois sinon (éteindre puis rallumer). Jamais tant que l'effet est là, donc jamais pour l'éteindre.
 */
final class NightLogic {
    /** L'effet doit dater de moins de RECENT_MS au départ ; on laisse CALM_MS au serveur pour le renvoyer, et REPLY_MS à sa réponse. */
    static final long RECENT_MS = 3_000, CALM_MS = 1_500, REPLY_MS = 1_500, WATCH_MS = 6_000;
    /** Après deux échecs de suite, plus rien n'est envoyé jusqu'au prochain /nv du joueur. */
    static final int GIVE_UP = 2;
    private static final long NEVER = -1_000_000_000L;

    private long seen = NEVER, moved = NEVER, sentAt = NEVER;
    private int sent, fails;

    /** Téléportation, changement de monde ou de lobby. */
    void moved(long now) {
        if (moved == NEVER && now - seen > RECENT_MS) return;
        moved = now;
        sent = 0;
    }

    /** Le joueur a écrit /nv lui-même : c'est lui qui décide. */
    void typed() {
        moved = seen = NEVER;
        sent = fails = 0;
    }

    /** Vrai quand /nv doit partir maintenant. on : l'effet est là ; free : une commande automatique est permise. */
    boolean ask(long now, boolean on, boolean free) {
        if (on) {
            seen = now;
            if (sent > 0) {
                moved = NEVER;
                sent = fails = 0;
            } else if (now - moved > WATCH_MS) moved = NEVER;
            return false;
        }
        if (moved == NEVER || !free || fails >= GIVE_UP || now - moved < CALM_MS || sent > 0 && now - sentAt < REPLY_MS) return false;
        if (sent == 2) {
            fails++;
            sent = 0;
            moved = NEVER;
            return false;
        }
        sent++;
        sentAt = now;
        return true;
    }
}
