package fr.zenkaismputilities;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : qui a écrit une ligne de chat, et quels mots masquer. */
public final class ChatLogic {
    private ChatLogic() {}

    private static final String NAME = "([.\\w]{2,16})";
    /** Symbole de grade ou de statut : la police du serveur en fait un seul caractère. */
    private static final String ICON = "\\S{1,3} +";
    /** En-têtes relevés dans les logs du serveur. Une annonce ne commence jamais ainsi. */
    private static final Pattern[] HEADERS = {
            // Chat global : <grade> [CLAN] <statut>  Pseudo » texte
            Pattern.compile("^" + ICON + "(?:\\[[^\\]]*\\] )?" + ICON + NAME + " \u00bb "),
            // Message privé reçu : <symbole> Pseudo » You » texte
            Pattern.compile("^" + ICON + NAME + " \u00bb You \u00bb "),
            // Chat de clan : [CC] [GRADE] <symbole> Pseudo: texte
            Pattern.compile("^\\[CC\\] (?:\\[[^\\]]*\\] )?(?:" + ICON + ")?" + NAME + ": "),
            // Chat normal du jeu
            Pattern.compile("^<" + NAME + "> ")
    };
    /** Message privé envoyé : <symbole> You » Pseudo » texte. */
    private static final Pattern SENT = Pattern.compile("^" + ICON + "You \u00bb " + NAME + " \u00bb ");

    private static final Pattern CODES = Pattern.compile("\u00a7."), VALID = Pattern.compile("[.\\w]{2,16}");

    /** La ligne sans ses codes couleur. */
    static String plain(String line) {
        return line.indexOf('\u00a7') < 0 ? line : CODES.matcher(line).replaceAll("");
    }

    public static boolean validName(String name) {
        return name != null && VALID.matcher(name).matches();
    }

    private static Matcher header(String text) {
        // D'abord : « You » serait sinon pris pour un pseudo.
        if (SENT.matcher(text).find()) return null;
        for (Pattern pattern : HEADERS) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) return matcher;
        }
        return null;
    }

    /** Pseudo de l'auteur, ou null si la ligne ne vient pas d'un autre joueur. */
    public static String sender(String line) {
        Matcher header = header(plain(line));
        return header == null ? null : header.group(1);
    }

    /** Où la ligne a été écrite. NONE : pas par un joueur. */
    public static final int NONE = 0, GLOBAL = 1, DM = 2, CLAN = 3;

    public static int channel(String line) {
        String text = plain(line);
        if (SENT.matcher(text).find()) return DM;
        for (int i = 0; i < HEADERS.length; i++) {
            if (HEADERS[i].matcher(text).find()) return i == 1 ? DM : i == 2 ? CLAN : GLOBAL;
        }
        return NONE;
    }

    /** Le message seul, sans le pseudo ni ce qui le précède ; null si aucun joueur ne l'a écrit. */
    public static String body(String line) {
        String text = plain(line);
        Matcher sent = SENT.matcher(text);
        if (sent.find()) return text.substring(sent.end());
        Matcher header = header(text);
        return header == null ? null : text.substring(header.end());
    }

    /** La ligne avec ses mots interdits en astérisques. Même longueur, pseudo de l'auteur intact. */
    public static String censor(String line) {
        // Les codes couleur sont sautés : ils ne doivent ni couper un mot, ni être masqués.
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
