package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.chat.ChatLogic;

/** Pure decisions, without Minecraft: when to return to the time rifts, when to hide the screen and with which bar. */
public final class RiftLogic {
    /** DELAY_MS is the default value of the delay: this is the line to change in a future version. */
    public static final long ARMED_MS = 120_000, DELAY_MS = 0, MAX_DELAY_MS = 5_000;
    /** Time left after the arrival, and longest duration when the arrival never comes. */
    public static final long SETTLE_MS = 600, TIMEOUT_MS = 6_000;
    /** A loading that is too short would look like a bug: minimum duration, then fade out. */
    public static final long MIN_COVER_MS = 1_500, FADE_MS = 500;
    /** Fade in: on leaving the time rift, or shorter when the spawn is already there. */
    public static final long LEAVE_MS = 400, SUDDEN_MS = 120;
    /** Automatic /exit: longest wait for the arrival at spawn, as the server takes a few seconds. */
    public static final long EXIT_TIMEOUT_MS = 12_000;
    /** Arrival at spawn not seen after our /exit: the warp is requested anyway. Too early, the /exit would cancel it on arrival. */
    public static final long EXIT_BLIND_MS = 7_000;
    /** The server answers "Teleporting to warp" right away: without an answer, or when it cancels, the request is sent again. */
    public static final long ANSWER_MS = 4_000, AGAIN_MS = 500;
    public static final int MAX_TRIES = 3;
    /** Moving cancels the teleport: we wait for the player to have stood still for STAND_MS, for MOVING_MS at most after a cancellation. */
    public static final long STAND_MS = 400, MOVING_MS = 10_000;
    /** First request: beyond this, it goes even when the player is still moving (fall, flight). */
    public static final long LAND_MS = 2_500;
    /** The player gets their keys back after this time, whatever happens. */
    public static final long LOCK_MS = 25_000;
    /** A victory this recent is not forgotten when the player drops to zero at the same time as the boss. */
    public static final long FRESH_MS = 20_000;
    /** A command that takes the player elsewhere (/home, a menu of warps) explains the next departure during this time. */
    public static final long ELSEWHERE_MS = 30_000;
    private static final long NEVER = -1_000_000_000L;

    private long armedAt = NEVER, fireAt = NEVER, coverUntil = NEVER;
    private long coverStart = NEVER, arrivedAt = NEVER, exitAt = NEVER;
    private long clearedAt = NEVER, exitedAt = NEVER, askedAt = NEVER, cancelledAt = NEVER, elsewhereAt = NEVER;
    private long fadeIn = SUDDEN_MS;
    private int tries;
    private boolean waiting, exiting, counting;
    /** Speed of the bar: slower when the /exit is waited for too. */
    private double pace = 800.0;

    /** Exact server announcement. It must start the line: a player message starts with their rank and name, so it cannot trigger it. */
    public static boolean isCleared(String line) {
        return ChatLogic.plain(line).trim().startsWith("[Rift] You cleared the Time Rift:");
    }

    /** Opening still worth announcing during this time, when the player was busy. */
    public static final long CALL_MS = 10 * 60_000L;
    private static final java.util.regex.Pattern OPEN =
            java.util.regex.Pattern.compile("The Time Rift: ([^\u00bb]{1,40}?) is now OPEN! Head to /warp timerift.*");

    /** Name of the time rift the server announces as open, or null. The whole line is compared: a player cannot imitate it. */
    public static String opened(String line) {
        var found = OPEN.matcher(ChatLogic.plain(line).trim());
        return found.matches() ? found.group(1) : null;
    }

    /** What the server says about a teleport. seconds: the announced countdown. */
    public enum Trip { COUNT, DONE, CANCELLED }
    public record Travel(Trip trip, int seconds) {}
    private static final java.util.regex.Pattern COUNT =
            java.util.regex.Pattern.compile("Teleporting to [^\u00bb]{1,60} in (\\d{1,2})s\\. Don't move\\.");

    /** Exact server line, or null: a player's starts with their rank or name, and holds a \u00bb. */
    public static Travel travel(String line) {
        if (!line.contains("Telepor")) return null;
        String text = ChatLogic.plain(line).trim();
        if (text.startsWith("Teleport cancelled")) return new Travel(Trip.CANCELLED, 0);
        if (text.startsWith("Teleported to ") && text.indexOf('\u00bb') < 0) return new Travel(Trip.DONE, 0);
        var found = COUNT.matcher(text);
        return found.matches() ? new Travel(Trip.COUNT, Integer.parseInt(found.group(1))) : null;
    }

    private static final java.util.regex.Pattern TRAVEL = java.util.regex.Pattern.compile(
            "(?:home|spawn|warps?|back|rtp|wild|lobby|lobbymap|hub|server|tpa|tpaccept|tpyes|tp|is|island|farms?|galaxy|dungeons?)(?: .*)?|clan home");

    /** True for a command, without its slash, that takes the player somewhere else. */
    public static boolean travels(String command) {
        return TRAVEL.matcher(command.trim().toLowerCase(java.util.Locale.ROOT)).matches();
    }

    /** The player chose another place: the return in progress stops, and the next departure is not ours. An /exit sent afterwards counts again. */
    public void elsewhere(long now) {
        boolean leaving = exitAt != NEVER || exitedAt != NEVER || fireAt != NEVER || exiting || waiting;
        if (leaving) cancel();
        else elsewhereAt = now;
    }

    public void cleared(long now) {
        armedAt = clearedAt = now;
        exitedAt = elsewhereAt = NEVER;
    }

    public boolean fresh(long now) {
        return now - clearedAt < FRESH_MS;
    }

    /** /exit sent, by the player or by us. Ours is no longer needed; after a victory, the mask and the standstill start here. */
    public void left(long now) {
        exitAt = elsewhereAt = NEVER;
        if (exiting && covering(now) || now - armedAt >= ARMED_MS) return;
        leave(now, TIMEOUT_MS);
    }

    private void leave(long now, long longest) {
        exiting = true;
        pace = 2_000.0;
        coverStart = now;
        fadeIn = LEAVE_MS;
        arrivedAt = NEVER;
        coverUntil = now + longest;
    }

    /** Server answer to our request. */
    public void answer(Travel travel, long now) {
        if (!waiting) return;
        switch (travel.trip()) {
            case COUNT -> {
                counting = true;
                coverUntil = Math.max(coverUntil, now + travel.seconds() * 1000L + 3_000);
            }
            case DONE -> arrived(now);
            case CANCELLED -> {
                counting = false;
                cancelledAt = now;
                askedAt = now + AGAIN_MS - ANSWER_MS;
            }
        }
    }

    /** True when the request must be sent again: no answer, or cancelled. stood: how long the player has been still. */
    public boolean shouldRetry(long now, long stood) {
        if (!waiting || counting || now - askedAt < ANSWER_MS) return false;
        if (cancelledAt != NEVER && stood < STAND_MS) {
            // Still walking: a new request would be cancelled too. If they go on, they chose to go elsewhere.
            if (now - cancelledAt > MOVING_MS) cancel();
            return false;
        }
        if (tries >= MAX_TRIES) {
            cancel();
            return false;
        }
        ask(now);
        return true;
    }

    /** Moved although the server has not answered yet: this is the arrival at spawn, later than expected. */
    public boolean unanswered() {
        return waiting && !counting;
    }

    public void askSoon(long now) {
        askedAt = now + AGAIN_MS - ANSWER_MS;
    }

    private void ask(long now) {
        waiting = true;
        counting = false;
        cancelledAt = NEVER;
        tries++;
        askedAt = now;
        coverUntil = now + TIMEOUT_MS;
    }

    /** No movement from /exit to the arrival: moving would cancel the teleport. */
    public boolean still(long now) {
        return arrivedAt == NEVER && covering(now) && now - coverStart < LOCK_MS;
    }

    /** Victory with automatic /exit: the command will go after this delay. */
    public void cleared(long now, long exitDelay) {
        cleared(now);
        exitAt = now + exitDelay;
    }

    /** True only once, when /exit must be sent; the mask starts here. */
    public boolean shouldExit(long now) {
        if (exitAt == NEVER || now < exitAt) return false;
        exitAt = NEVER;
        exitedAt = now;
        leave(now, EXIT_TIMEOUT_MS);
        return true;
    }

    /** World change or large teleport: this is the departure to spawn. */
    public void teleport(long now, long delay) {
        // Our /exit has not gone yet: the boss or the time rift moved the player, who is still inside.
        if (exitAt != NEVER) return;
        if (now - elsewhereAt < ELSEWHERE_MS) {
            cancel();
            return;
        }
        if (now - armedAt < ARMED_MS) {
            armedAt = exitedAt = NEVER;
            tries = 0;
            fireAt = now + delay;
            // After an automatic /exit the loading goes on, without starting from zero.
            if (!(exiting && covering(now))) {
                coverStart = now;
                fadeIn = SUDDEN_MS;
                pace = 800.0;
            }
            exiting = false;
            exitAt = NEVER;
            coverUntil = fireAt + TIMEOUT_MS;
            arrivedAt = NEVER;
            waiting = false;
        }
    }

    /** True between the sending of the command and the arrival. */
    public boolean waiting(long now) {
        return waiting && now < coverUntil;
    }

    public void arrived(long now) {
        if (waiting(now)) {
            waiting = false;
            arrivedAt = now;
            coverUntil = Math.max(now + SETTLE_MS, coverStart + MIN_COVER_MS);
        }
    }

    /** Must the screen stay hidden? */
    public boolean covering(long now) {
        return now < coverUntil;
    }

    /** Opacity of the mask: fade in, full during the travel, then fade out. */
    public double alpha(long now) {
        double part = Math.min((now - coverStart) / (double) fadeIn, covering(now) ? 1 : 1 - (now - coverUntil) / (double) FADE_MS);
        part = Math.max(0, Math.min(1, part));
        return part * part * (3 - 2 * part);
    }

    /** Fill of the bar: slows down until arrival, then goes to the end. */
    public double progress(long now) {
        if (arrivedAt == NEVER) return estimate(now);
        double from = estimate(arrivedAt);
        double span = Math.max(1, (coverUntil - arrivedAt) * 0.8);
        return from + (1 - from) * Math.min(1, (now - arrivedAt) / span);
    }

    private double estimate(long now) {
        return 0.92 * (1 - Math.exp(-Math.max(0, now - coverStart) / pace));
    }

    public void cancel() {
        armedAt = NEVER;
        fireAt = NEVER;
        coverUntil = NEVER;
        arrivedAt = NEVER;
        exitAt = NEVER;
        clearedAt = exitedAt = cancelledAt = elsewhereAt = NEVER;
        exiting = false;
        waiting = false;
    }

    /** True only once, when the command must be sent. stood: how long the player has been still. */
    public boolean shouldFire(long now, boolean ready, long stood) {
        if (!ready) return false;
        boolean blind = exitedAt != NEVER && now - exitedAt > EXIT_BLIND_MS;
        if (blind) {
            armedAt = exitedAt = NEVER;
            exiting = false;
            tries = 0;
        } else if (fireAt == NEVER || now < fireAt || stood < STAND_MS && now - fireAt < LAND_MS) return false;
        fireAt = NEVER;
        ask(now);
        return true;
    }
}
