package fr.zenkaismputilities.spell;

/** Pure decisions, without Minecraft: which technique the mouse gesture aimed at. */
public final class SpellLogic {
    private SpellLogic() {}

    /** Length of the gesture, in game mouse movement (sensitivity included). */
    public static final int MIN_FLICK = 15, MAX_FLICK = 240;
    /** Pointer still on a slice: the choice is made, the mouse goes back to the camera. */
    static final int REST_MS = 160;
    /** The hand goes on a little after the gesture: the camera must not go with it. */
    static final int AFTER_MS = 90;
    /** A technique still in progress may end before the next one; beyond this, the gesture is forgotten. */
    static final int WAIT_MS = 800;
    /** Reads of the key by DragonMineZ before it can be released: a very short gesture remains a real press. */
    static final int POLLS = 2;

    /** Slice aimed at, the first one at the top then clockwise; -1 without a direction. */
    public static int pick(double x, double y, int count) {
        if (count < 1 || x == 0 && y == 0) return -1;
        return Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(y, x)) + 90) * count / 360), count);
    }

    static boolean far(double x, double y, double flick) {
        return x * x + y * y >= flick * flick;
    }

    /** What the simulated key answers to DragonMineZ. */
    static boolean down(int polls, boolean held) {
        return held || polls < POLLS;
    }

    /** Slot number (0 to 7) of a DragonMineZ key, or -1. */
    public static int slot(String key) {
        String start = "key.dragonminez.technique_slot_";
        if (!key.startsWith(start) || key.length() != start.length() + 1) return -1;
        int slot = key.charAt(start.length()) - '1';
        return slot < 0 || slot > 7 ? -1 : slot;
    }
}
