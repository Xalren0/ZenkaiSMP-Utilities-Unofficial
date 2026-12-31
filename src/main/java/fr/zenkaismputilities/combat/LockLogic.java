package fr.zenkaismputilities.combat;

/** Pure lock-on decisions: a press locks, another one goes to the next target, a longer press unlocks. */
public final class LockLogic {
    /** TRY: how long to keep trying after a press that found nothing. BACK: target lost from sight. */
    static final long TRY = 1000, BACK = 1500;
    /** Accepted gap between the crosshair and the edge of the target, in degrees. */
    static final double CONE = 15;

    enum Act { NONE, LOCK, UNLOCK, NEXT }

    private boolean down, armed, next;
    private long pressedAt, tryUntil, hold;

    /**
     * Real press, never keyboard repeat. hold: duration that unlocks; at 0, the press is enough. next: released before that, it changes
     * target.
     */
    void press(long now, boolean locked, long hold, boolean next) {
        this.next = next && hold > 0;
        down = true;
        this.hold = hold;
        pressedAt = now;
        // The press that locks does not unlock, even when held for long.
        armed = locked;
        tryUntil = locked ? 0 : now + TRY;
    }

    Act tick(long now, boolean locked, boolean held) {
        // Without a long press, a key already released still counts.
        if (!held && hold > 0) {
            boolean tapped = down && armed && next && locked && now - pressedAt < hold;
            down = armed = false;
            if (tapped) return Act.NEXT;
        }
        if (!locked) {
            armed = false;
            return now < tryUntil ? Act.LOCK : Act.NONE;
        }
        tryUntil = 0;
        if (!armed || !down || now - pressedAt < hold) return Act.NONE;
        armed = false;
        return Act.UNLOCK;
    }

    void reset() {
        down = armed = false;
        tryUntil = 0;
    }

    enum Seek { SAME, FORM, NEXT, STOP }

    /**
     * What to look for when an enemy is no longer locked. gone: defeated or replaced; changing: it was transforming; since: for how long.
     * When it is still there, only that one is resumed: fleeing an enemy must not lock another.
     */
    static Seek seek(boolean gone, boolean changing, long since) {
        if (!gone) return since < 10_000 ? Seek.SAME : Seek.STOP;
        if (changing && since < 2_000) return Seek.FORM;
        return since < 10_000 ? Seek.NEXT : Seek.STOP;
    }

    /** Order of the next targets: the closest, preferably in front. angle: gap to the look direction, in degrees. */
    static double rank(double angle, double distance) {
        return (distance + 1) * (1 + Math.max(0, angle) / 45);
    }

    /**
     * Duration of the turn towards the target, in seconds. Right next to it, its direction changes abruptly at every step: the turn slows
     * down.
     */
    public static double ease(double flat) {
        double near = Math.max(0, Math.min(1, (flat - 0.6) / 1.4));
        return 0.08 + 0.5 * (1 - near * near * (3 - 2 * near));
    }

    /** One axis of the look direction that starts and stops smoothly, at the same speed whatever the frame rate. */
    public static final class Turn {
        private double speed;

        /** gap: degrees left to the target. Returns those to cover in dt seconds. */
        public double step(double gap, double dt, double time) {
            if (dt <= 0) return 0;
            double pull = 2 / time, x = pull * dt, fade = 1 / (1 + x + 0.48 * x * x + 0.235 * x * x * x);
            double push = (speed - pull * gap) * dt;
            speed = (speed - pull * push) * fade;
            double moved = gap + (push - gap) * fade;
            // Never past the target: the view does not swing around it.
            if (gap >= 0 == moved > gap) {
                moved = gap;
                speed = 0;
            }
            return moved;
        }

        public void stop() {
            speed = 0;
        }
    }

    /** Gap in degrees between a look direction and the edge of a target: negative when the crosshair is on it. */
    static double gap(double dot, double distance, double radius) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))) - Math.atan2(radius, distance));
    }
}
