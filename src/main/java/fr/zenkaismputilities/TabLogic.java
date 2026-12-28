package fr.zenkaismputilities;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : à quel type de message appartient une ligne du chat, pour les onglets. */
public final class TabLogic {
    private TabLogic() {}

    /** Les noms sont enregistrés dans les réglages : ne pas les changer. sample : exemple montré au survol. */
    public enum Kind {
        GLOBAL("Goku » Kamehameha!"),
        CLAN("[CC] [GOD] Goku: hello clan"),
        CLAN_NEWS("[Clan] Goku joined the clan!"),
        DM("Goku » You » hey!"),
        PARTY("[DMZ-Party] Goku joined the party!"),
        MENTION("Goku » hello %s"),
        DUNGEON("[Dungeon] The Boss will spawn in 5 seconds!"),
        TRADE("You sold 1x Senzu Bean for $5,000!"),
        ADS("[ZenkaiSMP] GEM SHOP"),
        OTHER("Teleported to your destination.");

        public final String sample;

        Kind(String sample) {
            this.sample = sample;
        }
    }

    public static Kind kind(String id) {
        for (Kind kind : Kind.values()) if (kind.name().equals(id)) return kind;
        return null;
    }

    /** Motif du dernier pseudo cherché : c'est toujours celui du joueur. */
    private static String wanted;
    private static Pattern mention;

    /** Un symbole de la police du serveur précède souvent la phrase. */
    private static final Pattern
            PARTY = Pattern.compile("^\\[DMZ-Party\\] .*|.* is now the party leader .*"),
            DUNGEON = Pattern.compile("^\\[(?:Dungeon|Boss|TREE)\\] .*"),
            TRADE = Pattern.compile("^(?:\\S{1,3} +)?(?:You sold |Listed \\d|Bought \\d|You have \\d+ item\\(s\\) waiting in /market"
                    + "|\\[Payment\\] |\\[Market\\] |\\[AutoOrb\\] |GG! You traded ).*");

    /** advert : la ligne fait partie d'une annonce répétée (AdLogic). */
    public static Kind of(String line, boolean advert) {
        switch (ChatLogic.channel(line)) {
            case ChatLogic.GLOBAL:
                return Kind.GLOBAL;
            case ChatLogic.DM:
                return Kind.DM;
            case ChatLogic.CLAN:
                return Kind.CLAN;
            default:
        }
        if (advert) return Kind.ADS;
        String text = ChatLogic.plain(line).replace('\n', ' ').trim();
        if (text.startsWith("[Clan] ")) return Kind.CLAN_NEWS;
        if (PARTY.matcher(text).matches()) return Kind.PARTY;
        if (DUNGEON.matcher(text).matches()) return Kind.DUNGEON;
        if (TRADE.matcher(text).matches()) return Kind.TRADE;
        return Kind.OTHER;
    }

    /** Message qu'un onglet peut encore vouloir longtemps après : le chat global et les annonces ne doivent pas le chasser. */
    public static boolean rare(String line, String name) {
        return switch (of(line, false)) {
            case CLAN, CLAN_NEWS, DM, PARTY, TRADE -> true;
            default -> mentions(line, name);
        };
    }

    /**
     * Après chaque ajout au début de la liste : le message qui sort des plus récents (most) n'est gardé que s'il est rare, et
     * jamais plus de most en plus. Un seul message est examiné à chaque fois.
     */
    public static <T> void trim(List<T> messages, int most, Predicate<T> rare) {
        if (messages.size() > most && !rare.test(messages.get(most))) messages.remove(most);
        while (messages.size() > most * 2) messages.remove(messages.size() - 1);
    }

    /** Vrai si un autre joueur a écrit ce pseudo, en entier, dans son message. */
    public static boolean mentions(String line, String name) {
        String body = ChatLogic.body(line);
        if (body == null || name.equalsIgnoreCase(ChatLogic.sender(line))) return false;
        if (!name.equals(wanted)) {
            mention = Pattern.compile("(?<!\\w)" + Pattern.quote(name) + "(?!\\w)", Pattern.CASE_INSENSITIVE);
            wanted = name;
        }
        return mention.matcher(body).find();
    }
}
