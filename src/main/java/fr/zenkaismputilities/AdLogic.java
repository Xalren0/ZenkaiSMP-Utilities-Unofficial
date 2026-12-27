package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : quelles lignes du chat sont des annonces répétées du serveur. */
public final class AdLogic {
    private AdLogic() {}

    /** Un type d'annonce. title : titre d'un conseil [ZenkaiSMP] sur plusieurs lignes, sinon null. */
    public record Ad(String id, String title, Pattern line, String sample) {
        public boolean tip() {
            return title != null;
        }
    }

    private static final String NAME = "[.\\w]{2,16}";
    private static final String HEAD = "[ZenkaiSMP] ";
    /** Un conseil tient en une à trois lignes sous son titre, envoyées d'un coup. */
    private static final int BODY = 4;
    private static final long BLOCK_MS = 1000;

    /** Textes relevés dans les logs du serveur. */
    public static final List<Ad> ALL = build();

    private static List<Ad> build() {
        List<Ad> list = new ArrayList<>();
        tip(list, "CLANS", "Start a clan with your friends and take over the server.");
        tip(list, "GEM SHOP", "Trade gems for crate keys and other exclusive items in /gemshop.");
        tip(list, "PREMIUM RANKS", "Get a premium rank at store.zenkaismp.net and support the server.");
        tip(list, "CHRISTMAS SALE", "32% OFF in the store! Use code CHRISTMAS at checkout.");
        tip(list, "DISCORD", "Need help or want the latest news? Join us at discord.gg/zenkaismp");
        tip(list, "WHAT'S NEW", "See the latest changes and additions with /update.");
        tip(list, "LEADERBOARDS", "See who is leading the server with /leaderboards.");
        tip(list, "WEAPON SKINS", "Check the skins you own with /skins.");
        tip(list, "RANDOM TELEPORT", "Use /rtp to drop somewhere random in the Overworld.");
        tip(list, "KITS", "Grab the essentials for your journey with /kits.");
        tip(list, "FARMS", "Farm TP orbs at /farm and pour them into your stats.");
        tip(list, "DRAGON BALLS", "See which Dragon Balls have spawned on the map with /dragonballs.");
        tip(list, "GLOBAL MARKET", "Browse what other players are selling with /market.");
        tip(list, "PLAYTIME", "Check your total playtime with /playtime.");
        tip(list, "HOMES", "Save any spot with /sethome <name>.");
        tip(list, "LIMIT BREAK", "Break past your stat caps and get stronger with /limitbreak.");
        tip(list, "DAILY REWARD", "Play 30 minutes in a day and claim a free crate with /daily.");
        tip(list, "WARPS", "All the main places on the server, one teleport away.");
        tip(list, "DUELS", "Challenge another player to a duel with /challenge <nick>.");

        line(list, "dungeon", "\\[Dungeon\\] " + NAME + " opened the .+ on lobby\\d*! Join with /dungeon",
                "[Dungeon] Goku opened the Daima Dungeon on lobby8! Join with /dungeon");
        // « x3 » : compteur ajouté par ListingBook.
        line(list, "market", NAME + " listed \\d+x .+ on the market!(?: x\\d+)?", "Goku listed 1x Senzu Bean for $5,000 on the market!");
        line(list, "dragonball", "DRAGON BALL The \\d-Star Dragon Ball has appeared at .+",
                "DRAGON BALL The 4-Star Dragon Ball has appeared at X 100 / Y 64 / Z 100 in the Overworld.");
        line(list, "shenron", "SHENRON " + NAME + " has summoned the Eternal Dragon\\..*",
                "SHENRON Goku has summoned the Eternal Dragon.");
        line(list, "rift", "The Time Rift: [^\u00bb]+ is now OPEN! Head to /warp timerift\\.",
                "The Time Rift: Vegeta is now OPEN! Head to /warp timerift.");
        line(list, "cleared", "\\[ZenkaiSMP\\] Cleared \\d+ ground item\\(s\\)\\.", "[ZenkaiSMP] Cleared 4 ground item(s).");
        line(list, "restart", "\\[Restart\\] (?:Restarting in|Scheduled restart) .+", "[Restart] Restarting in 5m \u2014 save your progress!");
        line(list, "battlepass", "BATTLE PASS \u00bb SEASON \\d+ ends in .+", "BATTLE PASS \u00bb SEASON 02 ends in 47 days.");
        line(list, "crate", NAME + " unboxed .+ from the .+!", "Goku unboxed Dark Shovel from the Dark Collection Crate!");
        line(list, "spin", "SPIN > " + NAME + " just pulled .+!", "SPIN > Goku just pulled DARK KEY!");
        line(list, "limit", NAME + " broke their limit! \\(Limit Lv\\. \\d+\\)", "Goku broke their limit! (Limit Lv. 14)");
        line(list, "rebirth", NAME + " reached Rebirth \\d+!", "Goku reached Rebirth 2!");
        line(list, "legendary", NAME + " is now LEGENDARY!.*", "Goku is now LEGENDARY! (+10% stats)");
        line(list, "trophy", "\\[Trophies\\] " + NAME + " earned .+!", "[Trophies] Goku earned Time Patroller!");
        line(list, "death", NAME + " died", "Goku died");
        line(list, "summon", "[^\u00bb]+ has been summoned by " + NAME + "! Stay away unless you can fight it\\.",
                "BROLY Z has been summoned by Goku! Stay away unless you can fight it.");
        line(list, "bossdown", NAME + " defeated .+ in \\d+:\\d+!", "Goku defeated BROLY Z in 4:12!");
        line(list, "planet", "[^\u00bb]+ was destroyed! \\(\\d+ fighters? rewarded\\)", "Glacius was destroyed! (3 fighter rewarded)");
        line(list, "invasion", "INVASION OF THE OTHER WORLD! .+", "INVASION OF THE OTHER WORLD! Type /invasion to join.");
        line(list, "record", "\\[Dungeon\\] (?:\\S{1,3} )?NEW WEEKLY RECORD! .+",
                "[Dungeon] NEW WEEKLY RECORD! Goku's squad cleared Movies Dungeon in 6:20!");
        line(list, "community", "\\[Community\\] .+", "[Community] Ki damage is now +5%.");
        return List.copyOf(list);
    }

    private static void tip(List<Ad> list, String title, String sample) {
        list.add(new Ad(title.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-"), title, null, sample));
    }

    /** Un symbole de la police du serveur peut entourer la phrase. */
    private static void line(List<Ad> list, String id, String text, String sample) {
        list.add(new Ad(id, null, Pattern.compile("(?:\\S{1,3} )?" + text + "(?: \\S{1,3})?"), sample));
    }

    public static boolean known(String id) {
        for (Ad ad : ALL) if (ad.id().equals(id)) return true;
        return false;
    }

    /** Type de la ligne, ou null. Une ligne écrite par un joueur n'est jamais une annonce. */
    public static Ad find(String line) {
        if (ChatLogic.sender(line) != null) return null;
        String text = clean(line);
        for (Ad ad : ALL) {
            if (ad.tip() ? text.length() == HEAD.length() + ad.title().length() && text.startsWith(HEAD) && text.endsWith(ad.title())
                    : ad.line().matcher(text).matches()) return ad;
        }
        return null;
    }

    private static String clean(String line) {
        return ChatLogic.plain(line).trim();
    }

    /** Lignes lues par l'alerte de combat : toujours affichées. */
    private static boolean fight(String text) {
        return text.contains("You can fight again in ") || text.contains(" leave to give up)") || text.contains(" fights left: ");
    }

    /** HOLD : ligne vide à retenir, car elle précède peut-être un conseil masqué. DROP : cacher aussi la ligne retenue. */
    public enum Verdict { SHOW, HIDE, HOLD, DROP }

    /** Suit les conseils sur plusieurs lignes : une ligne vide, le titre, le texte, une ligne vide. */
    public static final class Reader {
        private long until;
        private int left;

        public Verdict read(String line, long now, Predicate<String> hidden) {
            boolean inside = left > 0 && now < until;
            String text = clean(line);
            if (text.isEmpty()) {
                left = 0;
                return inside ? Verdict.HIDE : Verdict.HOLD;
            }
            Ad ad = find(line);
            if (ad != null) {
                left = 0;
                if (!hidden.test(ad.id())) return Verdict.SHOW;
                if (!ad.tip()) return Verdict.HIDE;
                left = BODY;
                until = now + BLOCK_MS;
                return Verdict.DROP;
            }
            // Un joueur peut parler au milieu, sans couper le conseil.
            if (!inside || ChatLogic.sender(line) != null || fight(text)) return Verdict.SHOW;
            if (text.startsWith("[")) {
                left = 0;
                return Verdict.SHOW;
            }
            left--;
            return Verdict.HIDE;
        }
    }
}
