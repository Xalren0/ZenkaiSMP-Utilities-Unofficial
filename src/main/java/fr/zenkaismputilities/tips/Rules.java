package fr.zenkaismputilities.tips;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The official rules of the server, copied word for word from its Discord into rules.txt. First line: the day of the copy. Then one
 * rule per line, titles after a #. Never translated: only the original text counts.
 */
public final class Rules {
    private Rules() {}

    /** Start of the line of each rule that says what is risked. */
    static final String PENALTY = "Where this lands:";

    private static final String FILE = "/assets/" + ZenkaiSMPUtilities.ID + "/rules.txt";
    private static List<String> lines;

    private static List<String> read() {
        if (lines != null) return lines;
        lines = List.of();
        try (InputStream in = Rules.class.getResourceAsStream(FILE)) {
            if (in != null) lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().map(String::strip).toList();
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Rules not read", e);
        }
        return lines;
    }

    /** Without the official text, neither the page nor /rules exists. */
    public static boolean known() {
        return read().size() > 1;
    }

    static String date() {
        return known() ? read().get(0) : "";
    }

    static List<String> text() {
        return known() ? read().subList(1, read().size()) : List.of();
    }
}
