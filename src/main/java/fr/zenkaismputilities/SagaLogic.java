package fr.zenkaismputilities;

/** Suite d'une saga : ce qu'il reste à faire selon l'état des quêtes, sans rien du jeu. */
final class SagaLogic {
    private SagaLogic() {}

    enum Status {
        NONE, ACTIVE, DONE, FAILED;

        /** Nom chez DragonMineZ (PlayerQuestData.QuestStatus). */
        static Status of(String name) {
            return switch (name) {
                case "ACCEPTED" -> ACTIVE;
                case "SUCCESS" -> DONE;
                case "FAILED" -> FAILED;
                default -> NONE;
            };
        }
    }

    /** Le serveur répond bien avant ; au-delà, l'essai est perdu. */
    static final int ANSWER_MS = 3000;
    /** Au plus vite entre deux essais quand le joueur avance : lui seul sait s'il est entré dans une structure. */
    static final int MOVED_MS = 500, MOVED_BLOCKS = 8;
    private static final int[] RETRY = {150, 300, 600, 1000, 2000};

    /** Première quête pas encore finie, -1 si la saga est terminée. */
    static int front(Status[] quests) {
        for (int i = 0; i < quests.length; i++) if (quests[i] != Status.DONE) return i;
        return -1;
    }

    /**
     * Attente après le nième refus du serveur. Les premiers sont presque toujours dus au décalage de position en entrant
     * dans un biome : on réessaie tout de suite, puis de moins en moins souvent.
     */
    static int retry(int refusals) {
        return refusals < 1 ? 0 : refusals <= RETRY.length ? RETRY[refusals - 1] : 3000;
    }

    /** Une quête abandonnée ou ratée ne repart pas toute seule : ce serait relancer le combat sans fin. */
    static boolean holds(boolean held, boolean asked, Status before, Status now) {
        if (now == Status.ACTIVE || now == Status.DONE || asked) return false;
        return held || now == Status.FAILED || before == Status.ACTIVE;
    }

    /** "saiyan_saga:3" donne "saiyan_saga" ; null pour une quête secondaire. */
    static String saga(String key) {
        int cut = key == null ? -1 : key.lastIndexOf(':');
        return cut < 1 ? null : key.substring(0, cut);
    }

    /** "1. Defeat Raditz" devient "Defeat Raditz", comme dans le menu du serveur. */
    static String title(String raw) {
        return raw.replaceFirst("^\\d+[.)]\\s*", "");
    }
}
