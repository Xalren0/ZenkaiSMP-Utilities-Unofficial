package fr.zenkaismputilities.item;

/** When and with what to refill the hand, without anything from the game. */
final class RefillLogic {
    private RefillLogic() {}

    /** Ticks during which an emptied hand still comes from use (server answer included), and between two swaps. */
    static final int USED = 20, APART = 10;

    /** Only when the player has just used the item: thrown, sold, stored or removed by the server, the slot stays empty. */
    static boolean finished(int now, int usedAt, int filledAt) {
        return now - usedAt <= USED && now - filledAt >= APART;
    }

    /**
     * Slot that replaces the finished stack, or -1. The largest stack of the inventory, and the hotbar only as a last resort: the player
     * arranged those slots themselves.
     * @param counts quantity of the same item in each slot, 0 to 8 for the hotbar
     */
    static int source(int[] counts, int held) {
        int best = -1;
        for (int i = 9; i < counts.length; i++) if (counts[i] > 0 && (best < 0 || counts[i] > counts[best])) best = i;
        if (best >= 0) return best;
        for (int i = 0; i < Math.min(9, counts.length); i++)
            if (i != held && counts[i] > 0 && (best < 0 || counts[i] > counts[best])) best = i;
        return best;
    }
}
