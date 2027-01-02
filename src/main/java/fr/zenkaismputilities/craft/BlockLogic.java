package fr.zenkaismputilities.craft;

import java.util.Locale;

/** Decisions for packing into blocks (9 or 4 items for 1 block), without anything from the game. */
public final class BlockLogic {
    private BlockLogic() {}

    /** Items for a block, for a 2x2 block, and inventory slots beyond which automatic packing starts. */
    static final int COST = 9, SMALL = 4, SLOTS = 2;

    /** Slots freed by turning all of an item into blocks; 0 or less: useless. */
    public static int freed(int count, int cost, int slots, int stack, int blockRoom) {
        int blocks = count / cost;
        if (blocks == 0) return 0;
        int kept = (count % cost + stack - 1) / stack, added = (Math.max(0, blocks - blockRoom) + stack - 1) / stack;
        return slots - kept - added;
    }

    /**
     * True when everything fits in the inventory once the blocks are taken and the grid is given back. Otherwise the server would throw
     * the rest on the ground.
     * @param free      empty slots
     * @param blocks    blocks taken
     * @param blockRoom room in the stacks of this block already there
     * @param back      items that will stay in the grid
     * @param backRoom  room in the stacks of this item
     */
    public static boolean fits(int free, int blocks, int blockRoom, int back, int backRoom, int stack) {
        int forBlocks = (Math.max(0, blocks - blockRoom) + stack - 1) / stack, forBack = (Math.max(0, back - backRoom) + stack - 1) / stack;
        return forBlocks + forBack <= free;
    }

    /** Server line that may explain a refusal of /craft. */
    static boolean about(String line) {
        String text = line.toLowerCase(Locale.ROOT);
        return text.contains("/craft") || text.contains("permission") || text.contains("unknown command");
    }
}
