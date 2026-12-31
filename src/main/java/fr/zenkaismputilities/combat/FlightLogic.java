package fr.zenkaismputilities.combat;

/** Climb and descent of stable flight, without anything from Minecraft. */
final class FlightLogic {
    private FlightLogic() {}

    /** Does stable flight act in this mode? wanted: chosen modes; held: the key is held. */
    static boolean stable(boolean option, int wanted, int mode, boolean hold, boolean paused, boolean held) {
        return option && (wanted == StableFlight.BOTH || wanted == mode) && !(hold ? held : paused);
    }

    /** Same momentum as DragonMineZ hovering: one second to reach full speed. */
    static final int MOST = 20;
    private static final double SCALE = 60;

    static int lift(int now, boolean up, boolean down) {
        if (up != down) return Math.max(-MOST, Math.min(MOST, now + (up ? 1 : -1)));
        return now - Integer.signum(now);
    }

    static double height(int lift) {
        return lift / SCALE;
    }
}
