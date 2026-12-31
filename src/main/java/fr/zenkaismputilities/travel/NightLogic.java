package fr.zenkaismputilities.travel;

/**
 * Night vision (/nv) lost on a teleport: the server believes it is still on. The command is sent again, once when that is enough, twice
 * otherwise (off then on). Never while the effect is there, so never to turn it off.
 */
final class NightLogic {
    /**
     * The effect must be less than RECENT_MS old at the start; CALM_MS is left to the server to send it back, and REPLY_MS for its
     * answer.
     */
    static final long RECENT_MS = 3_000, CALM_MS = 1_500, REPLY_MS = 1_500, WATCH_MS = 6_000;
    /** After two failures in a row, nothing more is sent until the player's next /nv. */
    static final int GIVE_UP = 2;
    private static final long NEVER = -1_000_000_000L;

    private long seen = NEVER, moved = NEVER, sentAt = NEVER;
    private int sent, fails;

    /** Teleport, world or lobby change. */
    void moved(long now) {
        if (moved == NEVER && now - seen > RECENT_MS) return;
        moved = now;
        sent = 0;
    }

    /** The player wrote /nv themselves: they decide. */
    void typed() {
        moved = seen = NEVER;
        sent = fails = 0;
    }

    /** True when /nv must go now. on: the effect is there; free: an automatic command is allowed. */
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
