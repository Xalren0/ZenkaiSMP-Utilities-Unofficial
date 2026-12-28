package fr.zenkaismputilities;

/** Décisions des objets jetés tout seuls, sans Minecraft. */
final class DropLogic {
    private DropLogic() {}

    static final int HOTBAR = 9, SLOTS = 36;
    /** Un stack toutes les 10 ticks ; au-delà de MOST par minute, l'objet est sans doute ramassé en boucle : pause. */
    static final int EVERY = 10, MOST = 45;
    static final long MINUTE = 60_000;

    /** Un stack que le joueur tient n'est jamais jeté, ni la barre 1-9 sans son accord. */
    static boolean allowed(int slot, int held, boolean bar) {
        return slot >= 0 && slot < SLOTS && slot != held && (bar || slot >= HOTBAR);
    }

    /** Dans l'inventaire du jeu, la barre 1-9 est rangée à partir de 36. */
    static int menuSlot(int slot) {
        return slot < HOTBAR ? SLOTS + slot : slot;
    }

    /** Heures des derniers stacks jetés, en boucle. */
    static final class Pace {
        private final long[] times = new long[MOST];
        private int next;

        boolean free(long now) {
            long oldest = times[next];
            return oldest == 0 || now - oldest >= MINUTE || now < oldest;
        }

        void add(long now) {
            times[next] = now;
            next = (next + 1) % MOST;
        }
    }
}
