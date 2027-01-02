package fr.zenkaismputilities.tips;

import fr.zenkaismputilities.core.L;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What a new player wishes to know. What the server itself says in game (its own guides, item texts and messages), and what
 * its players share on Discord, with their name. Checked against four months of its chat. No strategy that the next update would make wrong,
 * no price, no seasonal event.
 */
final class Tips {
    private Tips() {}

    enum Topic {
        START("minecraft:oak_sapling"), STRONG("minecraft:nether_star"), MONEY("minecraft:gold_ingot"),
        FIGHT("minecraft:iron_sword"), SPACE("minecraft:firework_rocket"), MOD("minecraft:comparator"),
        /** Pages without tips. */
        COMMANDS("minecraft:name_tag"), RULES("minecraft:writable_book");

        final String icon;

        Topic(String icon) {
            this.icon = icon;
        }

        String label() {
            return switch (this) {
                case START -> L.t("First steps");
                case STRONG -> L.t("Get stronger");
                case MONEY -> L.t("Money");
                case FIGHT -> L.t("Fights");
                case SPACE -> L.t("Space");
                case MOD -> L.t("With this mod");
                case COMMANDS -> L.t("Commands");
                case RULES -> L.t("Rules");
            };
        }

        /** Its name on the first page, in the words of the player. */
        String wish() {
            return switch (this) {
                case START -> L.t("I have just arrived");
                case STRONG -> L.t("I want to be stronger");
                case MONEY -> L.t("I want money");
                case FIGHT -> L.t("I want to win my fights");
                case SPACE -> L.t("I want to go to space");
                case MOD -> L.t("What can the mod do for me?");
                case COMMANDS -> L.t("All the useful commands");
                case RULES -> L.t("The rules of the server");
            };
        }

        String phrase() {
            return switch (this) {
                case START -> L.t("What to do first: kits, home, vaults");
                case STRONG -> L.t("TP, stats, forms, masters, wishes");
                case MONEY -> L.t("Tournament, market, planets, fishing");
                case FIGHT -> L.t("Dungeons, time rifts, bosses, dodging");
                case SPACE -> L.t("Suit, radar, planets, ores");
                case MOD -> L.t("Dashboard, automatic menus, presets");
                case COMMANDS -> L.t("What each one does, also with /help");
                case RULES -> L.t("The official text, also with /rules");
            };
        }
    }

    /** id: kept in the settings once read, never to be renamed. command: sent when the player clicks Go, or empty. */
    record Tip(Topic topic, String id, String icon, String title, String text, String command) {
        /** Who shared it in "Tips and tricks", on the Discord of the server, or null. */
        String by() {
            return BY.get(id);
        }
    }

    /** Command of the tip that opens the page of the commands. */
    static final String COMMANDS = "@commands";

    private static final Map<String, String> BY = Map.of("stats", "JoaGamo", "stock", "Omen", "looks", "KaruGame", "mark", "Champa & KaruGame",
            "planets", "Omen", "flare", "Champa", "worm", "KaruGame", "kaioken", "Champa", "mine", "KaruGame");

    /** In the order of the page, in the language of the moment. */
    static List<Tip> all() {
        List<Tip> all = new ArrayList<>();
        // First steps
        all.add(new Tip(Topic.START, "story", "minecraft:writable_book", L.t("Start with the story"),
                L.t("The story guides you from the first fights to the strongest forms. Goku waits for you at the Masters, then follow ESC > Story Saga."), "warp masters"));
        all.add(new Tip(Topic.START, "kits", "minecraft:bundle", L.t("Take your kits"),
                L.t("Free items to start. Come back when their delay is over."), "kits"));
        all.add(new Tip(Topic.START, "daily", "minecraft:clock", L.t("A free reward every day"),
                L.t("Play 30 minutes, then claim it. Coming back every day, up to seven days in a row, gives extra rewards."), "daily"));
        all.add(new Tip(Topic.START, "home", "minecraft:red_bed", L.t("Never lose your base"),
                L.t("Type /sethome base where you live: /home base brings you back from anywhere. Do the same at your favorite spots."), "homes"));
        all.add(new Tip(Topic.START, "vault", "minecraft:ender_chest", L.t("Your own chests, everywhere"),
                L.t("Your vaults open from anywhere. Put away what you would hate to lose."), "vault"));
        all.add(new Tip(Topic.START, "commands", "minecraft:name_tag", L.t("The commands, in one list"),
                L.t("What each command does, in plain words, with a button to use it. Only those the server really has."), "@commands"));
        all.add(new Tip(Topic.START, "lag", "minecraft:hopper", L.t("Items on the ground disappear"),
                L.t("The server clears the ground regularly. Pick up your loot right away."), ""));
        all.add(new Tip(Topic.START, "trophies", "minecraft:gold_block", L.t("Rewards are waiting"),
                L.t("Trophies give rewards, but you have to claim them yourself. Look at this page from time to time."), "trophies"));
        all.add(new Tip(Topic.START, "looks", "minecraft:leather_chestplate", L.t("Look good, stay protected"),
                L.t("The small armor icon in your inventory opens the cosmetic slots: wear the outfit you like over your real armor."), ""));
        // Get stronger
        all.add(new Tip(Topic.STRONG, "farm", "minecraft:experience_bottle", L.t("TP in the farms"),
                L.t("Fight in the farms to collect orbs, then right-click them to trade them for TP."), "farm"));
        all.add(new Tip(Topic.STRONG, "click", "minecraft:lever", L.t("Let the farm click"),
                L.t("In a farm, press B: the server's own autoclick hits for you. It only works there."), "farm"));
        all.add(new Tip(Topic.STRONG, "stats", "minecraft:beacon", L.t("Raise your stats in a flash"),
                L.t("In the stats menu, click the button of a stat, then hold Space: it goes up by itself. Raise the multiplier to go even faster."), ""));
        all.add(new Tip(Topic.STRONG, "limit", "minecraft:anvil", L.t("Stats at their maximum?"),
                L.t("Type /limitbreak: your stats can grow again. It asks for money and materials, so keep some."), ""));
        all.add(new Tip(Topic.STRONG, "stock", "minecraft:barrel", L.t("Stats full? Keep the orbs"),
                L.t("Your TP have a limit too: 10T today. Once full, orbs cannot be traded: put them in a vault, they fill your next limit break at once."),
                "vault"));
        all.add(new Tip(Topic.STRONG, "form", "minecraft:nether_star", L.t("Train with your form on"),
                L.t("The mastery of a form grows while you wear it. The more you master it, the stronger it is and the less Ki it costs."), ""));
        all.add(new Tip(Topic.STRONG, "whis", "minecraft:end_crystal", L.t("Divine forms: go see Whis"),
                L.t("After the Daima Saga, only his lessons fill the mastery of divine forms. Right-click him, then open DIVINE MASTERY."),
                "whistraining"));
        all.add(new Tip(Topic.STRONG, "worm", "minecraft:slime_ball", L.t("A worm before you train"),
                L.t("The worm Medi-Bug gives 50% more form mastery for 15 minutes. Eat it just before a long session. It also works for the lessons of Whis."), ""));
        all.add(new Tip(Topic.STRONG, "masters", "minecraft:enchanted_book", L.t("Learn from the Masters"),
                L.t("Summon old villains on a survival server with /enemys: each win gives Villain Points, to spend with the Masters on techniques."), "masters"));
        all.add(new Tip(Topic.STRONG, "sides", "minecraft:paper", L.t("Side quests come back"),
                L.t("Some characters give side quests that come back every day. Many of them wait for you at the Masters."), "warp masters"));
        all.add(new Tip(Topic.STRONG, "chamber", "minecraft:quartz_block", L.t("After your last rebirth"),
                L.t("The Time Chamber trains form mastery past its limit. ESC > Time Chamber shows what you still need."), ""));
        all.add(new Tip(Topic.STRONG, "mark", "minecraft:totem_of_undying", L.t("One or the other"),
                L.t("The Majin Mark and the Kaioshin's Blessing both make you stronger, but they do not add up. Read the two texts before you pay."), ""));
        all.add(new Tip(Topic.STRONG, "wish", "minecraft:fire_charge", L.t("Make a wish"),
                L.t("Gather the seven Dragon Balls: Shenron grants you one wish. They return to the world 30 minutes later."), "dragonballs"));
        all.add(new Tip(Topic.STRONG, "god", "minecraft:blaze_powder", L.t("God form, even alone"),
                L.t("At the Masters, a character does the God ritual with you. With five other players, you can also do it together: ask in the chat."), "warp masters"));
        all.add(new Tip(Topic.STRONG, "charges", "minecraft:smithing_table", L.t("Put charges on your armor"),
                L.t("Place a charge next to an armor piece in a crafting grid: it makes you stronger. Careful, /chargeclear removes charges and does not give them back."), ""));
        all.add(new Tip(Topic.STRONG, "rebirth", "minecraft:egg", L.t("Before a rebirth"),
                L.t("It resets your stats, your limit breaks, your sagas, your forms and your mastery. Keep money and orbs aside first: you climb back much faster."), ""));
        // Money
        all.add(new Tip(Topic.MONEY, "tournament", "minecraft:gold_ingot", L.t("The first fight pays most"),
                L.t("In the Money Tournament, each fight pays 75% of the one before. After 24 hours the count resets and it pays fully again."), ""));
        all.add(new Tip(Topic.MONEY, "earn", "minecraft:emerald_block", L.t("Where the money is"),
                L.t("To the same question, players always answer: dungeons with a team, the Money Tournament and fishing."), "dungeon"));
        all.add(new Tip(Topic.MONEY, "keys", "minecraft:tripwire_hook", L.t("Keys you do not open"),
                L.t("Many players buy Daily Crate Keys. When you are short of a limit break, sell yours on the market."), "market"));
        all.add(new Tip(Topic.MONEY, "market", "minecraft:emerald", L.t("Look before you sell"),
                L.t("Open the market and search for your item: you see what the others ask for it."), "market"));
        all.add(new Tip(Topic.MONEY, "stash", "minecraft:chest", L.t("Empty your stash"),
                L.t("What you buy on the market waits for you in the stash. It is not in your inventory until you take it."), "market stash"));
        all.add(new Tip(Topic.MONEY, "planets", "minecraft:diamond_ore", L.t("Planets are full of ore"),
                L.t("Destroy a planet with your Ki: its resources go to your inventory. Your saga decides which ones you can break: if your shots do nothing, try another."), ""));
        all.add(new Tip(Topic.MONEY, "fish", "minecraft:fishing_rod", L.t("Fishing pays"),
                L.t("Yajirobe buys your fish and gives orders every day. Aquarion, Pelagia and Glacia are fishing planets: stand in a circle and right-click."), "fishbook"));
        all.add(new Tip(Topic.MONEY, "call", "minecraft:note_block", L.t("A bonus while you talk"),
                L.t("Link your account with /discord link, then stay in a voice call of their Discord while you play: +5% TP and +5% dungeon money."), ""));
        // Fights
        all.add(new Tip(Topic.FIGHT, "invasion", "minecraft:bell", L.t("Save the palace"),
                L.t("When the chat says that Enma's palace is invaded, type /invasion: everyone defends it together."), ""));
        all.add(new Tip(Topic.FIGHT, "dungeon", "minecraft:iron_door", L.t("Dungeons are easier together"),
                L.t("The chat says when someone opens one: you can join it. Ask in the chat, many players look for a team."), "dungeon"));
        all.add(new Tip(Topic.FIGHT, "zones", "minecraft:magma_block", L.t("Watch the ground"),
                L.t("Dungeon bosses mark danger zones before they strike. Leave the zone first, hit after."), ""));
        all.add(new Tip(Topic.FIGHT, "rift", "minecraft:ender_eye", L.t("Time rifts: on the hour"),
                L.t("They open at every full hour. In a BEAM CLASH, right-click once per pass, when the marker is in the window."),
                "warp timerifts"));
        all.add(new Tip(Topic.FIGHT, "dummy", "minecraft:target", L.t("Practice on a dummy"),
                L.t("At the Combat Training, Gohan gives lessons: Shift + right-click him. Do the same on your dummy to set it up."),
                "warp combattraining"));
        all.add(new Tip(Topic.FIGHT, "flare", "minecraft:glowstone_dust", L.t("Solar Flare, your first friend"),
                L.t("It stuns enemies for a few seconds, enough to hit or to heal. Krillin teaches it: do his side quest Mountain Training, in the Saiyan Saga."), ""));
        all.add(new Tip(Topic.FIGHT, "ant", "minecraft:honey_bottle", L.t("The ant saves lives"),
                L.t("The ant Medi-Bug gives back 85% of your health, Ki and stamina, every 48 seconds. Not against players."), ""));
        all.add(new Tip(Topic.FIGHT, "arrive", "minecraft:shield", L.t("Safe when you arrive"),
                L.t("After a teleport, you are protected for a moment: use it to look around. It ends as soon as you attack."), ""));
        all.add(new Tip(Topic.FIGHT, "bosses", "minecraft:wither_skeleton_skull", L.t("Strange parts are worth keeping"),
                L.t("A brain, a chip, a seal: these items summon bosses. This page says which ones go together."), "bosses"));
        // Space
        all.add(new Tip(Topic.SPACE, "top", "minecraft:firework_rocket", L.t("Reach space"),
                L.t("Fly to the very top of a survival world. Touch a planet to land on it."), ""));
        all.add(new Tip(Topic.SPACE, "helmet", "minecraft:turtle_helmet", L.t("Breathe up there"),
                L.t("Bulma's Space Suit is in the dungeon shop: its helmet keeps your oxygen, and the suit makes you fly faster up there."),
                "dungeonshop"));
        all.add(new Tip(Topic.SPACE, "radar", "minecraft:compass", L.t("The Astro Radar"),
                L.t("Right-click it in space: pick a planet, press TRACK and follow the arrow. Upgraded, it also shows the resources of planets."), ""));
        all.add(new Tip(Topic.SPACE, "kaioken", "minecraft:redstone", L.t("Kaioken, just for the shot"),
                L.t("To destroy a planet, turn Kaioken on right before you fire and off right after: you keep its power and lose much less health."), ""));
        all.add(new Tip(Topic.SPACE, "mine", "minecraft:iron_pickaxe", L.t("Where to mine"),
                L.t("Big Gete Star has every ore except coal, even ancient debris. For coal, go to Vampa."), ""));
        all.add(new Tip(Topic.SPACE, "super", "minecraft:orange_dye", L.t("Super Dragon Balls"),
                L.t("After the Daima Saga, seven giant ones float in the galaxy, only for you. Fly through one to take it. One wish every seven days."), "dragonballs"));
        all.add(new Tip(Topic.SPACE, "nimbus", "minecraft:white_wool", L.t("A free cloud to ride"),
                L.t("Talk to Korin at the Masters: he gives you a nimbus. Press R on it to dash."), "warp masters"));
        // With this mod
        all.add(new Tip(Topic.MOD, "dash", "minecraft:clock", L.t("What do I do now?"),
                L.t("The dashboard shows what is ready: Mental Training, time rifts, Money Tournament. One click takes you there."), "zmpudash"));
        all.add(new Tip(Topic.MOD, "auto", "minecraft:hopper_minecart", L.t("Chores done for you"),
                L.t("Smelt, craft blocks, sell, tidy chests, fill vaults: it is all on this page."), "zmpuauto"));
        all.add(new Tip(Topic.MOD, "presets", "minecraft:armor_stand", L.t("One key, full power"),
                L.t("A form preset puts on your form, your Kaioken, your Ki and your outfit together. Give it a key."), "zmpuform"));
        return all;
    }
}
