package fr.zenkaismputilities;

/** Quelles lettres d'une ligne au-dessus d'un joueur restent affichées. Sans Minecraft. */
final class NameLogic {
    private NameLogic() {}

    /**
     * line : la ligne du serveur, grade et clan compris ; name : le pseudo du joueur. Le reste de la ligne est son tag.
     * Renvoie les bornes gardées {début, fin, début, fin}, vides si rien ne reste.
     */
    static int[] keep(String line, String name, boolean hideName, boolean hideTag) {
        int at = name.isEmpty() ? -1 : line.indexOf(name), end = at + name.length();
        // Ligne du grade seul : aucun pseudo dedans.
        if (at < 0) return hideTag ? new int[]{0, 0, 0, 0} : new int[]{0, line.length(), 0, 0};
        if (hideName && hideTag) return new int[]{0, 0, 0, 0};
        if (hideTag) return new int[]{at, end, 0, 0};
        if (hideName) return new int[]{0, at, end, line.length()};
        return new int[]{0, line.length(), 0, 0};
    }
}
