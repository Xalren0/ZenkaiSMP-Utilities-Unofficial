package fr.zenkaismputilities.emote;

/** Decisions of the emotes that need nothing from the game. */
public final class EmoteLogic {
    private EmoteLogic() {}

    static final double FADE_IN = 0.2, FADE_OUT = 0.25;
    /** Highest number of an emote; the eighth bit changes at each launch. */
    static final int MOST = 127;
    private static final int TURN = 0x80;

    /** What the others hear: the emote, and a bit that changes each time. The same message heard twice then starts nothing again. */
    public static int say(int id, int before) {
        return id == 0 ? 0 : id & MOST | ~before & TURN;
    }

    static int emote(int heard) {
        return heard & MOST;
    }

    /** Moment inside an animation: a loop starts again, the others stay on their last pose. */
    static double within(double time, double length, boolean loop) {
        if (length <= 0) return 0;
        return loop ? time - Math.floor(time / length) * length : Math.max(0, Math.min(length, time));
    }

    /** How much of the emote is seen, a moment later. */
    static double weight(double weight, double step, boolean ending) {
        return Math.max(0, Math.min(1, ending ? weight - step / FADE_OUT : weight + step / FADE_IN));
    }

    /** Animations of DragonMineZ that go on when a player does nothing, on the ground or in the air. */
    static boolean calm(String animation) {
        return animation.startsWith("base.idle") || animation.equals("base.tail") || animation.equals("base.fly_idle");
    }

    /** Ticks at rest before the base pose: a short stop between two steps does not start it. */
    private static final int SETTLE = 8;

    static boolean settled(int rest) {
        return rest >= SETTLE;
    }

    /** Part of the legs that the emote keeps: none as soon as the player walks or flies. */
    static float legs(float walk, boolean flying) {
        return flying ? 0 : Math.max(0, Math.min(1, 1 - walk * 2.5f));
    }
}
