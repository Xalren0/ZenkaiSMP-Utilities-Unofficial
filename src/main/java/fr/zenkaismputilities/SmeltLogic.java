package fr.zenkaismputilities;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Choix des stacks à cuire et lecture des réponses du serveur, sans rien du jeu. */
final class SmeltLogic {
    private SmeltLogic() {}

    private static final Pattern WAIT = Pattern.compile("^Wait (\\d{1,3})s before using this again");

    /**
     * Stack à cuire en entier : le plus gros qui ne dépasse pas la quantité voulue, la barre d'abord à égalité.
     *
     * @param counts quantité par case, 0 si ce n'est pas l'objet
     * @return la case, ou -1 s'il faut séparer un stack
     */
    static int whole(int[] counts, int wanted) {
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0 && counts[i] <= wanted && (best < 0 || counts[i] > counts[best])) best = i;
        }
        return best;
    }

    /** Le plus petit stack plus gros que la quantité voulue, ou -1. */
    static int larger(int[] counts, int wanted) {
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > wanted && (best < 0 || counts[i] < counts[best])) best = i;
        }
        return best;
    }

    /** Secondes à attendre si le serveur le demande, sinon 0. */
    static int wait(String line) {
        Matcher m = WAIT.matcher(line.trim());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** Ligne du serveur qui peut expliquer un refus de /smelt. */
    static boolean about(String line) {
        String text = line.toLowerCase(Locale.ROOT);
        return text.contains("smelt") || text.contains("permission") || text.contains("unknown command");
    }

    /** Quantité écrite par le joueur, de 0 à max ; -1 si ce n'est pas un nombre. */
    static int amount(String text, int max) {
        String digits = text.trim();
        return digits.matches("\\d{1,6}") ? Math.min(max, Integer.parseInt(digits)) : -1;
    }
}
