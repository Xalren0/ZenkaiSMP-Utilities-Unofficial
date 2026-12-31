package fr.zenkaismputilities.chat;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: which kind of message a chat line is, for the tabs. */
public final class TabLogic {
    private TabLogic() {}

    /** The names are stored in the settings: do not change them. sample: example shown on hover. */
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

    /** Pattern of the last name looked for: it is always the player's. */
    private static String wanted;
    private static Pattern mention;

    /** A symbol of the server font often precedes the sentence. */
    private static final Pattern
            PARTY = Pattern.compile("^\\[DMZ-Party\\] .*|.* is now the party leader .*"),
            DUNGEON = Pattern.compile("^\\[(?:Dungeon|Boss|TREE)\\] .*"),
            TRADE = Pattern.compile("^(?:\\S{1,3} +)?(?:You sold |Listed \\d|Bought \\d|You have \\d+ item\\(s\\) waiting in /market"
                    + "|\\[Payment\\] |\\[Market\\] |\\[AutoOrb\\] |GG! You traded ).*");

    /** advert: the line is part of a repeated announcement (AdLogic). */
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

    /** Message a tab may still want much later: global chat and announcements must not push it out. */
    public static boolean rare(String line, String name) {
        return switch (of(line, false)) {
            case CLAN, CLAN_NEWS, DM, PARTY, TRADE -> true;
            default -> mentions(line, name);
        };
    }

    /**
     * After each addition at the start of the list: the message leaving the most recent ones (most) is only kept when it is rare, and
     * never more than most extra ones. A single message is examined each time.
     */
    public static <T> void trim(List<T> messages, int most, Predicate<T> rare) {
        if (messages.size() > most && !rare.test(messages.get(most))) messages.remove(most);
        while (messages.size() > most * 2) messages.remove(messages.size() - 1);
    }

    /** True when another player wrote this name, as a whole word, in their message. */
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
