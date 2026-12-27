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

    /** PLAY : au joueur de jouer. WAIT : la suivante existe, mais ses conditions manquent. LOST : quête annulée. */
    enum Step { PLAY, CLAIM, START, WAIT, NEXT, END, LOST, FAILED }

    /**
     * @param reward  il reste une récompense à réclamer depuis le menu
     * @param next    état de la quête suivante, null s'il n'y en a plus
     * @param allowed le menu proposerait de démarrer la suivante maintenant
     */
    static Step step(Status now, boolean reward, Status next, boolean allowed) {
        if (now == Status.ACTIVE) return Step.PLAY;
        if (now == Status.FAILED) return Step.FAILED;
        if (now == Status.NONE) return Step.LOST;
        if (reward) return Step.CLAIM;
        if (next == null) return Step.END;
        if (next == Status.ACTIVE || next == Status.DONE) return Step.NEXT;
        return allowed ? Step.START : Step.WAIT;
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
