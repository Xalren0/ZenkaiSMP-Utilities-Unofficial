package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : un message contient-il le pseudo du joueur ou un de ses mots choisis. */
final class MentionLogic {
    private MentionLogic() {}

    private static final Pattern SPACES = Pattern.compile("\\s+");
    static final int MAX_WORDS = 30, MIN_LENGTH = 2, MAX_LENGTH = 30;
    /** Deux alertes trop proches ne feraient qu'un bruit continu. */
    static final int QUIET_MS = 1500;

    /** Mot prêt à être retenu, ou null s'il est trop court : une lettre seule sonnerait sans arrêt. */
    static String clean(String typed) {
        if (typed == null) return null;
        String word = SPACES.matcher(typed.trim()).replaceAll(" ");
        if (word.length() > MAX_LENGTH) word = word.substring(0, MAX_LENGTH).trim();
        return word.length() < MIN_LENGTH ? null : word;
    }

    static List<String> clean(List<String> words) {
        List<String> kept = new ArrayList<>();
        if (words != null) for (String typed : words) add(kept, typed);
        return kept;
    }

    /** Faux si le mot est vide, déjà là, ou si la liste est pleine. */
    static boolean add(List<String> words, String typed) {
        String word = clean(typed);
        if (word == null || words.size() >= MAX_WORDS) return false;
        for (String other : words) if (SearchLogic.fold(other).equals(SearchLogic.fold(word))) return false;
        return words.add(word);
    }

    /** Vrai si la ligne vient d'un autre joueur et contient, en entier, le pseudo (null : pas cherché) ou un des mots. */
    static boolean alerts(String line, String self, boolean name, List<String> words) {
        if (!name && words.isEmpty()) return false;
        String sender = ChatLogic.sender(line);
        if (sender == null || sender.equalsIgnoreCase(self)) return false;
        String body = SearchLogic.fold(ChatLogic.body(line));
        if (name && has(body, SearchLogic.fold(self))) return true;
        for (String word : words) if (has(body, SearchLogic.fold(word))) return true;
        return false;
    }

    /** Mot entier : « ki » ne sonne pas pour « kill ». */
    private static boolean has(String body, String word) {
        for (int at = body.indexOf(word); at >= 0; at = body.indexOf(word, at + 1)) {
            if (edge(body, at - 1, word.charAt(0)) && edge(body, at + word.length(), word.charAt(word.length() - 1))) return true;
        }
        return false;
    }

    private static boolean edge(String body, int at, char beside) {
        return at < 0 || at >= body.length() || !letter(beside) || !letter(body.charAt(at));
    }

    private static boolean letter(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
