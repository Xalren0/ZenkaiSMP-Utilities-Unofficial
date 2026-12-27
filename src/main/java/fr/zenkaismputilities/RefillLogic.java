package fr.zenkaismputilities;

/** Quand et avec quoi remplir la main, sans rien du jeu. */
final class RefillLogic {
    private RefillLogic() {}

    /** Ticks pendant lesquels une main vidée vient encore de l'utilisation (réponse du serveur comprise), et entre deux échanges. */
    static final int USED = 20, APART = 10;

    /** Seulement si le joueur vient d'utiliser l'objet : jeté, vendu, rangé ou retiré par le serveur, la case reste vide. */
    static boolean finished(int now, int usedAt, int filledAt) {
        return now - usedAt <= USED && now - filledAt >= APART;
    }

    /**
     * Case qui remplace le stack fini, ou -1. Le plus gros stack de l'inventaire, et la barre 1-9 seulement en dernier :
     * le joueur a rangé ces cases lui-même.
     *
     * @param counts quantité du même objet dans chaque case, 0 à 8 pour la barre
     */
    static int source(int[] counts, int held) {
        int best = -1;
        for (int i = 9; i < counts.length; i++) if (counts[i] > 0 && (best < 0 || counts[i] > counts[best])) best = i;
        if (best >= 0) return best;
        for (int i = 0; i < Math.min(9, counts.length); i++) if (i != held && counts[i] > 0 && (best < 0 || counts[i] > counts[best])) best = i;
        return best;
    }
}
