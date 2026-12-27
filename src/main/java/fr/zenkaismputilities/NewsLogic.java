package fr.zenkaismputilities;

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

    /** Vrai pour une nouveauté arrivée après "seen", jusqu'à "current" compris. */
    static boolean isNew(String since, String seen, String current) {
        return compare(since, seen) > 0 && compare(since, current) <= 0;
    }

    /**
     * Hauteur visible de la liste, au plus "room". S'il reste des cartes dessous, le bord tombe toujours au milieu
     * d'une carte : coupée, elle montre qu'on peut défiler. Un bord entre deux cartes ferait croire à la fin.
     */
    static int view(int[] cards, int gap, int room) {
        int end = 0;
        for (int i = 0; i < cards.length; i++) {
            end += cards[i];
            boolean last = i == cards.length - 1;
            if (last && end <= room) return end;
            // Il faut voir au moins le titre de la suivante ; sinon on coupe la fin de celle-ci.
            if (room > end - 12 && (last || room < end + gap + 24)) return Math.min(room, end - 12);
            if (room <= end - 12) return room;
            end += gap;
        }
        return Math.min(room, end);
    }
}
