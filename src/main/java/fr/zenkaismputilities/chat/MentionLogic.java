package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.menu.SearchLogic;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: does a message contain the player's name or one of their chosen words. */
public final class MentionLogic {
    private MentionLogic() {}

    private static final Pattern SPACES = Pattern.compile("\\s+");
    static final int MAX_WORDS = 30, MIN_LENGTH = 2, MAX_LENGTH = 30;
    /** Two alerts too close together would be one continuous noise. */
    static final int QUIET_MS = 1500;

    /** Word ready to be kept, or null when too short: a single letter would ring all the time. */
    static String clean(String typed) {
        if (typed == null) return null;
        String word = SPACES.matcher(typed.trim()).replaceAll(" ");
        if (word.length() > MAX_LENGTH) word = word.substring(0, MAX_LENGTH).trim();
        return word.length() < MIN_LENGTH ? null : word;
    }

    public static List<String> clean(List<String> words) {
        List<String> kept = new ArrayList<>();
        if (words != null) for (String typed : words) add(kept, typed);
        return kept;
    }

    /** False when the word is empty, already there, or the list is full. */
    public static boolean add(List<String> words, String typed) {
        String word = clean(typed);
        if (word == null || words.size() >= MAX_WORDS) return false;
        for (String other : words) if (SearchLogic.fold(other).equals(SearchLogic.fold(word))) return false;
        return words.add(word);
    }

    /** True when the line comes from another player and contains, as a whole word, the name (null: not looked for) or one of the words. */
    static boolean alerts(String line, String self, boolean name, List<String> words) {
        if (!name && words.isEmpty()) return false;
        String sender = ChatLogic.sender(line);
        if (sender == null || sender.equalsIgnoreCase(self)) return false;
        String body = SearchLogic.fold(ChatLogic.body(line));
        if (name && has(body, SearchLogic.fold(self))) return true;
        for (String word : words) if (has(body, SearchLogic.fold(word))) return true;
        return false;
    }

    /** Whole word: "ki" does not ring for "kill". */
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
