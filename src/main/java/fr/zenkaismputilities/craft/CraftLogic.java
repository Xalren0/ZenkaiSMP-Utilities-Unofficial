package fr.zenkaismputilities.craft;

/** Computations for saved recipes, without anything from the game. */
public final class CraftLogic {
    private CraftLogic() {}

    /**
     * Possible crafts.
     * @param have what the player has of each ingredient
     * @param per  grid slots taken by each ingredient
     */
    public static int crafts(int[] have, int[] per) {
        int least = per.length == 0 ? 0 : Integer.MAX_VALUE;
        for (int i = 0; i < per.length; i++) least = Math.min(least, have[i] / per[i]);
        return least;
    }

    /** Slots emptied by taking that many items, stack after stack. */
    public static int freed(int[] stacks, int taken) {
        int freed = 0;
        for (int stack : stacks) {
            if (taken < stack) break;
            taken -= stack;
            freed++;
        }
        return freed;
    }

    /** True when the result fits, with one more slot for each returned item (empty bucket...). */
    public static boolean fits(int free, int results, int room, int stack, int returned) {
        return (Math.max(0, results - room) + stack - 1) / stack + returned <= free;
    }

    /**
     * Items to place per slot when dragging over several slots, 0 when they must be placed one by one: never more than asked, to leave
     * nothing in the grid.
     */
    public static int share(int held, int slots, int need) {
        int each = slots == 0 ? 0 : held / slots;
        return each > need ? 0 : each;
    }
}
