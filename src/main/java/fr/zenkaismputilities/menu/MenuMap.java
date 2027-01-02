package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import java.util.List;

/**
 * Where each setting is shown: seven Dragon Balls, a few functions in each, and the settings of each function. A setting is named by its
 * identifier, which starts with the number of its former tab: the favourites of the players depend on it.
 */
public final class MenuMap {
    private MenuMap() {}

    public static final int BALLS = 7;
    /** Items & money. */
    static final int ITEMS = 4;
    public static final int[][] ORDER = {{1, 2, 3, 4, 5, 6, 7}};
    static final String FORMS = "forms", SPELLS = "spells", NEWS = "news", KEYS = "keys";

    private static final String[] ICONS = {"combat", "view", "adventure", "items", "style", "chat", "settings"};

    /**
     * @param main   the first setting gives the switch or the value of the row; otherwise, the row counts what is on
     * @param live   its settings are seen at once: they open on the side, without darkening the game
     * @param fields fields of Settings to put back on a reset. With a "!": only by the reset of the function itself, never by the one of
     *               the whole ball (lists, layout, password)
     */
    record Fn(String id, String icon, String name, String phrase, boolean main, boolean live, String fields, List<String> settings) {}

    record Ball(String name, String phrase, List<Fn> functions) {}

    /** Icon of a ball, from 1 to 7: the one chosen by the player, otherwise the original one. */
    public static String icon(int ball) {
        return Settings.get().look.tabIcons.getOrDefault("ball" + ball,
                ZenkaiSMPUtilities.ID + ":textures/gui/menu/" + ICONS[ball - 1] + ".png");
    }

    public static void icon(int ball, String icon) {
        Settings.get().look.tabIcons.put("ball" + ball, icon);
    }

    /** The balls in the order of the player. */
    public static List<Integer> order() {
        return MenuLogic.clean(List.of(Settings.get().menu.ballOrder), ORDER).get(0);
    }

    public static String name(int ball) {
        return balls().get(ball - 1).name();
    }

    /** Name of a favourite on its narrow row of the home page: shorter for those shown from the start. */
    static String brief(ConfigRows.Entry entry) {
        return switch (entry.id()) {
            case "4:Tournament teleport" -> L.t("Tournaments");
            case "4:Leave finished dungeons" -> L.t("Leave dungeons");
            case "4:Join my party" -> L.t("Follow my party");
            case "4:Join my clan" -> L.t("Follow my clan");
            default -> entry.label();
        };
    }

    /** The ball that receives a setting missing from the map, from the number of its former tab. */
    static int home(int tab) {
        return switch (tab) {
            case ConfigTabs.COMBAT -> 1;
            case 0, 1 -> 2;
            case 4 -> 3;
            case 6 -> 4;
            case 9, ConfigTabs.SKINS -> 5;
            default -> tab == 7 ? 6 : 7;
        };
    }

    private static Fn one(String id, String icon, String name, String phrase, String fields, String... settings) {
        return new Fn(id, "minecraft:" + icon, name, phrase, true, false, fields, List.of(settings));
    }

    private static Fn many(String id, String icon, String name, String phrase, String fields, String... settings) {
        return new Fn(id, "minecraft:" + icon, name, phrase, false, false, fields, List.of(settings));
    }

    private static Fn live(Fn fn) {
        return new Fn(fn.id, fn.icon, fn.name, fn.phrase, fn.main, true, fn.fields, fn.settings);
    }

    static List<Ball> balls() {
        return List.of(combat(), view(), adventure(), items(), style(), chat(), settings());
    }

    private static Ball combat() {
        return new Ball(L.t("Combat"), L.t("Lock-on, spells, forms, flight"), List.of(
                one("lock", "ender_eye", "Lock-on", L.t("Keeps your target, then the next one"), "lockKey lockNext lockKeep lockHold lockHoldMs",
                        "4:Reliable lock-on", "4:Next target", "4:Stay locked", "4:Hold to unlock", "4:Hold time"),
                one("fast", "blaze_powder", "Fast spell", L.t("One flick casts a spell"),
                        "spellStyle spellPaint spellSize spellOpacity spellFlick spellInstant spellClick !spellColors",
                        "13:Fast spell key", "11:Fast spell key", "13:Fast spell control", "13:Fast spell wheel size", "13:Fast spell style",
                        "13:Fast spell colors", "13:Choose my colors", "13:Color of each spell", "13:Flick length", "13:Fast spell wheel opacity"),
                one(FORMS, "nether_star", L.t("Form presets"), L.t("Presets, and the look of your form"), "",
                        "13:My form presets", "13:Form appearance", "13:Base form", "13:Next form preset", "13:Forms menu key"),
                one(SPELLS, "enchanted_book", L.t("Spell presets"), L.t("Your 8 spells in one click"), "",
                        "13:My spell presets", "13:Next spell preset", "11:Next spell preset"),
                one("flight", "feather", L.t("Stable flight"), L.t("You no longer lose height"), "stableFlight stableMode stableHold",
                        "4:Stable flight", "4:Stable in", "4:Stable flight key", "11:Stable flight key", "4:Hold the flight key"),
                one("follow", "ender_pearl", L.t("Follow teleport"), L.t("To the enemy you sent flying"), "followMode", "4:Follow teleport"),
                one("ki", "fire_charge", L.t("Ki blast on right click"), L.t("With a senzu in your left hand"), "senzuClick",
                        "13:Right click with a senzu"),
                one("stats", "experience_bottle", L.t("Stats to the max"), L.t("Shift + click on the + of a stat"), "statMax",
                        "4:Stats to the max"),
                one("smooth", "slime_ball", L.t("Smooth fights"), L.t("Nothing shakes your view"), "smoothFights", "0:Smooth fights"),
                one("mental", "bell", "Mental training", L.t("Alert, and a new one by itself"), "mentalAlert mentalAgain",
                        "4:Mental training alert", "4:Restart mental training")));
    }

    private static Ball view() {
        return new Ball(L.t("View & screen"), L.t("Camera, zoom, interface, auras"), List.of(
                one("quality", "spyglass", L.t("Fluid or Pretty"), L.t("FPS or beauty, as your PC allows"), "", "1:Fluid or Pretty"),
                live(one("camera", "spyglass", L.t("Mod camera"), L.t("Shift lock, framing, FOV"),
                        "cameraModule enabled mode profiles alignBody lockView gameViewLock",
                        "0:Mod camera", "0:Shift lock", "0:Mode", "0:Zoom", "0:Lower by", "0:Sideways", "0:FOV", "0:Body follows camera",
                        "0:F5 view lock", "0:Responsiveness", "0:Never force my F5", "11:Camera mode key", "0:Reset this mode")),
                one("steady", "anvil", L.t("Steady camera"), L.t("Still when you walk or take a hit"), "steadyCamera", "0:Steady camera"),
                one("hearing", "note_block", L.t("First person sound"), L.t("F5 as loud as first person"), "hearFromHead", "0:First person sound"),
                live(one("zoom", "ender_eye", "Zoom", L.t("OptiFine zoom and mouse wheel"),
                        "zoomPower zoomStep zoomLocked zoomNeedsCtrl zoomFromFirst invertZoom",
                        "0:Strength", "11:OptiFine zoom key", "0:Zoom speed", "0:Zoom lock", "0:Zoom needs key", "0:Zoom out of first person",
                        "0:Invert zoom", "11:Zoom key")),
                one("free", "compass", L.t("Free view"), L.t("Look around without turning"), "freeViewToggle gameFreeView",
                        "0:Free view", "11:Free view key"),
                one("photo", "painting", L.t("Photo mode"), L.t("No interface, free camera"), "",
                        "11:Photo mode key", "12:Preview outfit in photo mode"),
                one("acts", "jukebox", L.t("Emotes"), L.t("Seen by the players of the mod"), "emoteOthers emoteView stance",
                        "12:Emotes menu", "12:Base pose", "12:Emotes of the others", "12:Third person for my emotes"),
                live(one("editor", "item_frame", L.t("Interface editor"), L.t("Move and resize everything"),
                        "hudScale hudOpacity !hotbarVertical !layout !zones",
                        "1:Move & resize elements", "1:Interface profiles", "1:All elements size", "1:Interface opacity", "1:Hotbar 1-9",
                        "1:Preset: bar left, chat right")),
                many("elements", "apple", L.t("On-screen elements"), L.t("Hearts, food, quests, mastery"),
                        "#shown masteryBar hideFlightIcon hideStoryQuest hideSideQuest hideMissionsHint hideMissionsBook",
                        "1:Chat", "1:Health hearts", "1:Armor bar", "1:Food bar", "1:XP bar", "1:Mastery bar", "1:Flight icon", "1:Story Quest",
                        "1:Side Quest", "1:Press O reminder", "1:Missions book"),
                many("names", "name_tag", L.t("Names, tags and titles"), L.t("Above the players"), "hideOwnName hideNames hideTags hideTitles",
                        "1:Hide my own name", "1:Players' names", "1:Players' tags", "1:Players' titles"),
                live(many("auras", "glowstone_dust", "Auras", L.t("Stones, dust, Kaioken, trails"),
                        "hideAuraRocks hideAuraDust hideOwnAura hideFlightAura hideKaiokenTint hideKaiokenAura flightTrail",
                        "1:Hide aura stones", "1:Hide aura dust", "1:Hide my aura", "1:Hide my aura in flight", "1:Kaioken: no red skin",
                        "1:Kaioken: no aura", "1:Flight trails")),
                live(one("weapons", "iron_hoe", L.t("Ki weapons"), L.t("Their size in first person"), "kiWeaponView", "1:Ki weapons")),
                one("announce", "goat_horn", L.t("On-screen announcements"), L.t("Smaller, or see-through"),
                        "announceScale announceAlpha announceCombat",
                        "1:Announcement size", "1:Announcement opacity", "1:Only in combat"),
                one("window", "glass_pane", L.t("Window"), L.t("Borderless: fast Alt+Tab"), "borderless borderlessHdr",
                        "1:Borderless", "1:HDR friendly")));
    }

    private static Ball adventure() {
        return new Ball(L.t("Adventure"), L.t("Time rifts, dungeons, sagas"), List.of(
                one("dash", "filled_map", L.t("Dashboard"), L.t("Your timers, your gains per hour"),
                        "dashPanel dashTimers dashMoney dashTp dashMastery timerPanels", "4:Dashboard", "4:Dashboard on screen", "4:Dashboard key",
                        "4:Timer: Money Tournament", "4:Timer: Time rift", "4:Timer: Mental Training", "4:Timer: Christmas", "4:Timer: Dragon Balls"),
                many("rifts", "clock", L.t("Time rifts"), L.t("Window, tickets, trip back"),
                        "riftPopup riftTicketAsk senzuAsk senzuMin riftReturn riftAutoExit riftBlack riftDelayMs riftExitDelayMs",
                        "4:Time rift window", "4:Confirm rift tickets", "4:Check my Senzu Beans", "4:Senzu Beans needed", "4:Back to time rifts",
                        "4:Automatic /exit", "4:Loading screen",
                        "4:Return delay", "4:/exit delay"),
                many("dungeons", "iron_bars", L.t("Dungeons"), L.t("Leave alone, join your group"),
                        "dungeonExit dungeonExitDelayMs dungeonParty dungeonClan !dungeonCode",
                        "4:Leave finished dungeons", "4:Dungeon exit delay", "4:Join my party", "4:Join my clan", "4:Dungeon password"),
                one("party", "cake", "DMZ party", L.t("Kept from one lobby to the next"), "partyKeep", "4:Keep my party"),
                many("fights", "golden_sword", L.t("Tournaments and fights"), L.t("Alert, and a teleport to the NPC"),
                        "fightAlert fightPopup fightTravel",
                        "4:Fight alert", "4:Tournament teleport"),
                one("sagas", "book", L.t("Sagas"), L.t("One quest after the other"), "sagaChain sagaButton sagaPause",
                        "4:Saga quests in a row", "4:Button in the quest menu", "4:Pause before a quest"),
                one("planets", "magma_block", L.t("Destroyed planets"), L.t("Your history and its loot"), "planetTracker",
                        "4:Destroyed planets", "4:Planet tracker"),
                one("dragon", "honeycomb", "Dragon Balls", L.t("Where they are, and an arrow"), "dragonTrack",
                        "4:Dragon Balls", "4:Dragon Ball arrow"),
                one("lobby", "map", L.t("Better lobby map"), L.t("Favorite and last NPCs"), "lobbyMapExtras", "2:Better lobby map"),
                one("night", "golden_carrot", L.t("Keep /nv after a teleport"), L.t("Sent again when it is lost"), "nightKeep",
                        "4:Keep /nv after a teleport")));
    }

    private static Ball items() {
        return new Ball(L.t("Items & money"), L.t("Selling, crafting, chests, vaults"), List.of(
                new Fn("auto", ToolsScreen.ICON, L.t("Auto menus"), L.t("All the automated menus in one place"), true, false, "",
                List.of("6:Auto menus")),
                one("sell", "gold_ingot", L.t("Auto sell"), L.t("Your items to /ah, lot after lot"), "marketButton",
                        "6:Sell", "4:Auto sell button in /ah"),
                one("buy", "emerald", L.t("Confirm big purchases"), L.t("Asks before a high price"), "buyAsk buyAskFrom",
                        "4:Confirm big purchases", "4:Confirm from this price"),
                many("prices", "sunflower", L.t("Usual prices"), L.t("On each item, and in the chat"), "priceTip priceBargains",
                        "4:Usual price of items", "4:Mark the bargains"),
                one("pay", "gold_nugget", L.t("Short amounts in /pay"), L.t("10m, 1.5b: written in full for you"), "payShort",
                        "4:Short amounts in /pay"),
                many("listings", "paper", L.t("Auction house listings"), L.t("In the chat: colors, alerts"), "listingColors listingRepeats",
                        "7:Items and price alerts", "7:Real item colors", "7:Group repeated listings"),
                one("workshop", "crafting_table", L.t("Workshop"), L.t("Smelt, blocks, recipes, chests"), "autoBlocks oneWayBlocks blockButton chestButton",
                        "4:Smelt, blocks, recipes", "6:Smelt", "6:Blocks", "6:Recipes", "6:Chests", "4:Automatic blocks", "4:Glowstone and quartz in everything",
                        "4:Buttons on crafting tables", "4:Button on chests"),
                one("keycraft", "tripwire_hook", "Keycraft", L.t("Keys, made from your chests"), "", "4:Keycraft"),
                many("chests", "chest", L.t("Tidy chests"), L.t("A button, or by themselves"), "sortButton chestSort",
                        "4:Sort button on chests", "4:Sort chests by themselves"),
                one("vaults", "ender_chest", "Vaults", L.t("Filled and emptied for you"), "vaultButton vaultBack",
                        "4:Auto vault", "4:Empty a vault into a chest", "4:Back to vaults"),
                one("keep", "nether_star", L.t("Favorite items"), L.t("The items you can no longer drop"), "",
                        "4:Favorite items", "11:Favorite item"),
                one("drop", "hopper", L.t("Auto drop"), L.t("The items you never want to keep"), "", "4:Auto drop"),
                one("hand", "cooked_beef", L.t("Refill my hand"), L.t("A new stack when it runs out"), "handRefill handTotal",
                        "4:Refill my hand", "4:Total on the item"),
                one("farm", "wheat", L.t("Farm in the background"), L.t("It goes on in another window"), "farmFocus",
                        "4:Farm in the background")));
    }

    private static Ball style() {
        return new Ball(L.t("My style"), L.t("Wardrobe, HD skins, themes"), List.of(
                one("wardrobe", "armor_stand", L.t("Wardrobe"), L.t("Try every armor and cosmetic"), "", "12:Wardrobe"),
                one("body", "ink_sac", L.t("Tattoos and beard"), L.t("Scars, tattoos, beard, height, shoulders"), "bodyOthers",
                        "12:Tattoos and beard", "12:Tattoos of the others"),
                one("slots", "player_head", L.t("Character slots"), L.t("Whole characters, side by side"), "", "12:Character slots"),
                one("outfits", "leather_chestplate", L.t("Outfit presets"), L.t("Your outfits in one click"), "",
                        "12:My presets", "11:Next skins preset", "12:Reset skins"),
                one("hd", "diamond_chestplate", L.t("HD skins"), L.t("Armors, capes, weapons"), "armorsHd", "12:All armors in HD"),
                one("champa", "purple_dye", L.t("Champa instead of Beerus"), L.t("With the Beerus armor on"), "champaSkin",
                        "12:Champa instead of Beerus"),
                many("doom", "green_wool", L.t("Doctor Doom capes"), L.t("Mask and hood"), "doomNoMask doomHoodDown",
                        "12:Hide my mask", "12:Hood down"),
                one("horns", "nether_wart", L.t("Horns without the circlet"), L.t("With the Darkness Crown"), "hornsOnly",
                        "12:Horns without the circlet"),
                one("majin", "pink_dye", L.t("Majin hair"), L.t("For male Majins too"), "majinHair", "12:Hair for male Majins"),
                one("senzuwarma", "bread", "Senzuwarma", L.t("The senzu becomes a shawarma"), "senzuwarmaPick", "12:Senzuwarma"),
                many("limbs", "bone", L.t("Hidden body parts"), L.t("Arms and legs"), "hiddenLimbs",
                        "12:Right arm", "12:Left arm", "12:Right leg", "12:Left leg"),
                many("looks", "brush", L.t("Themes, sounds, icons"), L.t("The look of the mod"), "menuClear",
                        "9:Themes", "9:See-through menus", "9:Sounds", "9:Icons")));
    }

    private static Ball chat() {
        return new Ball("Chat", L.t("Tabs, emotes, filter"), List.of(
                one("tabs", "oak_sign", L.t("Chat tabs"), L.t("Clan, messages, party"), "chatTabs !tabs", "7:Chat tabs", "7:Show the tabs"),
                one("emotes", "sunflower", L.t("Emote bar"), L.t("Above the typing line"), "emoteBar emoteOpacity",
                        "7:Emote bar", "7:Edit the emote bar", "7:Reset the emote order"),
                one("mention", "note_block", L.t("Sound alert"), L.t("Your name, or your words"), "mentionAlert mentionName",
                        "7:Sound alert", "7:Words and sound of the alert"),
                one("filter", "barrier", L.t("Chat filter"), L.t("Swear words become ***"), "chatFilter", "7:Chat filter"),
                one("ads", "bell", L.t("Server announcements"), L.t("Hide those you want"), "hideChatWarning !hiddenAds",
                        "7:Server announcements", "7:Chat warning banner"),
                one("ignored", "cobweb", L.t("Ignored players"), L.t("Their messages are hidden"), "ignoreOn",
                        "7:Hide their messages", "7:Ignored list"),
                one("history", "clock", L.t("History and time"), L.t("A longer chat, never lost"), "chatHistory chatTime keepChat saveChat",
                        "7:Messages kept", "7:Time of the messages", "7:Keep the chat between lobbies", "7:Keep the chat after closing the game",
                        "7:Erase the saved chat")));
    }

    private static Ball settings() {
        return new Ball(L.t("Settings"), L.t("Wheel, keys, language, help"), List.of(
                one("wheel", "compass", L.t("Shortcut wheel"), L.t("Your commands, one flick away"), "wheelClick wheelHomes wheelLeftBack !wheels",
                        "2:Edit shortcuts", "2:Wheels from before 3.1", "11:Shortcut wheel key", "2:Wheel control", "2:List of my homes", "2:Left click goes back",
                        "11:Add a wheel", "11:Delete a wheel"),
                one("wheelLook", "glow_item_frame", L.t("Look of the wheel"), L.t("Style, colors, size, sound"),
                        "wheelStyle wheelColors wheelRadius wheelAllOpacity wheelAnimation wheelSound",
                        "2:Wheel style", "2:Wheel colors", "2:Choose my colors", "2:Size", "2:Opacity", "2:Animation", "2:Sound"),
                one(KEYS, "tripwire_hook", L.t("Keybinds"), L.t("All the keys of the mod"), "azertyKeys",
                        "11:Key of this menu", "11:Close the game now", "4:AZERTY keys"),
                one("pages", "book", L.t("Wheel changes the page"), L.t("In the server menus"), "pageWheel", "4:Wheel changes the page"),
                many("join", "ender_eye", L.t("Connection and pack"), L.t("Auto join, textures, trophies"), "autoJoin keepPack trophyAuto",
                        "4:Auto join server", "4:Keep the server pack", "4:Read my trophies"),
                one("sleep", "black_bed", L.t("Sleep mode"), L.t("Farm behind another window"), "sleepButton", "4:Sleep mode button"),
                one("break", "bread", L.t("Senzuwarma break"), L.t("Stretch every two hours"), "senzuBreak senzuBreakHours",
                        "4:Senzuwarma break", "4:Time between breaks"),
                one("reminders", "clock", L.t("My reminders"), L.t("Your text, when you want it"), "!reminders", "4:My reminders"),
                many(NEWS, "poppy", L.t("News and help"), L.t("Tips, tutorial, features, the author"), "updateNotice",
                        "5:What's new", "5:Guide", "5:Tutorial", "5:All the features", "5:Tell me about new versions", "5:Copy my Discord name",
                        "5:Copied! See you on Discord"),
                one("language", "globe_banner_pattern", L.t("Language"), L.t("Language of the mod's menus."), "", "5:Language"),
                one("profile", "player_head", L.t("Profile"), L.t("Simple, Combat or Complete"), "", "5:Profile"),
                one("motion", "firework_rocket", L.t("Menu animations"), L.t("Full, reduced or instant"), "menuMotion", "5:Menu animations"),
                one("bug", "spider_eye", L.t("Report a bug"), L.t("A text to paste on Discord"), "", "5:Report a bug"),
                many("reset", "tnt", L.t("Start over"), L.t("Keys, favorites, or everything"), "",
                        "11:Reset keys", "5:Reset favorites", "5:Reset ALL the mod")));
    }
}
