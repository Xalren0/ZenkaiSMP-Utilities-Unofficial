package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;

/** Comparaison des numéros de version, sans rien du jeu. */
final class NewsLogic {
    private NewsLogic() {}

    /** Dernière version officielle sans écran des nouveautés : c'est d'elle que viennent les anciens joueurs. */
    static final String FIRST = "1.3";

    static boolean valid(String version) {
        return version != null && version.matches("\\d{1,6}(\\.\\d{1,6})*");
    }

    /** "1.10" vient après "1.9", et "1.4" vaut "1.4.0". */
    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    /** La version en ligne sur CurseForge avant la 2.4.1. Les 2.3.5 à 2.3.8 sont sorties après elle, malgré leur numéro. */
    static final String CURSE = "2.4";

    /** Déjà vu un numéro plus grand (un essai de la 2.5) : la 2.3.7, sortie après, s'annonce quand même. */
    static String from(String seen, String current) {
        return compare(seen, current) > 0 ? "2.3.6" : seen;
    }

    /** Vrai si ce joueur vient de la 2.4 : comparer les numéros lui cacherait les 2.3.5 à 2.3.8. */
    static boolean fromCurse(String seen) {
        return compare(seen, CURSE) == 0;
    }

    /** Vrai pour une nouveauté arrivée après "seen", jusqu'à "current" compris. */
    static boolean isNew(String since, String seen, String current) {
        return compare(since, seen) > 0 && compare(since, current) <= 0;
    }

    /** Bout de texte et sa marque de couleur : * _ ^ ~, '(' entre parenthèses, ou espace. */
    record Piece(char mark, String text) {}

    /** Coupe un texte à ses marques. Une marque jamais refermée reste un simple caractère. */
    static List<Piece> pieces(String text) {
        List<Piece> all = new ArrayList<>();
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean dim = c == '(';
            if (!dim && "*_^~".indexOf(c) < 0) continue;
            int end = text.indexOf(dim ? ')' : c, i + 1);
            if (end < 0) continue;
            if (i > from) all.add(new Piece(' ', text.substring(from, i)));
            all.add(new Piece(c, dim ? text.substring(i, end + 1) : text.substring(i + 1, end)));
            from = end + 1;
            i = end;
        }
        if (from < text.length()) all.add(new Piece(' ', text.substring(from)));
        return all;
    }

    /** La première phrase : les anciennes versions n'ont besoin que de l'essentiel. */
    static String first(String text) {
        int end = text.indexOf(". ");
        return end < 0 ? text : text.substring(0, end + 1);
    }
}
