package fr.zenkaismputilities.chat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: who wrote a chat line, and which words to mask. */
public final class ChatLogic {
    private ChatLogic() {}

    private static final String NAME = "([.\\w]{2,16})";
    /** Rank or status symbol: the server font makes it a single character. */
    private static final String ICON = "\\S{1,3} +";
    /** Headers collected from the server logs. An announcement never starts like this. */
    private static final Pattern[] HEADERS = {
            // Global chat: <rank> [CLAN] <status>  Name » text
            Pattern.compile("^" + ICON + "(?:\\[[^\\]]*\\] )?" + ICON + NAME + " \u00bb "),
            // Private message received: <symbol> Name » You » text
            Pattern.compile("^" + ICON + NAME + " \u00bb You \u00bb "),
            // Clan chat: [CC] [RANK] <symbol> Name: text
            Pattern.compile("^\\[CC\\] (?:\\[[^\\]]*\\] )?(?:" + ICON + ")?" + NAME + ": "),
            // Normal game chat
            Pattern.compile("^<" + NAME + "> ")
    };
    /** Private message sent: <symbol> You » Name » text. */
    private static final Pattern SENT = Pattern.compile("^" + ICON + "You \u00bb " + NAME + " \u00bb ");

    private static final Pattern CODES = Pattern.compile("\u00a7."), VALID = Pattern.compile("[.\\w]{2,16}");

    /** The line without its colour codes. */
    public static String plain(String line) {
        return line.indexOf('\u00a7') < 0 ? line : CODES.matcher(line).replaceAll("");
    }

    public static boolean validName(String name) {
        return name != null && VALID.matcher(name).matches();
    }

    private static Matcher header(String text) {
        // First: "You" would otherwise be taken for a name.
        if (SENT.matcher(text).find()) return null;
        for (Pattern pattern : HEADERS) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) return matcher;
        }
        return null;
    }

    /** Name of the author, or null when the line does not come from another player. */
    public static String sender(String line) {
        Matcher header = header(plain(line));
        return header == null ? null : header.group(1);
    }

    /** Where the line was written. NONE: not by a player. */
    public static final int NONE = 0, GLOBAL = 1, DM = 2, CLAN = 3;

    public static int channel(String line) {
        String text = plain(line);
        if (SENT.matcher(text).find()) return DM;
        for (int i = 0; i < HEADERS.length; i++) {
            if (HEADERS[i].matcher(text).find()) return i == 1 ? DM : i == 2 ? CLAN : GLOBAL;
        }
        return NONE;
    }

    /** The message alone, without the name or anything before it; null when no player wrote it. */
    public static String body(String line) {
        String text = plain(line);
        Matcher sent = SENT.matcher(text);
        if (sent.find()) return text.substring(sent.end());
        Matcher header = header(text);
        return header == null ? null : text.substring(header.end());
    }

    /** The line with its forbidden words as asterisks. Same length, author name untouched. */
    public static String censor(String line) {
        // Colour codes are skipped: they must neither split a word nor be masked.
        StringBuilder text = new StringBuilder();
        int[] at = new int[line.length()];
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) == '\u00a7' && i + 1 < line.length()) {
                i++;
                continue;
            }
            at[text.length()] = i;
            text.append(line.charAt(i));
        }
        Matcher header = header(text.toString());
        Matcher sent = SENT.matcher(text);
        int start = header != null ? header.end() : sent.find() ? sent.end() : 0;
        boolean[] hidden = Censor.find(text.substring(start));
        StringBuilder out = new StringBuilder(line);
        for (int i = 0; i < hidden.length; i++) if (hidden[i]) out.setCharAt(at[start + i], '*');
        return out.toString();
    }
}
