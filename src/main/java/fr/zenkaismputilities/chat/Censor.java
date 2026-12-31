package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Looks for the words of censor.txt, without Minecraft. Also recognises repeated letters (fuuuck), digits used as letters (sh1t) and
 * spaced letters (f u c k).
 */
final class Censor {
    private Censor() {}

    private static final String LEET = "013457!@$", LETTERS = "oieastias";
    private static final Pattern[] LISTS = load();
    /** At least three single letters in a row. */
    private static final Pattern SPACED = Pattern.compile("(?<![^ ])[^ ](?: [^ ]){2,}(?![^ ])");

    /** {forbidden words, exceptions} */
    private static Pattern[] load() {
        List<String> banned = new ArrayList<>(), allowed = new ArrayList<>();
        try (InputStream in = Censor.class.getResourceAsStream("/assets/zenkaismp_utilities/censor.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("-")) allowed.add(regex(line.substring(1)));
                else banned.add(regex(line));
            }
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Word list unavailable, the chat filter does nothing", e);
        }
        return new Pattern[]{whole(banned), whole(allowed)};
    }

    private static Pattern whole(List<String> words) {
        // Empty list: a pattern that never matches anything.
        return Pattern.compile(words.isEmpty() ? "(?!)" : "(?<![^ ])(?:" + String.join("|", words) + ")(?![^ ])");
    }

    /** Each letter may be repeated, but never less than in the list: "as" is not "ass". */
    private static String regex(String word) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c == '*') out.append("[^ ]*");
            else if (c == ' ') out.append(' ');
            else {
                int count = 1;
                while (i + 1 < word.length() && word.charAt(i + 1) == c) {
                    count++;
                    i++;
                }
                out.append(c).append('{').append(count).append(",}");
            }
        }
        return out.toString();
    }

    /** Plain letter without accent, or space. ñ is kept: "año" and "ano" are two words. */
    private static char fold(int code) {
        if (code == '\u00f1' || code == '\u00d1') return '\u00f1';
        char c = Character.toLowerCase(Normalizer.normalize(Character.toString(code), Normalizer.Form.NFKD).charAt(0));
        return Character.isLetter(c) ? c : ' ';
    }

    /** True for each character to mask. */
    static boolean[] find(String text) {
        int n = text.length();
        boolean[] hidden = new boolean[n];
        // Simplified letters; 0 for what does not count (lone accent, second half of a character).
        char[] letters = new char[n];
        boolean[] leet = new boolean[n];
        for (int i = 0; i < n; i++) {
            int code = text.codePointAt(i), known = LEET.indexOf(text.charAt(i));
            leet[i] = known >= 0;
            if (known >= 0) letters[i] = LETTERS.charAt(known);
            else if (Character.getType(code) != Character.NON_SPACING_MARK) letters[i] = fold(code);
            if (Character.charCount(code) == 2) i++;
        }

        char[] bare = letters.clone();
        for (int from = 0; from < n; from++) {
            if (letters[from] == ' ') continue;
            int to = from, digits = 0;
            while (to < n && letters[to] != ' ') if (Character.isDigit(text.charAt(to++))) digits++;
            // Mostly digits: this is a number, not a disguised word.
            if (digits * 2 > to - from) for (int i = from; i < to; i++) if (leet[i]) letters[i] = bare[i] = ' ';
            // Variant without the signs at the edge of the word: "word!", "word2".
            for (int i = from; i < to && leet[i]; i++) bare[i] = ' ';
            for (int i = to - 1; i >= from && leet[i]; i--) bare[i] = ' ';
            from = to;
        }
        search(letters, false, hidden);
        search(bare, false, hidden);
        search(bare, true, hidden);
        // A character stored in two halves is masked entirely.
        for (int i = 1; i < n; i++) if (Character.isLowSurrogate(text.charAt(i))) hidden[i] = hidden[i - 1];
        return hidden;
    }

    private static void search(char[] letters, boolean join, boolean[] hidden) {
        // A single space between words; at gives the original place of each letter.
        StringBuilder line = new StringBuilder();
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < letters.length; i++) {
            if (letters[i] == 0 || (letters[i] == ' ' && (line.length() == 0 || line.charAt(line.length() - 1) == ' '))) continue;
            line.append(letters[i]);
            at.add(i);
        }
        if (join) {
            // Spaced letters form a word.
            Matcher spaced = SPACED.matcher(line.toString());
            List<Integer> spaces = new ArrayList<>();
            while (spaced.find()) for (int i = spaced.start() + 1; i < spaced.end(); i += 2) spaces.add(i);
            if (spaces.isEmpty()) return;
            for (int i = spaces.size() - 1; i >= 0; i--) {
                line.deleteCharAt(spaces.get(i));
                at.remove((int) spaces.get(i));
            }
        }
        boolean[] safe = new boolean[line.length()];
        Matcher allowed = LISTS[1].matcher(line);
        while (allowed.find()) for (int i = allowed.start(); i < allowed.end(); i++) safe[i] = true;
        Matcher banned = LISTS[0].matcher(line);
        while (banned.find()) {
            if (safe[banned.start()] || safe[banned.end() - 1]) continue;
            for (int i = banned.start(); i < banned.end(); i++) if (line.charAt(i) != ' ') hidden[at.get(i)] = true;
        }
    }
}
