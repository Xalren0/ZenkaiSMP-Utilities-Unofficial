package fr.zenkaismputilities.body;

import fr.zenkaismputilities.wardrobe.LongMail;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Decides what is said to the other players, and when: a change once the player stops editing, everything again for a newcomer but not
 * at each arrival, and once more when the server did not pass everything on. Time is in ticks.
 */
final class Courier {
    static final int LOOK = 0, DRAWING = 1, BEARD = 2, MORE = 3, KINDS = 4;
    /** Between the last change and its message; between two full messages for newcomers; before the check of what came back. */
    static final int SETTLE = 30, AGAIN = 2400, CHECK = 40;
    /** Between two changes: transforming again and again does not fill the line, and going back to what was said costs nothing. */
    static final int APART = 200;
    /** A server that never gives anything back is not insisted upon. */
    private static final int TRIES = 4;

    private final byte[][] wanted = new byte[KINDS][], told = new byte[KINDS][];
    private final List<int[]> queue = new ArrayList<>();
    /** What came back from the server. */
    private LongMail.Ear echo = new LongMail.Ear();
    private long ready, full = -AGAIN, check = -1, spoke = -APART;
    /** Tries without anything new coming back, and pieces that were missing at the last one. */
    private int tries, left;
    private boolean newcomer;

    /** What there is to say now, by kind; nothing is said for a null one. */
    void want(byte[][] contents, long now) {
        if (Arrays.deepEquals(contents, wanted)) return;
        System.arraycopy(contents, 0, wanted, 0, KINDS);
        ready = now + SETTLE;
        check = -1;
    }

    /** Someone who heard nothing yet is there. */
    void newcomer() {
        newcomer = true;
    }

    /** Another server: nobody there knows anything. */
    void restart(long now) {
        queue.clear();
        echo = new LongMail.Ear();
        Arrays.fill(told, null);
        ready = now + SETTLE;
        full = now - AGAIN;
        check = -1;
        newcomer = false;
    }

    void heard(int code) {
        echo.hear(code);
    }

    /** True when everything has to be said slower. */
    boolean tick(long now) {
        if (now >= ready && changed() && (told[LOOK] == null || queue.isEmpty() && now - spoke >= APART)) {
            // The first message is the same for everyone who is there.
            boolean first = told[LOOK] == null;
            newcomer &= !first;
            write(now, first);
        } else if (newcomer && queue.isEmpty() && now >= ready && now - full >= AGAIN) {
            newcomer = false;
            write(now, true);
        }
        if (check < 0 || now < check || !queue.isEmpty()) return false;
        check = -1;
        for (int kind = LOOK; kind < KINDS; kind++) {
            if (told[kind] == null || Arrays.equals(told[kind], echo.content(kind))) continue;
            List<int[]> pieces = LongMail.write(kind, told[kind]);
            pieces.removeIf(echo::has);
            queue.addAll(pieces);
        }
        // As long as some pieces arrive, the others are worth saying.
        if (queue.size() < left) tries = 0;
        left = queue.size();
        if (left > 0 && ++tries > TRIES) queue.clear();
        return !queue.isEmpty();
    }

    private boolean changed() {
        for (int kind = LOOK; kind < KINDS; kind++) if (wanted[kind] != null && !Arrays.equals(wanted[kind], told[kind])) return true;
        return false;
    }

    private void write(long now, boolean all) {
        spoke = now;
        tries = left = 0;
        queue.clear();
        for (int kind = LOOK; kind < KINDS; kind++) {
            if (wanted[kind] == null || !all && Arrays.equals(wanted[kind], told[kind])) continue;
            queue.addAll(LongMail.write(kind, wanted[kind]));
            told[kind] = wanted[kind];
        }
        if (all) full = now;
    }

    /** Piece to say now, or null. It stays there until said() confirms it. */
    int[] next() {
        return queue.isEmpty() ? null : queue.get(0);
    }

    void said(long now) {
        if (!queue.isEmpty()) queue.remove(0);
        if (queue.isEmpty()) check = now + CHECK;
    }
}
