package fr.zenkaismputilities;

/** Calculs des recettes enregistrées, sans rien du jeu. */
final class CraftLogic {
    private CraftLogic() {}

    /**
     * Fabrications possibles.
     *
     * @param have ce que le joueur a de chaque ingrédient
     * @param per  cases de la grille que chaque ingrédient occupe
     */
    static int crafts(int[] have, int[] per) {
        int least = per.length == 0 ? 0 : Integer.MAX_VALUE;
        for (int i = 0; i < per.length; i++) least = Math.min(least, have[i] / per[i]);
        return least;
    }

    /** Cases vidées en prenant tant d'objets, stack après stack. */
    static int freed(int[] stacks, int taken) {
        int freed = 0;
        for (int stack : stacks) {
            if (taken < stack) break;
            taken -= stack;
            freed++;
        }
        return freed;
    }

    /** Vrai si le résultat tient, avec une case de plus pour chaque objet rendu (seau vide...). */
    static boolean fits(int free, int results, int room, int stack, int returned) {
        return (Math.max(0, results - room) + stack - 1) / stack + returned <= free;
    }

    /**
     * Objets à poser par case en glissant sur plusieurs cases, 0 s'il faut les poser un par un : jamais plus que
     * demandé, pour ne rien laisser dans la grille.
     */
    static int share(int held, int slots, int need) {
        int each = slots == 0 ? 0 : held / slots;
        return each > need ? 0 : each;
    }
}
