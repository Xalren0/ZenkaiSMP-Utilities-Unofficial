package fr.zenkaismputilities;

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
 * Recherche des mots de censor.txt, sans Minecraft. Reconnaît aussi les lettres répétées (fuuuck),
 * les chiffres à la place des lettres (sh1t) et les lettres séparées (f u c k).
 */
final class Censor {
    private Censor() {}

    private static final String LEET = "013457!@$", LETTERS = "oieastias";
    private static final Pattern[] LISTS = load();
    /** Au moins trois lettres seules à la suite. */
    private static final Pattern SPACED = Pattern.compile("(?<![^ ])[^ ](?: [^ ]){2,}(?![^ ])");

    /** {mots interdits, exceptions} */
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
        // Liste vide : un motif qui ne trouve jamais rien.
        return Pattern.compile(words.isEmpty() ? "(?!)" : "(?<![^ ])(?:" + String.join("|", words) + ")(?![^ ])");
    }

    /** Chaque lettre peut être répétée, mais jamais moins que dans la liste : « as » n'est pas « ass ». */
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

    /** Lettre simple sans accent, ou espace. Le ñ est gardé : « año » et « ano » sont deux mots. */
    private static char fold(int code) {
        if (code == '\u00f1' || code == '\u00d1') return '\u00f1';
        char c = Character.toLowerCase(Normalizer.normalize(Character.toString(code), Normalizer.Form.NFKD).charAt(0));
        return Character.isLetter(c) ? c : ' ';
    }

    /** Vrai pour chaque caractère à masquer. */
    static boolean[] find(String text) {
        int n = text.length();
        boolean[] hidden = new boolean[n];
        // Lettres simplifiées ; 0 pour ce qui ne compte pas (accent isolé, seconde moitié d'un caractère).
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
            // Surtout des chiffres : c'est un nombre, pas un mot déguisé.
            if (digits * 2 > to - from) for (int i = from; i < to; i++) if (leet[i]) letters[i] = bare[i] = ' ';
            // Variante sans les signes au bord du mot : « mot! », « mot2 ».
            for (int i = from; i < to && leet[i]; i++) bare[i] = ' ';
            for (int i = to - 1; i >= from && leet[i]; i--) bare[i] = ' ';
            from = to;
        }
        search(letters, false, hidden);
        search(bare, false, hidden);
        search(bare, true, hidden);
        // Un caractère codé en deux moitiés est masqué en entier.
        for (int i = 1; i < n; i++) if (Character.isLowSurrogate(text.charAt(i))) hidden[i] = hidden[i - 1];
        return hidden;
    }

    private static void search(char[] letters, boolean join, boolean[] hidden) {
        // Un seul espace entre les mots ; at donne la place d'origine de chaque lettre.
        StringBuilder line = new StringBuilder();
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < letters.length; i++) {
            if (letters[i] == 0 || (letters[i] == ' ' && (line.length() == 0 || line.charAt(line.length() - 1) == ' '))) continue;
            line.append(letters[i]);
            at.add(i);
        }
        if (join) {
            // Des lettres séparées forment un mot.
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
