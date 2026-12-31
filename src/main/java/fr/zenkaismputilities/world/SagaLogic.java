package fr.zenkaismputilities.world;

/** Sequence of a saga: what is left to do depending on the state of the quests, without anything from the game. */
public final class SagaLogic {
    private SagaLogic() {}

    public enum Status {
        NONE, ACTIVE, DONE, FAILED;

        /** Name in DragonMineZ (PlayerQuestData.QuestStatus). */
        static Status of(String name) {
            return switch (name) {
                case "ACCEPTED" -> ACTIVE;
                case "SUCCESS" -> DONE;
                case "FAILED" -> FAILED;
                default -> NONE;
            };
        }
    }

    /** The server answers well before this; beyond it, the attempt is lost. */
    static final int ANSWER_MS = 3000;
    /** Shortest time between two attempts when the player moves forward: only they know whether they entered a structure. */
    static final int MOVED_MS = 500, MOVED_BLOCKS = 8;
    private static final int[] RETRY = {150, 300, 600, 1000, 2000};

    /** First quest not finished yet, -1 when the saga is over. */
    public static int front(Status[] quests) {
        for (int i = 0; i < quests.length; i++) if (quests[i] != Status.DONE) return i;
        return -1;
    }

    /**
     * Wait after the nth server refusal. The first ones almost always come from the position lag on entering a biome: we try again right
     * away, then less and less often.
     */
    public static int retry(int refusals) {
        return refusals < 1 ? 0 : refusals <= RETRY.length ? RETRY[refusals - 1] : 3000;
    }

    /** An abandoned or failed quest does not start again by itself: that would restart the fight endlessly. */
    public static boolean holds(boolean held, boolean asked, Status before, Status now) {
        if (now == Status.ACTIVE || now == Status.DONE || asked) return false;
        return held || now == Status.FAILED || before == Status.ACTIVE;
    }

    /** "saiyan_saga:3" gives "saiyan_saga"; null for a side quest. */
    public static String saga(String key) {
        int cut = key == null ? -1 : key.lastIndexOf(':');
        return cut < 1 ? null : key.substring(0, cut);
    }

    /** "1. Defeat Raditz" becomes "Defeat Raditz", as in the server menu. */
    public static String title(String raw) {
        return raw.replaceFirst("^\\d+[.)]\\s*", "");
    }
}
