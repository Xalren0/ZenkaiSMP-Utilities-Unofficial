package fr.zenkaismputilities;

import java.util.Locale;

/** Décisions de la mise en blocs (9 objets pour 1 bloc), sans rien du jeu. */
final class BlockLogic {
    private BlockLogic() {}

    /** Objets pour un bloc, et cases de l'inventaire qui déclenchent la mise en blocs automatique au-delà. */
    static final int COST = 9, SLOTS = 2;

    /** Cases libérées en mettant tout un objet en blocs ; 0 ou moins : inutile. */
    static int freed(int count, int slots, int stack, int blockRoom) {
        int blocks = count / COST;
        if (blocks == 0) return 0;
        int kept = (count % COST + stack - 1) / stack, added = (Math.max(0, blocks - blockRoom) + stack - 1) / stack;
        return slots - kept - added;
    }

    /**
     * Vrai si tout tient dans l'inventaire une fois les blocs pris et la grille rendue. Sinon le serveur jetterait le reste au sol.
     *
     * @param free      cases vides
     * @param blocks    blocs pris
     * @param blockRoom place dans les stacks de ce bloc déjà là
     * @param back      objets qui resteront dans la grille
     * @param backRoom  place dans les stacks de cet objet
     */
    static boolean fits(int free, int blocks, int blockRoom, int back, int backRoom, int stack) {
        int forBlocks = (Math.max(0, blocks - blockRoom) + stack - 1) / stack, forBack = (Math.max(0, back - backRoom) + stack - 1) / stack;
        return forBlocks + forBack <= free;
    }

    /** Ligne du serveur qui peut expliquer un refus de /craft. */
    static boolean about(String line) {
        String text = line.toLowerCase(Locale.ROOT);
        return text.contains("/craft") || text.contains("permission") || text.contains("unknown command");
    }
}
