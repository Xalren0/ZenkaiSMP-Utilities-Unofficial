package fr.zenkaismputilities;

/**
 * Une fonction du mod appelée en boucle. Son erreur va dans latest.log au lieu de fermer le jeu, parfois en plein combat ;
 * si elle revient, cette fonction seule s'arrête jusqu'au prochain lancement.
 */
final class Guard {
    static final int MOST = 3;

    final String name;
    private final Runnable work, halt;
    private int failures;

    Guard(String name, Runnable work) {
        this(name, work, null);
    }

    /** halt : arrêt propre de ce qui est en cours (vente, cuisson...). La fonction reste alors utilisable, elle ne fait rien tant qu'on ne la relance pas. */
    Guard(String name, Runnable work, Runnable halt) {
        this.name = name;
        this.work = work;
        this.halt = halt;
    }

    /** Vrai une seule fois : la fonction vient d'être arrêtée pour de bon. */
    boolean run() {
        if (failures >= MOST && halt == null) return false;
        try {
            work.run();
            return false;
        } catch (RuntimeException | LinkageError e) {
            if (++failures <= MOST) ZenkaiSMPUtilities.LOGGER.error("Error in {}", name, e);
            if (halt == null) return failures == MOST;
        }
        try {
            halt.run();
        } catch (RuntimeException | LinkageError e) {
            if (failures <= MOST) ZenkaiSMPUtilities.LOGGER.error("{} did not stop cleanly", name, e);
        }
        return false;
    }
}
