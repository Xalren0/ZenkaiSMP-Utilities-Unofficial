package fr.zenkaismputilities.item;

/** Decisions for items thrown away automatically, without Minecraft. */
final class DropLogic {
    private DropLogic() {}

    static final int HOTBAR = 9, SLOTS = 36;
    /** One stack every 10 ticks; beyond MOST per minute, the item is probably picked up in a loop: pause. */
    static final int EVERY = 10, MOST = 45;
    static final long MINUTE = 60_000;

    /** A stack held by the player is never thrown, nor the hotbar without their consent. */
    static boolean allowed(int slot, int held, boolean bar) {
        return slot >= 0 && slot < SLOTS && slot != held && (bar || slot >= HOTBAR);
    }

    /** In the game inventory, the hotbar is stored from 36 on. */
    static int menuSlot(int slot) {
        return slot < HOTBAR ? SLOTS + slot : slot;
    }

    /** Times of the last stacks thrown, in a ring. */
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
