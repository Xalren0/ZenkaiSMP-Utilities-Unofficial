package fr.zenkaismputilities.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.Zoom;
import fr.zenkaismputilities.chat.AdLogic;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.chat.MentionLogic;
import fr.zenkaismputilities.chat.TabLogic;
import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.craft.CraftBook;
import fr.zenkaismputilities.hud.HudProfiles;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.market.BuyLogic;
import fr.zenkaismputilities.market.ListingBook;
import fr.zenkaismputilities.market.MarketLogic;
import fr.zenkaismputilities.market.SellLogic;
import fr.zenkaismputilities.market.SellSort;
import fr.zenkaismputilities.menu.MenuLogic;
import fr.zenkaismputilities.menu.MenuMap;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.spell.SpellLogic;
import fr.zenkaismputilities.travel.DungeonLogic;
import fr.zenkaismputilities.travel.HomeLogic;
import fr.zenkaismputilities.travel.LobbyMap;
import fr.zenkaismputilities.travel.RiftLogic;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.wardrobe.LimbLogic;
import fr.zenkaismputilities.wardrobe.LookLogic;
import fr.zenkaismputilities.wardrobe.Looks;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wheel.WheelSkin;
import fr.zenkaismputilities.wheel.Wheels;
import fr.zenkaismputilities.world.DragonLogic;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

public final class Settings {
    public static final double MIN_DISTANCE = 0.8, MAX_DISTANCE = 60.0;
    public static final int MAX_SHORTCUTS = 8;
    public static final int MAX_WHEELS = 20;
    public static final int MAX_NOTE = 100;
    /** Chat tabs of the player's choice, on top of All. */
    public static final int MAX_TABS = 4, MAX_TAB_NAME = 16;
    public static final int MIN_HISTORY = 100, MAX_HISTORY = 3000;
    /** Items chosen for the sale announcements, and price alerts. */
    public static final int MAX_LISTINGS = 200;

    public static final class Profile {
        public double distance, screenPos, fov, smoothing, side;

        public Profile() {}

        Profile(double distance, double screenPos, double fov, double smoothing) {
            this.distance = distance;
            this.screenPos = screenPos;
            this.fov = fov;
            this.smoothing = smoothing;
        }
    }

    /** Interface element: offset (fraction of the screen), size, anchor. */
    public static final class Element {
        public double dx, dy, scale = 1.0, alpha = 1.0;
        public boolean hidden;
        public int anchor = -1;
    }

    /** Saved interface: code is the text to share (HudProfiles). */
    public static final class HudProfile {
        public String name, code;

        public HudProfile() {}

        public HudProfile(String name, String code) {
            this.name = name;
            this.code = code;
        }
    }

    /** Erased area, in interface pixels relative to an anchor point. */
    public static final class Zone {
        public double ax, ay, x, y, w, h;

        public Zone() {}

        public Zone(double ax, double ay, double x, double y, double w, double h) {
            this.ax = ax;
            this.ay = ay;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    public static final class Shortcut {
        public String label, command, icon;

        public Shortcut() {}

        public Shortcut(String label, String command, String icon) {
            this.label = label;
            this.command = command;
            this.icon = icon;
        }
    }

    /** Skin preset: slot of PresetLogic, then identifier; empty to wear nothing. */
    public static final class SkinPreset {
        public String name;
        public Map<String, String> slots = new HashMap<>();

        public SkinPreset() {}

        public SkinPreset(String name) {
            this.name = name;
        }
    }

    /** Technique preset: the identifier of each of the 8 DragonMineZ slots; empty to leave it alone. */
    public static final class SpellPreset {
        public String name;
        public List<String> slots = new ArrayList<>();

        public SpellPreset() {}

        public SpellPreset(String name) {
            this.name = name;
        }
    }

    /** Recipe saved by the player (CraftBook): nine slots and a result, written the way the game writes an item. */
    public static final class SavedRecipe {
        public String result = "";
        public List<String> grid = new ArrayList<>();
        /** Also crafted by itself when the inventory is full. */
        public boolean auto;
    }

    /** Wanted price for a single item. item: its name, or "~" and a word for every name that contains it. */
    public static final class PriceAlert {
        public String item;
        public long price;

        public PriceAlert() {}

        public PriceAlert(String item, long price) {
            this.item = item;
            this.price = price;
        }
    }

    /** Ignored player: the uuid is missing when they were not in the tab list. */
    public static final class Ignored {
        public String name, uuid, note = "";

        public Ignored() {}

        public Ignored(String name, String uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }

    /** Chat tab. name null: original name, in the player's language. kinds: names of TabLogic.Kind. */
    public static final class ChatTab {
        public String name;
        public List<String> kinds = new ArrayList<>();

        public ChatTab() {}

        public ChatTab(String name, String... kinds) {
            this.name = name;
            this.kinds.addAll(List.of(kinds));
        }
    }

    public String language = "en";
    // display
    public boolean borderless;
    public boolean borderlessHdr = true;
    /** On-screen banners: size, opacity, and only in combat or all the time. */
    public double announceScale = 1.0, announceAlpha = 1.0;
    public boolean announceCombat = true;
    // time rift
    public boolean riftReturn = true;
    /** Window when a time rift opens (RiftCall). */
    public boolean riftPopup = true;
    /** Confirmation before spending a time rift ticket. */
    public boolean riftTicketAsk = true;
    public String riftCommand = "/warp timerifts";
    public boolean riftBlack = true;
    /** /exit sent automatically after a win, with its delay. */
    public boolean riftAutoExit = false;
    public int riftExitDelayMs = 1000;
    /** -1: default value of the mod, which allows changing it in a future version. */
    public int riftDelayMs = -1;
    /** Escape in a vault goes back to the vault menu. */
    public boolean vaultBack = true;
    /** The farm autoclick goes on when the window is no longer in front (FarmFocus). */
    public boolean farmFocus = true;
    // chat
    /** Masks swear words with asterisks. */
    public boolean chatFilter = true;
    /** Kinds of server announcements hidden from the chat (AdLogic). Empty: everything is shown. */
    public List<String> hiddenAds = new ArrayList<>();
    /** Messages kept in the chat (100 in the game). */
    public int chatHistory = 1000;
    /** The chat stays after a lobby change. */
    public boolean keepChat = true;
    /** Local time in front of each message (ChatTime). */
    public boolean chatTime;
    /** Tabs above the open chat, and emote bar above the input. */
    public boolean chatTabs = true, emoteBar = true;
    public List<ChatTab> tabs = defaultTabs();
    /** Emotes seen in the chat, and how many times: the most common ones are in the bar. */
    public Map<String, Integer> emotes = new HashMap<>();
    public static final int MAX_EMOTES = 60;
    public static final double MIN_EMOTE_OPACITY = 0.1;
    /** Emotes of the bar chosen by the player, in their order; null: the most used ones. */
    public List<String> emotePick;
    public double emoteOpacity = 1;
    /** Switch of the ignore list: false shows their messages again without emptying the list. */
    public boolean ignoreOn = true;
    public List<Ignored> ignored = new ArrayList<>();
    // fights
    /** Letters of the keys requested in combat, matching the keyboard: -1 as long as the player chose nothing (KeyLogic.on), 0 no, 1 yes. */
    public int azertyKeys = -1;
    // alerts
    /** Banner when a fight becomes available again. */
    public boolean fightAlert = true;
    /** Same banner when the mental training becomes available again (MentalTimer). */
    public boolean mentalAlert = true;
    /** Mental training restarted automatically, with the opponents and difficulty of the last time. */
    public boolean mentalAgain;
    public List<String> mentalFoes = new ArrayList<>();
    public String mentalLevel = "";
    /** Money Tournament ready: question in the middle of the screen, or teleport without asking (MoneyTrip). */
    public boolean fightPopup = true, fightTravel;
    // dungeons
    /** /exit after the reward, and entry behind a member of the party or clan (Dungeons). */
    public boolean dungeonExit, dungeonParty, dungeonClan;
    /** DMZ party formed again when a lobby change or a dungeon lost it. */
    public boolean partyKeep = true;
    public int dungeonExitDelayMs = 1000;
    /** One press locks, a longer press unlocks (LockKey). */
    public boolean lockKey = true;
    /** Long press to unlock, and its duration; off, a simple press unlocks. */
    public boolean lockHold = true;
    public int lockHoldMs = 300;
    /** A short press with a locked target: the next target. */
    public boolean lockNext = true;
    /** The lock-on resumes by itself: transformed enemy, or the next one when the target is defeated. */
    public boolean lockKeep = true;
    /** DragonMineZ flight keeps its height in both modes (StableFlight). */
    public boolean stableFlight = false;
    /** Flight modes concerned: StableFlight.BOTH, COMBAT or SEARCH. */
    public int stableMode = 0;
    /** The stable flight key turns it off while held; otherwise each press turns it off or on. */
    public boolean stableHold = false;
    /** Character menu without the Zenkai card: the character follows the mouse, as in DragonMineZ (CharacterMenu). */
    public boolean freeCharacter;
    /** Password of private dungeons, in capitals like the server; empty: they are never joined. Never shown in the chat nor exported. */
    public String dungeonCode = "";
    public static final int MAX_CODE = 16;
    // menu
    /** Settings of the Favourites tab: "tab:English name" (ConfigScreen). At first, the recent automatic actions. */
    public List<String> favorites = defaultFavorites();
    private static final Map<String, String> MOVED = Map.ofEntries(
            Map.entry("0:Free view key", "11:Free view key"),
            Map.entry("0:Photo mode key", "11:Photo mode key"),
            Map.entry("0:Zoom key", "11:Zoom key"),
            Map.entry("0:Key to hold", "11:OptiFine zoom key"),
            Map.entry("2:Key", "11:Shortcut wheel key"),
            Map.entry("2:Fast spell key", "11:Fast spell key"),
            Map.entry("2:Add a wheel", "11:Add a wheel"),
            Map.entry("2:Delete a wheel", "11:Delete a wheel"),
            Map.entry("6:Auto drop", "4:Auto drop"),
            Map.entry("6:Favorite items", "4:Favorite items"),
            Map.entry("6:Auto vault", "4:Auto vault"),
            Map.entry("6:Keycraft", "4:Keycraft"),
            Map.entry("6:Planets", "4:Destroyed planets"),
            Map.entry("12:Beerus in HD", "12:All armors in HD"),
            Map.entry("2:Whole wheel", "2:Opacity"),
            Map.entry("4:Teleport window", "4:Tournament teleport"),
            Map.entry("4:Automatic teleport", "4:Tournament teleport"));
    /** End time of each wait, kept when the game is restarted. */
    public Map<String, Long> fightReady = new HashMap<>();
    // customisation
    /** Chosen theme (Theme), empty for the mod's own. A locked theme stays recorded but is not shown. */
    public String theme = "";
    /** "My colours" theme: top colour, bottom colour, and gradient from one to the other. */
    public int customA = 0xFF9C08, customB = 0xFF3D6E;
    public boolean customGradient;
    /** Themes unlocked per account, and trophy names: read from the server, never reset. */
    public Map<String, List<String>> themesOwned = new HashMap<>();
    public Map<String, String> themeNames = new HashMap<>();
    /** Chosen sounds (Sfx.Slot) and icons of the menu tabs; anything missing keeps its original value. */
    public Map<String, String> sounds = new HashMap<>(), tabIcons = new HashMap<>();
    /** The seven balls of the menu, in the order chosen by dragging them; empty: original order. */
    public List<Integer> ballOrder = new ArrayList<>();
    /** Animations of the menu: complete, reduced or none (Motion). */
    public int menuMotion;
    /** Order of the menu before the 3.0: no longer read, kept for a player who goes back to an older version. */
    public List<List<Integer>> menuOrder = new ArrayList<>();
    /** Order of the cards of Auto menus (ToolsScreen); empty: original order. */
    public List<Integer> toolOrder = new ArrayList<>();
    /** Volume of the mod sounds, from 0 to 1. */
    public double soundVolume = 1.0;
    /** Trophies requested from the server once per launch, without opening /trophies. */
    public boolean trophyAuto = true;
    /** Server resource pack kept loaded (ServerPack). The rest is recorded by the mod, never reset. */
    public boolean keepPack = true;
    public String packHash = "", packFile = "";
    /** True during a launch with the pack: if it stays so, the game did not get to the end. */
    public boolean packLoading;
    // chat alert
    /** Sound when another player writes the player's name (mentionName) or one of the chosen words. */
    public boolean mentionAlert, mentionName = true;
    public List<String> mentionWords = new ArrayList<>();
    // technique wheel
    /** Size, opacity and gesture distance of the technique wheel (SpellWheel). */
    public double spellSize = 1.0, spellOpacity = 0.85;
    /** Style (WheelSkin), and colours: 0 those of each technique, 1 menu theme, 2 my colours. */
    public int spellStyle = WheelSkin.CLASSIC, spellPaint;
    /** Colour chosen by the player for a technique, by DragonMineZ identifier: it goes before spellPaint. */
    public Map<String, Integer> spellColors = new HashMap<>();
    public int spellFlick = 60;
    /** The technique fires during the gesture; otherwise, on releasing the key. */
    public boolean spellInstant = true;
    /** The technique fires on left click, with the key held. Goes before spellInstant. */
    public boolean spellClick;
    // quests
    /** Chains the quests of the chosen saga, after an optional pause in seconds. Button in the quest menu. */
    public boolean sagaChain, sagaButton = true;
    public int sagaPause;
    /** Former pause (3 s by default): carried over once into sagaPause if the player had changed it, then empty. */
    public Integer sagaDelay;
    /** Saga followed per account, empty once finished. Never reset. */
    public Map<String, String> sagaFollow = new HashMap<>();
    // blocks
    /** Ingots to blocks as soon as the inventory is full (BlockEngine), and button above the crafting table. */
    public boolean autoBlocks, blockButton = true;
    /** Button above chests to count them in the workshop (ChestBook). */
    public boolean chestButton = true;
    /** Recipes of each account, never reset. */
    public Map<String, List<SavedRecipe>> recipes = new HashMap<>();
    /** Current form and its mastery in place of the experience bar (MasteryBar). */
    public boolean masteryBar;
    /** The player's own name, rank and title hidden in F5; those of others stay. */
    public boolean hideOwnName;
    /** Above all players: name, tag (rank and clan), title (NameTags). */
    public boolean hideNames, hideTags, hideTitles;
    // lobby map
    /** Favourites, last visited and stars on /lobbymap (LobbyMap). Neither list is ever reset. */
    public boolean lobbyMapExtras = true;
    public List<String> npcFavorites = new ArrayList<>(), npcRecent = new ArrayList<>();
    // planets
    /** History of destroyed planets (Planets), and the look of each planet seen in the galaxy (never reset). */
    public boolean planetTracker = true;
    public Map<String, String> planetStyles = new HashMap<>();
    // selling
    /** Sort of the sale menu (SellSort), its direction, and the "in stock" filter. */
    public int sellSort = SellSort.RECENT;
    public boolean sellReversed, sellStockOnly;
    // sale announcements (ListingBook)
    /** Real colours of names, and repetitions grouped on one line with a counter. */
    public boolean listingColors = true, listingRepeats = true;
    /** MarketLogic.ALL, HIDE or ONLY, and the items this choice applies to. */
    public int listingMode;
    public List<String> listingItems = new ArrayList<>();
    /** Sound when an item is listed at the wanted price or less. */
    public boolean listingAlert = true;
    public List<PriceAlert> priceAlerts = new ArrayList<>();
    /** Number of announcements seen for each item: sorts the list, never reset. */
    public Map<String, Integer> listingCounts = new HashMap<>();
    /** Item names seen in game with their colours, which the announcements do not write. */
    public List<String> itemColors = new ArrayList<>();
    // connection
    public boolean autoJoin;
    /** One chat line per launch when a newer version is out (UpdateNotice). */
    public boolean updateNotice = true;
    public String lastView;
    /** Skin presets per account (never reset), and the last one used. */
    public Map<String, List<SkinPreset>> skinPresets = new HashMap<>();
    /** Technique presets per account, and the last one equipped. */
    public Map<String, List<SpellPreset>> spellPresets = new HashMap<>();
    public String lastSpellPreset = "";
    /** Outfits seen in the server shops: shop, then outfit and price. Never cleared by a reset. */
    public Map<String, Map<String, String>> shopOutfits = new HashMap<>();
    /** Per account: skin chosen for each armour piece, and unlocked pieces (Looks). */
    public Map<String, Map<String, String>> armorLooks = new HashMap<>();
    public Map<String, Set<String>> armorUnlocked = new HashMap<>();
    /** Per account: body shown over the form (FormLook). */
    public Map<String, String> formLooks = new HashMap<>();
    public String lastPreset = "";
    /** beerusHd: joined armorsHd in the 3.0, no longer read. */
    public boolean beerusHd = true, armorsHd = true, champaSkin, doomNoMask, doomHoodDown;
    /** Look of the Senzu Bean, 0 for the plain one (Senzuwarma), and whether the page to choose it was already shown. */
    public int senzuwarmaPick = Senzuwarma.DEFAULT;
    public boolean senzuwarmaAsked;
    /** Hair of male Majins (MajinHair): shown, and offered by the menus of DragonMineZ. */
    public boolean majinHair = true;
    /** Hidden body parts: see LimbLogic.level. */
    public int hiddenLimbs = 0;
    /** The first setup is only offered once. */
    public boolean setupDone;
    /** Profile chosen at the first launch or in the menu (Profiles.Kind), or empty. */
    public String profile = "";
    /** Last version whose news was shown. Like setupDone, never reset. */
    public String seenVersion;
    /** Last shown state of the heart on the About page: on screen, then on the page. Never reset. */
    public boolean heartBroken, heartPage;
    /** Exact announcement already seen (Features.edition), for two jars with the same number. */
    public String seenNews;
    /** The technique wheel has been given its original key, only once. */
    public boolean spellKeyGiven;
    /** Right click with a senzu in the off hand: a ki blast (KiShot). */
    public boolean senzuClick;
    public int kiWeaponView = 100;
    /** Aura trail in fast flight (TrailMixin): 0 none, 100 normal. */
    public int flightTrail = 100;
    /**
     * Auras (AuraView): stones and dust of the player's own aura, hidden for everyone (Traits); then that aura in first person, always or
     * only while flying.
     */
    public boolean hideAuraRocks, hideAuraDust, hideOwnAura, hideFlightAura;
    /** Player's Kaioken (KaiokenView), hidden for everyone (Traits): red skin and damage effect, then aura. */
    public boolean hideKaiokenTint, hideKaiokenAura;
    public double hudOpacity = 1.0;
    public double wheelAllOpacity = 1.0;
    public Map<String, String> keys = new HashMap<>();
    // camera
    /** Main switch: false leaves the game camera and F5 untouched. */
    public boolean cameraModule = true;
    public boolean enabled = true;
    public boolean alignBody = true;
    public boolean lockView = true;
    /** Mod camera off: still keep the chosen F5 view, and free look. */
    public boolean gameViewLock = false, gameFreeView = false;
    public boolean zoomNeedsCtrl = true;
    public boolean invertZoom;
    public boolean zoomLocked;
    public boolean freeViewToggle = true;
    public double zoomStep = 0.15;
    /** Zoom key + wheel: goes smoothly from first person to the mod camera, and back. */
    public boolean zoomFromFirst = true;
    /** Without shaking: neither walking bob, nor shaking from hits and attacks. Works without the mod camera too. */
    public boolean steadyCamera;
    /** Shake-free fights: hits, attacks, explosions, and a lock-on view that turns smoothly (LockView). Walking does not change. */
    public boolean smoothFights = true;
    /** "FOLLOW" teleport: 0 double right click, 1 not during a mashing technique, 2 Instant Transmission key, 3 never (Follow). */
    public int followMode = 1;
    /** Strength of the OptiFine-like zoom. */
    public double zoomPower = 4;
    public int mode = 0;
    public Profile[] profiles = defaults();
    // interface
    public boolean hotbarVertical;
    public double hudScale = 1.0;
    public boolean hideFlightIcon = true;
    /** "Chat messages can't be verified" banner of the game. */
    public boolean hideChatWarning = true;
    /** Missions shown on the right by ZenkaiExtra, and its "Press O" message. */
    public boolean hideStoryQuest, hideSideQuest, hideMissionsHint;
    /** Mission book and its key, bottom right. */
    public boolean hideMissionsBook;
    /** Auto sell button in /ah. */
    public boolean marketButton = true;
    /** Confirmation of a market purchase, from this price on. */
    public boolean buyAsk = true;
    public long buyAskFrom = BuyLogic.START;
    /** Item in hand: finished stack replaced, and total shown at the same time. */
    public boolean handRefill = true, handTotal = true;
    /** /nv sent again when a teleport drops night vision. */
    public boolean nightKeep;
    /**
     * Dragon Balls (DragonBalls): arrow to the closest one, end of rest alert, end of rest time of each dragon, home places of each
     * account.
     */
    public boolean dragonTrack, dragonAlert;
    public Map<String, Long> dragonRest = new HashMap<>();
    public Map<String, Map<String, DragonLogic.Spot>> homeSpots = new HashMap<>();
    /** Items thrown away automatically (list in DropRules), hotbar included. */
    public boolean dropOn, dropBar;
    /** Chests: Sort button, sorting on opening (ChestSort), button to empty a vault into them, and its number (VaultRun). */
    public boolean sortButton = true, chestSort, vaultButton = true;
    public static final int MAX_VAULT = 50;
    public int vaultPour = 1;
    /** Chosen items stored automatically in the vaults, from this number of stacks on; hotbar included or not. */
    public boolean vaultOn, vaultBar;
    public int vaultStacks = 9;
    /** Favourites that cannot be thrown away (list in Favorites). */
    public boolean favoriteItems = true;
    /** Keycraft: chosen keys, sale price of each, sale after crafting, workshop chests only, and number per run (0: as many as possible). */
    public List<String> keyForge = new ArrayList<>();
    public Map<String, Long> keyPrices = new HashMap<>();
    public boolean keySell, keyMine;
    public int keyMost;
    /** Wheel in the paged menus of the server. */
    public boolean pageWheel = true;
    public Map<String, Element> layout = new HashMap<>();
    public List<Zone> zones = new ArrayList<>();
    public List<HudProfile> hudProfiles = new ArrayList<>();
    /** The interface from before the last profile used. */
    public String hudUndo = "";
    /** Editor panel: place on the screen (0 to 1) and size. */
    public double editorX = 0.5, editorY = 0.02, editorScale = 1;
    /** Preview of the elements missing from the screen in the editor. */
    public boolean editorPreview = true;
    // wheel
    /** Wheel style (WheelSkin): 0 the server's, 1 the first one of the mod, 2 the Dragon Balls. */
    public int wheelStyle;
    /** Wheel colours: 0 the original ones, 1 the theme chosen for the menus, 2 "My colours". */
    public int wheelColors;
    /** List of the player's homes next to the /home shortcut, and the known names of each account (never reset). */
    public boolean wheelHomes = true;
    public Map<String, List<String>> homes = new HashMap<>();
    public int wheelRadius = 90;
    public double wheelOpacity = 0.6;
    public boolean wheelAnimation = true;
    public boolean wheelSound = true;
    /** Left click: previous wheel. */
    public boolean wheelLeftBack = true;
    /** A shortcut is chosen with left click, like on the server wheel; otherwise on releasing the key. */
    public boolean wheelClick;
    /** The menu shortcut was already added to the wheels: once deleted by the player, it does not come back. */
    public boolean menuShortcut;
    /** Same for auto smelting. */
    public boolean smeltShortcut;
    /** Same for the lobby map. */
    public boolean lobbyShortcut;
    /** Same for the workshop (blocks, recipes) and the planets. */
    public boolean toolShortcuts;
    /** Same for the screen of all the automated menus. */
    public boolean autoShortcut;
    /** From 1 to MAX_WHEELS wheels. */
    public List<List<Shortcut>> wheels;
    /** Former wheels 1 and 2, read only once to carry them over. */
    public List<Shortcut> shortcuts, shortcuts2;

    static List<ChatTab> defaultTabs() {
        List<ChatTab> list = new ArrayList<>();
        list.add(new ChatTab(null, "CLAN", "CLAN_NEWS", "DM", "PARTY"));
        return list;
    }

    static Profile[] defaults() {
        return new Profile[]{
                new Profile(5.5, 0.62, 65, 5),
                new Profile(8.0, 0.55, 85, 18),
                new Profile(6.0, 0.62, 70, 12)
        };
    }

    /** Adds an empty wheel at the end. False when the limit is reached. */
    public boolean addWheel() {
        if (wheels.size() >= MAX_WHEELS) return false;
        wheels.add(new ArrayList<>());
        return true;
    }

    /** At least one wheel always remains. */
    public boolean removeWheel(int index) {
        if (wheels.size() <= 1 || index < 0 || index >= wheels.size()) return false;
        wheels.remove(index);
        return true;
    }

    /** First wheel with some room, otherwise a new one. */
    public void place(Shortcut added) {
        if (!Wheels.room(this, added) && addWheel()) wheels.get(wheels.size() - 1).add(added);
    }

    /** Camera distance after a few wheel notches, within the limits. */
    public double zoomed(double distance, double steps) {
        return clamp(distance * Math.pow(1.0 - zoomStep, steps), MIN_DISTANCE, MAX_DISTANCE);
    }

    /** An impossible number (NaN) would slip through the bounds and prevent the settings from being saved: 1, the normal size and opacity. */
    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) value = 1;
        return Math.max(min, Math.min(max, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static List<String> defaultFavorites() {
        return new ArrayList<>(List.of("4:Tournament teleport", "4:Leave finished dungeons",
                "4:Join my party", "4:Join my clan"));
    }

    public long riftDelay() {
        return riftDelayMs < 0 ? RiftLogic.DELAY_MS : Math.min(riftDelayMs, RiftLogic.MAX_DELAY_MS);
    }

    public void resetCamera() {
        Settings d = new Settings();
        cameraModule = d.cameraModule;
        enabled = d.enabled;
        alignBody = d.alignBody;
        lockView = d.lockView;
        gameViewLock = d.gameViewLock;
        gameFreeView = d.gameFreeView;
        zoomNeedsCtrl = d.zoomNeedsCtrl;
        invertZoom = d.invertZoom;
        zoomLocked = d.zoomLocked;
        freeViewToggle = d.freeViewToggle;
        zoomStep = d.zoomStep;
        zoomFromFirst = d.zoomFromFirst;
        steadyCamera = d.steadyCamera;
        smoothFights = d.smoothFights;
        followMode = d.followMode;
        zoomPower = d.zoomPower;
        mode = d.mode;
        profiles = d.profiles;
    }

    public void resetWheel() {
        Settings d = new Settings();
        wheelStyle = d.wheelStyle;
        wheelColors = d.wheelColors;
        wheelHomes = d.wheelHomes;
        wheelRadius = d.wheelRadius;
        wheelOpacity = d.wheelOpacity;
        wheelAnimation = d.wheelAnimation;
        wheelSound = d.wheelSound;
        wheelLeftBack = d.wheelLeftBack;
        wheelClick = d.wheelClick;
        wheels = Wheels.defaults();
        wheelAllOpacity = d.wheelAllOpacity;
    }

    /** Presets are kept: they are deleted one by one. */
    public void resetCombat() {
        Settings d = new Settings();
        senzuClick = d.senzuClick;
        spellStyle = d.spellStyle;
        spellPaint = d.spellPaint;
        spellColors.clear();
        spellSize = d.spellSize;
        spellOpacity = d.spellOpacity;
        spellFlick = d.spellFlick;
        spellInstant = d.spellInstant;
        spellClick = d.spellClick;
        formLooks.clear();
    }

    public void resetDisplay() {
        Settings d = new Settings();
        borderless = d.borderless;
        borderlessHdr = d.borderlessHdr;
        kiWeaponView = d.kiWeaponView;
        flightTrail = d.flightTrail;
        hideAuraRocks = d.hideAuraRocks;
        hideAuraDust = d.hideAuraDust;
        hideOwnAura = d.hideOwnAura;
        hideFlightAura = d.hideFlightAura;
        hideKaiokenTint = d.hideKaiokenTint;
        hideKaiokenAura = d.hideKaiokenAura;
    }

    /** The language is kept. */
    public void resetGeneral() {
        Settings d = new Settings();
        riftReturn = d.riftReturn;
        riftPopup = d.riftPopup;
        riftTicketAsk = d.riftTicketAsk;
        riftBlack = d.riftBlack;
        riftAutoExit = d.riftAutoExit;
        riftExitDelayMs = d.riftExitDelayMs;
        riftDelayMs = d.riftDelayMs;
        riftCommand = d.riftCommand;
        autoJoin = d.autoJoin;
        updateNotice = d.updateNotice;
        vaultBack = d.vaultBack;
        farmFocus = d.farmFocus;
        azertyKeys = d.azertyKeys;
        fightAlert = d.fightAlert;
        mentalAlert = d.mentalAlert;
        mentalAgain = d.mentalAgain;
        fightPopup = d.fightPopup;
        fightTravel = d.fightTravel;
        dungeonExit = d.dungeonExit;
        dungeonExitDelayMs = d.dungeonExitDelayMs;
        dungeonCode = d.dungeonCode;
        lockKey = d.lockKey;
        lockHold = d.lockHold;
        lockHoldMs = d.lockHoldMs;
        lockNext = d.lockNext;
        lockKeep = d.lockKeep;
        stableFlight = d.stableFlight;
        stableMode = d.stableMode;
        stableHold = d.stableHold;
        freeCharacter = d.freeCharacter;
        dungeonParty = d.dungeonParty;
        partyKeep = d.partyKeep;
        dungeonClan = d.dungeonClan;
        sagaChain = d.sagaChain;
        sagaButton = d.sagaButton;
        sagaPause = d.sagaPause;
        planetTracker = d.planetTracker;
        autoBlocks = d.autoBlocks;
        blockButton = d.blockButton;
        chestButton = d.chestButton;
        masteryBar = d.masteryBar;
        hideOwnName = d.hideOwnName;
        hideNames = d.hideNames;
        hideTags = d.hideTags;
        hideTitles = d.hideTitles;
        lobbyMapExtras = d.lobbyMapExtras;
        trophyAuto = d.trophyAuto;
        keepPack = d.keepPack;
        marketButton = d.marketButton;
        buyAsk = d.buyAsk;
        buyAskFrom = d.buyAskFrom;
        handRefill = d.handRefill;
        handTotal = d.handTotal;
        nightKeep = d.nightKeep;
        dragonTrack = d.dragonTrack;
        dragonAlert = d.dragonAlert;
        dropOn = d.dropOn;
        sortButton = d.sortButton;
        chestSort = d.chestSort;
        vaultButton = d.vaultButton;
        vaultPour = d.vaultPour;
        vaultOn = d.vaultOn;
        vaultBar = d.vaultBar;
        vaultStacks = d.vaultStacks;
        dropBar = d.dropBar;
        favoriteItems = d.favoriteItems;
        keyForge.clear();
        keyPrices.clear();
        keySell = d.keySell;
        keyMine = d.keyMine;
        keyMost = d.keyMost;
        pageWheel = d.pageWheel;
    }

    public void resetFavorites() {
        favorites = defaultFavorites();
    }

    /** The ignore list is kept. */
    public void resetChat() {
        Settings d = new Settings();
        chatFilter = d.chatFilter;
        hiddenAds = d.hiddenAds;
        hideChatWarning = d.hideChatWarning;
        chatHistory = d.chatHistory;
        keepChat = d.keepChat;
        chatTime = d.chatTime;
        listingColors = d.listingColors;
        listingRepeats = d.listingRepeats;
        chatTabs = d.chatTabs;
        emoteBar = d.emoteBar;
        mentionAlert = d.mentionAlert;
        mentionName = d.mentionName;
        tabs = defaultTabs();
        emotes.clear();
        emotePick = null;
        emoteOpacity = d.emoteOpacity;
    }

    public void resetSell() {
        Settings d = new Settings();
        sellSort = d.sellSort;
        sellReversed = d.sellReversed;
        sellStockOnly = d.sellStockOnly;
        listingMode = d.listingMode;
        listingItems.clear();
        listingAlert = d.listingAlert;
        priceAlerts.clear();
    }

    /** Presets and unlocked pieces are kept. */
    public void resetSkins() {
        Settings d = new Settings();
        for (int i = 0; i < LookLogic.PARTS; i++) Looks.choose(i, "");
        beerusHd = d.beerusHd;
        armorsHd = d.armorsHd;
        champaSkin = d.champaSkin;
        majinHair = d.majinHair;
        senzuwarmaPick = d.senzuwarmaPick;
        doomNoMask = d.doomNoMask;
        doomHoodDown = d.doomHoodDown;
        hiddenLimbs = d.hiddenLimbs;
    }

    public void resetLook() {
        Settings d = new Settings();
        theme = d.theme;
        customA = d.customA;
        customB = d.customB;
        customGradient = d.customGradient;
        sounds.clear();
        soundVolume = d.soundVolume;
        tabIcons.clear();
        ballOrder.clear();
        toolOrder.clear();
        menuMotion = d.menuMotion;
        Theme.refresh();
    }

    public void resetIgnored() {
        ignored.clear();
        ignoreOn = new Settings().ignoreOn;
    }

    public static final int TRIP_NO = 0, TRIP_ASK = 1, TRIP_ALWAYS = 2, TRIPS = 3;

    /** The teleport to the Money Tournament: one choice for the two former switches, which keep their fields. */
    public int fightTrip() {
        return fightTravel ? TRIP_ALWAYS : fightPopup ? TRIP_ASK : TRIP_NO;
    }

    public void fightTrip(int trip) {
        fightTravel = trip == TRIP_ALWAYS;
        fightPopup = trip != TRIP_NO;
    }

    public Profile profile() {
        return profiles[mode];
    }

    public void resetCurrent() {
        profiles[mode] = defaults()[mode];
    }

    public Element element(String id) {
        return layout.computeIfAbsent(id, k -> new Element());
    }

    public void setHidden(String id, boolean hidden) {
        element(id).hidden = hidden;
    }

    public boolean isHidden(String id) {
        Element e = layout.get(id);
        return e != null && e.hidden;
    }

    /** Saved profiles are kept. */
    public void resetInterface() {
        Settings d = new Settings();
        layout.clear();
        zones.clear();
        editorX = d.editorX;
        editorY = d.editorY;
        editorScale = d.editorScale;
        editorPreview = d.editorPreview;
        hotbarVertical = d.hotbarVertical;
        hudScale = d.hudScale;
        hideFlightIcon = d.hideFlightIcon;
        hideStoryQuest = d.hideStoryQuest;
        hideSideQuest = d.hideSideQuest;
        hideMissionsHint = d.hideMissionsHint;
        hideMissionsBook = d.hideMissionsBook;
        hudOpacity = d.hudOpacity;
        announceScale = d.announceScale;
        announceAlpha = d.announceAlpha;
        announceCombat = d.announceCombat;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings instance;
    /** Last text handed to the disk. Empty: to be written again. */
    private static volatile String written = "";

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + ".json");
    }

    /** Settings left by the former mod identifier: read once, never modified. */
    private static Path oldFile() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.OLD_ID + ".json");
    }

    /** Copy outside the instance: survives a reinstallation of the modpack. */
    private static Path backup() {
        return Paths.get(System.getProperty("user.home"), "ZenkaiSMPUtilities", "settings.json");
    }

    /** Settings of a new install, to compare. */
    public static Settings fresh() {
        Settings fresh = new Settings();
        fresh.sanitize();
        return fresh;
    }

    private static Settings read(Path path) {
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, Settings.class);
        } catch (NoSuchFileException e) {
            return null;
        } catch (Exception e) {
            // Damaged file: it will be replaced, a copy stays next to it for recovery.
            ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", path, e);
            try {
                Files.copy(path, path.resolveSibling(path.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
            }
            return null;
        }
    }

    public static Settings get() {
        if (instance == null) {
            instance = read(file());
            if (instance == null && Files.notExists(file())) instance = read(oldFile());
            if (instance == null) instance = read(backup());
            if (instance == null) instance = new Settings();
            instance.sanitize();
            if (!instance.setupDone || instance.seenVersion == null) {
                // A modpack update may replace the config: the copy is the reference.
                Settings copy = read(backup());
                if (copy != null && copy.setupDone) instance.setupDone = true;
                if (copy != null && instance.seenVersion == null && NewsLogic.valid(copy.seenVersion)) {
                    instance.seenVersion = copy.seenVersion;
                    instance.seenNews = copy.seenNews;
                }
            }
        }
        return instance;
    }

    public void sanitize() {
        if (profiles == null || profiles.length != 3) profiles = defaults();
        for (int i = 0; i < 3; i++) if (profiles[i] == null) profiles[i] = defaults()[i];
        // Same bounds as the sliders of the menus.
        for (Profile p : profiles) {
            p.distance = clamp(p.distance, MIN_DISTANCE, MAX_DISTANCE);
            p.screenPos = clamp(p.screenPos, 0, 0.9);
            p.side = clamp(p.side, -0.6, 0.6);
            p.fov = clamp(p.fov, 30, 110);
            p.smoothing = clamp(p.smoothing, 2, 30);
        }
        if (!Profiles.known(profile)) profile = "";
        mode = Math.floorMod(mode, 3);
        zoomStep = clamp(zoomStep, 0.05, 0.4);
        zoomPower = clamp(zoomPower, Zoom.MIN, Zoom.MAX);
        announceScale = clamp(announceScale, 0.3, 1.0);
        announceAlpha = clamp(announceAlpha, 0, 1.0);
        if (hiddenAds == null) hiddenAds = new ArrayList<>();
        hiddenAds.removeIf(id -> !AdLogic.known(id));
        chatHistory = clamp(chatHistory, MIN_HISTORY, MAX_HISTORY);
        if (tabs == null) tabs = defaultTabs();
        tabs.removeIf(Objects::isNull);
        while (tabs.size() > MAX_TABS) tabs.remove(tabs.size() - 1);
        for (ChatTab tab : tabs) {
            if (tab.kinds == null) tab.kinds = new ArrayList<>();
            tab.kinds.removeIf(kind -> TabLogic.kind(kind) == null);
            if (tab.name != null && tab.name.length() > MAX_TAB_NAME) tab.name = tab.name.substring(0, MAX_TAB_NAME);
        }
        if (emotes == null) emotes = new HashMap<>();
        emotes.values().removeIf(n -> n == null || n <= 0);
        if (emotePick != null) emotePick = new ArrayList<>(emotePick.stream().filter(id -> id != null && id.length() <= 60)
                .distinct().limit(MAX_EMOTES).toList());
        emoteOpacity = clamp(emoteOpacity, MIN_EMOTE_OPACITY, 1);
        if (!Arrays.asList(L.CODES).contains(language)) language = "en";
        kiWeaponView = clamp(kiWeaponView, 0, 100);
        flightTrail = clamp(flightTrail, 0, 100);
        azertyKeys = clamp(azertyKeys, -1, 1);
        hudOpacity = clamp(hudOpacity, 0.1, 1.0);
        hudScale = clamp(hudScale, 0.5, 2.0);
        if (layout == null) layout = new HashMap<>();
        layout.values().removeIf(Objects::isNull);
        // Element from an old version.
        layout.remove("zenkaiutils:minimap");
        for (Element e : layout.values()) {
            e.scale = clamp(e.scale, 0.4, 2.5);
            e.alpha = clamp(e.alpha, 0.1, 1.0);
            e.anchor = clamp(e.anchor, -1, 8);
        }
        if (zones == null) zones = new ArrayList<>();
        zones.removeIf(Objects::isNull);
        if (hudUndo == null) hudUndo = "";
        if (hudProfiles == null) hudProfiles = new ArrayList<>();
        hudProfiles.removeIf(p -> p == null || p.name == null || p.code == null);
        while (hudProfiles.size() > HudProfiles.MAX) hudProfiles.remove(hudProfiles.size() - 1);
        Wheels.sanitize(this);
        wheelStyle = clamp(wheelStyle, 0, WheelSkin.COUNT - 1);
        wheelColors = clamp(wheelColors, 0, 2);
        if (recipes == null) recipes = new HashMap<>();
        recipes.values().removeIf(Objects::isNull);
        for (List<SavedRecipe> list : recipes.values()) {
            list.removeIf(r -> r == null || r.result == null || r.grid == null || r.grid.size() != CraftBook.CELLS || r.grid.contains(null));
            while (list.size() > CraftBook.MAX) list.remove(list.size() - 1);
        }
        if (npcFavorites == null) npcFavorites = new ArrayList<>();
        if (npcRecent == null) npcRecent = new ArrayList<>();
        npcFavorites.removeIf(Objects::isNull);
        npcRecent.removeIf(Objects::isNull);
        while (npcFavorites.size() > LobbyMap.MAX_FAVORITES) npcFavorites.remove(npcFavorites.size() - 1);
        while (npcRecent.size() > LobbyMap.MAX_RECENT) npcRecent.remove(npcRecent.size() - 1);
        if (lastPreset == null) lastPreset = "";
        if (skinPresets == null) skinPresets = new HashMap<>();
        if (armorLooks == null) armorLooks = new HashMap<>();
        if (armorUnlocked == null) armorUnlocked = new HashMap<>();
        if (formLooks == null) formLooks = new HashMap<>();
        formLooks.values().removeIf(id -> id == null || id.length() > PresetLogic.MAX_ID);
        armorLooks.values().removeIf(Objects::isNull);
        armorUnlocked.values().removeIf(Objects::isNull);
        for (Map<String, String> look : armorLooks.values()) {
            look.entrySet().removeIf(e -> !LookLogic.SLOTS.contains(e.getKey()) || e.getValue() == null
                    || e.getValue().length() > PresetLogic.MAX_ID);
        }
        if (shopOutfits == null) shopOutfits = new HashMap<>();
        shopOutfits.values().removeIf(Objects::isNull);
        skinPresets.values().removeIf(Objects::isNull);
        for (List<SkinPreset> presets : skinPresets.values()) {
            presets.removeIf(p -> p == null || p.slots == null || PresetLogic.clean(p.name).isEmpty());
            for (SkinPreset p : presets) {
                p.name = PresetLogic.clean(p.name);
                p.slots.entrySet().removeIf(e -> !PresetLogic.slot(e.getKey()) || e.getValue() == null || e.getValue().length() > PresetLogic.MAX_ID);
            }
            while (presets.size() > PresetLogic.MAX) presets.remove(presets.size() - 1);
        }
        if (keyForge == null) keyForge = new ArrayList<>();
        if (keyPrices == null) keyPrices = new HashMap<>();
        keyForge.removeIf(Objects::isNull);
        keyPrices.values().removeIf(price -> price == null || price < 1 || price > SellLogic.MAX_PRICE);
        keyMost = Math.max(0, Math.min(keyMost, 640));
        buyAskFrom = Math.max(1, Math.min(buyAskFrom, SellLogic.MAX_PRICE));
        if (lastSpellPreset == null) lastSpellPreset = "";
        if (spellPresets == null) spellPresets = new HashMap<>();
        spellPresets.values().removeIf(Objects::isNull);
        for (List<SpellPreset> presets : spellPresets.values()) {
            presets.removeIf(p -> p == null || p.slots == null || PresetLogic.clean(p.name).isEmpty());
            for (SpellPreset p : presets) {
                p.name = PresetLogic.clean(p.name);
                p.slots.replaceAll(id -> id == null ? "" : id);
                while (p.slots.size() > 8) p.slots.remove(8);
            }
            while (presets.size() > PresetLogic.MAX) presets.remove(presets.size() - 1);
        }
        vaultPour = Math.max(1, Math.min(MAX_VAULT, vaultPour));
        vaultStacks = Math.max(1, Math.min(27, vaultStacks));
        if (dragonRest == null) dragonRest = new HashMap<>();
        // A clock set back does not block a cooldown forever.
        long longest = System.currentTimeMillis() + 24 * 3_600_000L;
        dragonRest.values().removeIf(end -> end == null || end > longest);
        if (homeSpots == null) homeSpots = new HashMap<>();
        homeSpots.values().removeIf(Objects::isNull);
        for (Map<String, DragonLogic.Spot> spots : homeSpots.values()) spots.values().removeIf(spot -> spot == null || !spot.valid());
        if (homes == null) homes = new HashMap<>();
        homes.values().removeIf(Objects::isNull);
        for (List<String> names : homes.values()) names.removeIf(name -> !HomeLogic.valid(name));
        editorX = clamp(editorX, 0, 1);
        editorY = clamp(editorY, 0, 1);
        editorScale = clamp(editorScale, 0.5, 1.5);
        wheelRadius = clamp(wheelRadius, 60, 110);
        wheelOpacity = clamp(wheelOpacity, 0.2, 0.9);
        wheelAllOpacity = clamp(wheelAllOpacity, 0.2, 1.0);
        if (ignored == null) ignored = new ArrayList<>();
        ignored.removeIf(i -> i == null || !ChatLogic.validName(i.name));
        for (Ignored i : ignored) {
            if (i.note == null) i.note = "";
            if (i.note.length() > MAX_NOTE) i.note = i.note.substring(0, MAX_NOTE);
        }
        if (theme == null || !Theme.known(theme)) theme = "";
        customA &= 0xFFFFFF;
        customB &= 0xFFFFFF;
        if (themesOwned == null) themesOwned = new HashMap<>();
        themesOwned.values().removeIf(Objects::isNull);
        for (List<String> owned : themesOwned.values()) owned.removeIf(id -> id == null || !Theme.known(id));
        if (themeNames == null) themeNames = new HashMap<>();
        themeNames.values().removeIf(Objects::isNull);
        if (sounds == null) sounds = new HashMap<>();
        sounds.values().removeIf(id -> id == null || !Sfx.known(id));
        soundVolume = clamp(soundVolume, 0, 1.0);
        mentionWords = MentionLogic.clean(mentionWords);
        spellStyle = clamp(spellStyle, 0, WheelSkin.COUNT - 1);
        spellPaint = clamp(spellPaint, 0, 2);
        if (spellColors == null) spellColors = new HashMap<>();
        spellColors.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null || e.getKey().length() > 200);
        spellColors.replaceAll((id, rgb) -> rgb & 0xFFFFFF);
        if (mentalFoes == null) mentalFoes = new ArrayList<>();
        mentalFoes.removeIf(Objects::isNull);
        while (mentalFoes.size() > 32) mentalFoes.remove(mentalFoes.size() - 1);
        if (mentalLevel == null) mentalLevel = "";
        spellSize = clamp(spellSize, 0.6, 1.5);
        spellOpacity = clamp(spellOpacity, 0.3, 1.0);
        spellFlick = clamp(spellFlick, SpellLogic.MIN_FLICK, SpellLogic.MAX_FLICK);
        if (sagaDelay != null && sagaDelay != 3) sagaPause = sagaDelay;
        sagaDelay = null;
        sagaPause = clamp(sagaPause, 0, 30);
        if (sagaFollow == null) sagaFollow = new HashMap<>();
        sagaFollow.values().removeIf(Objects::isNull);
        if (planetStyles == null) planetStyles = new HashMap<>();
        planetStyles.values().removeIf(Objects::isNull);
        while (planetStyles.size() > 500) planetStyles.remove(planetStyles.keySet().iterator().next());
        if (packHash == null || packFile == null || !packHash.matches("[a-f0-9]{40}") || !packFile.matches("[a-f0-9]{40}")) {
            packHash = "";
            packFile = "";
        }
        if (tabIcons == null) tabIcons = new HashMap<>();
        tabIcons.values().removeIf(id -> id == null || ResourceLocation.tryParse(id) == null);
        if (menuOrder == null) menuOrder = new ArrayList<>();
        if (toolOrder == null) toolOrder = new ArrayList<>();
        // Original order: nothing is recorded, to follow that of future versions.
        List<List<Integer>> balls = MenuLogic.clean(ballOrder == null ? null : List.of(ballOrder), MenuMap.ORDER);
        ballOrder = MenuLogic.original(balls, MenuMap.ORDER) ? new ArrayList<>() : balls.get(0);
        menuMotion = clamp(menuMotion, 0, Motion.LEVELS - 1);
        if (keys == null) keys = new HashMap<>();
        renameKeys();
        if (fightReady == null) fightReady = new HashMap<>();
        long latest = System.currentTimeMillis() + FightLogic.MAX_MS;
        fightReady.values().removeIf(at -> at == null || at > latest);
        sellSort = clamp(sellSort, 0, SellSort.MODES - 1);
        listingMode = clamp(listingMode, 0, MarketLogic.MODES - 1);
        listingItems = names(listingItems, MAX_LISTINGS);
        if (favorites == null) favorites = defaultFavorites();
        favorites.removeIf(id -> id == null || id.isBlank() || id.length() > 100);
        // A setting that changed place or joined another one: the favourites follow.
        favorites = favorites.stream().map(id -> MOVED.getOrDefault(id, id)).distinct().collect(Collectors.toCollection(ArrayList::new));
        if (itemColors == null) itemColors = new ArrayList<>();
        itemColors.removeIf(name -> name == null || name.isBlank() || name.length() > MarketLogic.MAX_NAME);
        while (itemColors.size() > ListingBook.MAX_SEEN) itemColors.remove(0);
        if (listingCounts == null) listingCounts = new HashMap<>();
        listingCounts.entrySet().removeIf(e -> e.getKey() == null || e.getKey().isBlank() || e.getKey().length() > MarketLogic.MAX_NAME
                || e.getValue() == null || e.getValue() < 1);
        if (priceAlerts == null) priceAlerts = new ArrayList<>();
        priceAlerts.removeIf(a -> a == null || a.item == null || a.item.isBlank() || a.item.length() > MarketLogic.MAX_NAME
                || a.price < 1 || a.price > SellLogic.MAX_PRICE);
        while (priceAlerts.size() > MAX_LISTINGS) priceAlerts.remove(priceAlerts.size() - 1);
        senzuwarmaPick = Math.max(0, Math.min(Senzuwarma.COUNT - 1, senzuwarmaPick));
        if (!NewsLogic.valid(seenVersion)) seenVersion = null;
        if (seenNews != null && seenNews.length() > 40) seenNews = null;
        riftExitDelayMs = clamp(riftExitDelayMs, 0, 5000);
        dungeonExitDelayMs = clamp(dungeonExitDelayMs, 0, 5000);
        lockHoldMs = clamp(lockHoldMs, 100, 1000);
        followMode = clamp(followMode, 0, 3);
        stableMode = clamp(stableMode, 0, 2);
        hiddenLimbs = clamp(hiddenLimbs, 0, LimbLogic.VALUES - 1);
        dungeonCode = DungeonLogic.code(dungeonCode);
        if (riftCommand == null || riftCommand.trim().isEmpty()) riftCommand = new Settings().riftCommand;
    }

    private static List<String> names(List<String> list, int most) {
        return list == null ? new ArrayList<>() : new ArrayList<>(list.stream()
                .filter(name -> name != null && !name.isBlank() && name.length() <= MarketLogic.MAX_NAME).distinct().limit(most).toList());
    }

    /** Keys chosen with the former mod identifier move to the new one. */
    private void renameKeys() {
        String old = "key." + ZenkaiSMPUtilities.OLD_ID + ".";
        for (String name : List.copyOf(keys.keySet())) {
            if (!name.startsWith(old)) continue;
            String saved = keys.remove(name);
            keys.putIfAbsent("key." + ZenkaiSMPUtilities.ID + "." + name.substring(old.length()), saved);
        }
    }

    /** Only writes when something has changed. */
    public void save() {
        String json = GSON.toJson(this);
        if (json.equals(written)) return;
        written = json;
        Disk.later("settings", () -> {
            boolean main = write(file(), json);
            boolean copy = write(backup(), json);
            if (!main && !copy) written = "";
        });
    }

    /** Written through a temporary file: a power cut does not leave a half-written file. */
    public static boolean write(Path path, String json) {
        try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.write(temp, json.getBytes(StandardCharsets.UTF_8));
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot save {}", path, e);
            return false;
        }
    }
}
