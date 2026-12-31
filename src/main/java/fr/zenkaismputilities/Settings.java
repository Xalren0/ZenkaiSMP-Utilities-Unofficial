package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class Settings {
    public static final double MIN_DISTANCE = 0.8, MAX_DISTANCE = 60.0;
    public static final int MAX_SHORTCUTS = 8;
    public static final int MAX_WHEELS = 20;
    public static final int MAX_NOTE = 100;
    /** Onglets du chat au choix, en plus de Tout. */
    public static final int MAX_TABS = 4, MAX_TAB_NAME = 16;
    public static final int MIN_HISTORY = 100, MAX_HISTORY = 3000;
    /** Objets choisis pour les annonces de vente, et alertes de prix. */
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

    /** Élément d'interface : déplacement (fraction d'écran), taille, ancre. */
    public static final class Element {
        public double dx, dy, scale = 1.0, alpha = 1.0;
        public boolean hidden;
        public int anchor = -1;
    }

    /** Interface enregistrée : code est le texte à partager (HudProfiles). */
    public static final class HudProfile {
        public String name, code;

        public HudProfile() {}

        public HudProfile(String name, String code) {
            this.name = name;
            this.code = code;
        }
    }

    /** Zone effacée, en pixels d'interface par rapport à un point d'ancrage. */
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

    /** Préset de skins : emplacement de PresetLogic, puis identifiant ; vide pour ne rien porter. */
    public static final class SkinPreset {
        public String name;
        public Map<String, String> slots = new HashMap<>();

        public SkinPreset() {}

        SkinPreset(String name) {
            this.name = name;
        }
    }

    /** Préset de sorts : l'identifiant de chacun des 8 emplacements de DragonMineZ ; vide pour ne pas y toucher. */
    public static final class SpellPreset {
        public String name;
        public List<String> slots = new ArrayList<>();

        public SpellPreset() {}

        SpellPreset(String name) {
            this.name = name;
        }
    }

    /** Recette enregistrée par le joueur (CraftBook) : neuf cases et un résultat, écrits comme le jeu écrit un objet. */
    public static final class SavedRecipe {
        public String result = "";
        public List<String> grid = new ArrayList<>();
        /** Fabriquée aussi toute seule quand l'inventaire est plein. */
        public boolean auto;
    }

    /** Prix voulu pour un seul objet. item : son nom, ou « ~ » et un mot pour tous les noms qui le contiennent. */
    public static final class PriceAlert {
        public String item;
        public long price;

        public PriceAlert() {}

        PriceAlert(String item, long price) {
            this.item = item;
            this.price = price;
        }
    }

    /** Joueur ignoré : l'uuid manque s'il n'était pas dans le tab. */
    public static final class Ignored {
        public String name, uuid, note = "";

        public Ignored() {}

        Ignored(String name, String uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }

    /** Onglet du chat. name null : nom d'origine, dans la langue du joueur. kinds : noms de TabLogic.Kind. */
    public static final class ChatTab {
        public String name;
        public List<String> kinds = new ArrayList<>();

        public ChatTab() {}

        ChatTab(String name, String... kinds) {
            this.name = name;
            this.kinds.addAll(List.of(kinds));
        }
    }

    public String language = "en";
    // affichage
    public boolean borderless;
    public boolean borderlessHdr = true;
    /** Annonces à l'écran : taille, opacité, et seulement en combat ou tout le temps. */
    public double announceScale = 1.0, announceAlpha = 1.0;
    public boolean announceCombat = true;
    // timerift
    public boolean riftReturn = true;
    /** Fenêtre à l'ouverture d'une timerift (RiftCall). */
    public boolean riftPopup = true;
    /** Confirmation avant de dépenser un ticket de timerift. */
    public boolean riftTicketAsk = true;
    public String riftCommand = "/warp timerifts";
    public boolean riftBlack = true;
    /** /exit envoyé tout seul après une victoire, avec son délai. */
    public boolean riftAutoExit = false;
    public int riftExitDelayMs = 1000;
    /** -1 : valeur de base du mod, ce qui permet de la changer dans une future version. */
    public int riftDelayMs = -1;
    /** Échap dans un vault revient au menu des vaults. */
    public boolean vaultBack = true;
    /** L'autoclick des farms continue quand la fenêtre n'est plus au premier plan (FarmFocus). */
    public boolean farmFocus = true;
    // chat
    /** Masque les grossièretés par des astérisques. */
    public boolean chatFilter = true;
    /** Types d'annonces du serveur cachés du chat (AdLogic). Vide : tout est affiché. */
    public List<String> hiddenAds = new ArrayList<>();
    /** Messages gardés dans le chat (100 dans le jeu). */
    public int chatHistory = 1000;
    /** Le chat reste après un changement de lobby. */
    public boolean keepChat = true;
    /** Heure locale devant chaque message (ChatTime). */
    public boolean chatTime;
    /** Onglets au-dessus du chat ouvert, et barre d'émotes au-dessus de la saisie. */
    public boolean chatTabs = true, emoteBar = true;
    public List<ChatTab> tabs = defaultTabs();
    /** Émotes vues dans le chat, et combien de fois : les plus courantes sont dans la barre. */
    public Map<String, Integer> emotes = new HashMap<>();
    public static final int MAX_EMOTES = 60;
    public static final double MIN_EMOTE_OPACITY = 0.1;
    /** Émotes de la barre choisies par le joueur, dans son ordre ; null : les plus utilisées. */
    public List<String> emotePick;
    public double emoteOpacity = 1;
    /** Interrupteur de la liste des ignorés : false réaffiche leurs messages sans vider la liste. */
    public boolean ignoreOn = true;
    public List<Ignored> ignored = new ArrayList<>();
    // combats
    /** Lettres des touches demandées en combat, selon le clavier : -1 tant que le joueur n'a rien choisi (KeyLogic.on), 0 non, 1 oui. */
    public int azertyKeys = -1;
    // alertes
    /** Annonce quand un combat redevient disponible. */
    public boolean fightAlert = true;
    /** Même annonce quand le mental training redevient disponible (MentalTimer). */
    public boolean mentalAlert = true;
    /** Mental training relancé tout seul, avec les adversaires et la difficulté de la dernière fois. */
    public boolean mentalAgain;
    public List<String> mentalFoes = new ArrayList<>();
    public String mentalLevel = "";
    /** Money Tournament prêt : question au milieu de l'écran, ou téléportation sans rien demander (MoneyTrip). */
    public boolean fightPopup = true, fightTravel;
    // donjons
    /** /exit après la récompense, et entrée derrière un membre du groupe ou du clan (Dungeons). */
    public boolean dungeonExit, dungeonParty, dungeonClan;
    /** DMZ party reformée quand un changement de lobby ou un donjon l'a perdue. */
    public boolean partyKeep = true;
    public int dungeonExitDelayMs = 1000;
    /** Un appui verrouille, un appui plus long déverrouille (LockKey). */
    public boolean lockKey = true;
    /** Appui long pour déverrouiller, et sa durée ; désactivé, un simple appui déverrouille. */
    public boolean lockHold = true;
    public int lockHoldMs = 300;
    /** Un appui court, cible verrouillée : la cible suivante. */
    public boolean lockNext = true;
    /** Le lock-on se reprend tout seul : ennemi transformé, ou suivant quand la cible est vaincue. */
    public boolean lockKeep = true;
    /** Le vol de DragonMineZ garde sa hauteur dans les deux modes (StableFlight). */
    public boolean stableFlight = false;
    /** Modes de vol concernés : StableFlight.BOTH, COMBAT ou SEARCH. */
    public int stableMode = 0;
    /** La touche du vol stable le coupe tant qu'elle est tenue ; sinon chaque appui le coupe ou le remet. */
    public boolean stableHold = false;
    /** Menu du personnage sans la carte Zenkai : le personnage suit la souris, comme dans DragonMineZ (CharacterMenu). */
    public boolean freeCharacter;
    /** Mot de passe des donjons privés, en majuscules comme le serveur ; vide : ils ne sont jamais rejoints. Jamais affiché dans le chat ni exporté. */
    public String dungeonCode = "";
    static final int MAX_CODE = 16;
    // menu
    /** Réglages de l'onglet Favoris : « onglet:nom anglais » (ConfigScreen). Au départ, les actions automatiques récentes. */
    public List<String> favorites = defaultFavorites();
    private static final Map<String, String> MOVED = Map.of("0:Free view key", "11:Free view key", "0:Photo mode key", "11:Photo mode key",
            "0:Zoom key", "11:Zoom key", "0:Key to hold", "11:OptiFine zoom key", "2:Key", "11:Shortcut wheel key",
            "2:Fast spell key", "11:Fast spell key", "2:Add a wheel", "11:Add a wheel", "2:Delete a wheel", "11:Delete a wheel");
    /** Heure de fin de chaque attente, gardée si le jeu est relancé. */
    public Map<String, Long> fightReady = new HashMap<>();
    // personnalisation
    /** Thème choisi (Theme), vide pour celui du mod. Un thème verrouillé reste noté mais ne s'affiche pas. */
    public String theme = "";
    /** Thème « Mes couleurs » : couleur du haut, du bas, et dégradé de l'une à l'autre. */
    public int customA = 0xFF9C08, customB = 0xFF3D6E;
    public boolean customGradient;
    /** Thèmes débloqués par compte, et nom des trophées : lus chez le serveur, jamais réinitialisés. */
    public Map<String, List<String>> themesOwned = new HashMap<>();
    public Map<String, String> themeNames = new HashMap<>();
    /** Sons choisis (Sfx.Slot) et icônes des onglets du menu ; ce qui manque garde sa valeur d'origine. */
    public Map<String, String> sounds = new HashMap<>(), tabIcons = new HashMap<>();
    /** Onglets du menu par catégorie et cartes de Menus auto, dans l'ordre choisi en les glissant ; vides : ordre d'origine. */
    public List<List<Integer>> menuOrder = new ArrayList<>();
    public List<Integer> toolOrder = new ArrayList<>();
    /** Volume des sons du mod, de 0 à 1. */
    public double soundVolume = 1.0;
    /** Trophées demandés au serveur une fois par lancement, sans ouvrir /trophies. */
    public boolean trophyAuto = true;
    /** Pack de textures du serveur gardé chargé (ServerPack). Le reste est noté par le mod, jamais réinitialisé. */
    public boolean keepPack = true;
    public String packHash = "", packFile = "";
    /** Vrai pendant un lancement avec le pack : s'il le reste, le jeu n'est pas allé au bout. */
    public boolean packLoading;
    // alerte du chat
    /** Son quand un autre joueur écrit le pseudo du joueur (mentionName) ou un des mots choisis. */
    public boolean mentionAlert, mentionName = true;
    public List<String> mentionWords = new ArrayList<>();
    // roue des techniques
    /** Taille, opacité et distance du geste de la roue des techniques (SpellWheel). */
    public double spellSize = 1.0, spellOpacity = 0.85;
    /** Dessin (WheelSkin), et couleurs : 0 celle de chaque sort, 1 thème des menus, 2 mes couleurs. */
    public int spellStyle = WheelSkin.CLASSIC, spellPaint;
    /** Couleur choisie par le joueur pour un sort, par identifiant DragonMineZ : elle passe avant spellPaint. */
    public Map<String, Integer> spellColors = new HashMap<>();
    public int spellFlick = 60;
    /** Le lancement part pendant le geste ; sinon, en relâchant la touche. */
    public boolean spellInstant = true;
    /** Le lancement part au clic gauche, la touche tenue. Passe avant spellInstant. */
    public boolean spellClick;
    // quêtes
    /** Enchaîne les quêtes de la saga choisie, après une pause facultative en secondes. Bouton dans le menu des quêtes. */
    public boolean sagaChain, sagaButton = true;
    public int sagaPause;
    /** Ancienne pause (3 s d'office) : reprise une fois dans sagaPause si le joueur l'avait changée, puis vide. */
    public Integer sagaDelay;
    /** Saga suivie par compte, vide une fois finie. Jamais réinitialisée. */
    public Map<String, String> sagaFollow = new HashMap<>();
    // blocs
    /** Lingots en blocs dès que l'inventaire est plein (BlockEngine), et bouton au-dessus de l'établi. */
    public boolean autoBlocks, blockButton = true;
    /** Bouton au-dessus des coffres pour les compter dans l'atelier (ChestBook). */
    public boolean chestButton = true;
    /** Recettes de chaque compte, jamais réinitialisées. */
    public Map<String, List<SavedRecipe>> recipes = new HashMap<>();
    /** Forme en cours et sa mastery à la place de la barre d'expérience (MasteryBar). */
    public boolean masteryBar;
    /** Son propre pseudo, grade et titre cachés en F5 ; ceux des autres restent. */
    public boolean hideOwnName;
    /** Au-dessus de tous les joueurs : pseudo, tag (grade et clan), titre (NameTags). */
    public boolean hideNames, hideTags, hideTitles;
    // carte du lobby
    /** Favoris, derniers visités et étoiles sur /lobbymap (LobbyMap). Les deux listes ne sont jamais réinitialisées. */
    public boolean lobbyMapExtras = true;
    public List<String> npcFavorites = new ArrayList<>(), npcRecent = new ArrayList<>();
    // planètes
    /** Historique des planètes détruites (Planets), et l'aspect de chaque planète vue dans la galaxie (jamais réinitialisé). */
    public boolean planetTracker = true;
    public Map<String, String> planetStyles = new HashMap<>();
    // vente
    /** Tri du menu de vente (SellSort), son sens, et le filtre « en stock ». */
    public int sellSort = SellSort.RECENT;
    public boolean sellReversed, sellStockOnly;
    // annonces de vente (ListingBook)
    /** Vraies couleurs des noms, et répétitions regroupées sur une ligne avec un compteur. */
    public boolean listingColors = true, listingRepeats = true;
    /** MarketLogic.ALL, HIDE ou ONLY, et les objets que ce choix concerne. */
    public int listingMode;
    public List<String> listingItems = new ArrayList<>();
    /** Son quand un objet est mis en vente au prix voulu ou moins. */
    public boolean listingAlert = true;
    public List<PriceAlert> priceAlerts = new ArrayList<>();
    /** Nombre d'annonces vues de chaque objet : range la liste, jamais réinitialisé. */
    public Map<String, Integer> listingCounts = new HashMap<>();
    /** Noms d'objets vus en jeu avec leurs couleurs, que les annonces n'écrivent pas. */
    public List<String> itemColors = new ArrayList<>();
    // connexion
    public boolean autoJoin;
    public String lastView;
    public int lastTab;
    /** Présets de skins par compte (jamais réinitialisés), et le dernier utilisé. */
    public Map<String, List<SkinPreset>> skinPresets = new HashMap<>();
    /** Présets de sorts par compte, et le dernier équipé. */
    public Map<String, List<SpellPreset>> spellPresets = new HashMap<>();
    public String lastSpellPreset = "";
    /** Tenues vues dans les boutiques du serveur : boutique, puis tenue et prix. Jamais effacé par une remise à zéro. */
    public Map<String, Map<String, String>> shopOutfits = new HashMap<>();
    /** Par compte : skin choisi pour chaque pièce d'armure, et pièces débloquées (Looks). */
    public Map<String, Map<String, String>> armorLooks = new HashMap<>();
    public Map<String, Set<String>> armorUnlocked = new HashMap<>();
    public String lastPreset = "";
    public boolean beerusHd = true, armorsHd = true, champaSkin, doomNoMask;
    /** Parties du corps cachées : voir LimbLogic.level. */
    public int hiddenLimbs = 0;
    /** La première configuration n'est proposée qu'une fois. */
    public boolean setupDone;
    /** Dernière version dont les nouveautés ont été montrées. Comme setupDone, jamais réinitialisé. */
    public String seenVersion;
    /** Dernier état montré du cœur de la page À propos : à l'écran, puis sur la page. Jamais réinitialisés. */
    public boolean heartBroken, heartPage;
    /** Annonce exacte déjà vue (Features.edition), pour deux jars du même numéro. */
    public String seenNews;
    /** La roue des techniques a reçu sa touche d'origine, une seule fois. */
    public boolean spellKeyGiven;
    /** Clic droit avec un senzu en main gauche : un ki blast (KiShot). */
    public boolean senzuClick;
    public int kiWeaponView = 100;
    /** Traînée des auras en vol rapide (TrailMixin) : 0 aucune, 100 normale. */
    public int flightTrail = 100;
    /** Auras (AuraView) : pierres du sol cachées, et la sienne en première personne, tout le temps ou seulement en vol. */
    public boolean hideAuraRocks, hideAuraDust, hideOwnAura, hideFlightAura;
    /** Kaioken du joueur (KaiokenView) : rouge de la peau et effet de dégâts, puis aura. */
    public boolean hideKaiokenTint, hideKaiokenAura;
    public double hudOpacity = 1.0;
    public double wheelAllOpacity = 1.0;
    public Map<String, String> keys = new HashMap<>();
    // caméra
    /** Interrupteur général : false laisse la caméra et le F5 du jeu intacts. */
    public boolean cameraModule = true;
    public boolean enabled = true;
    public boolean alignBody = true;
    public boolean lockView = true;
    /** Caméra du mod désactivée : garder quand même la vue F5 choisie, et la vue libre. */
    public boolean gameViewLock = false, gameFreeView = false;
    public boolean zoomNeedsCtrl = true;
    public boolean invertZoom;
    public boolean zoomLocked;
    public boolean freeViewToggle = true;
    public double zoomStep = 0.15;
    /** Touche de zoom + molette : passe en douceur de la première personne à la caméra du mod, et inversement. */
    public boolean zoomFromFirst = true;
    /** Sans tremblement : ni balancement de la marche, ni secousse des coups et des attaques. Marche aussi sans la caméra du mod. */
    public boolean steadyCamera;
    /** Combats sans secousse : coups, attaques, explosions, et vue du lock-on qui tourne en douceur (LockView). La marche ne change pas. */
    public boolean smoothFights = true;
    /** Téléportation « FOLLOW » : 0 double clic droit, 1 pas pendant une technique à marteler, 2 touche de l'Instant Transmission, 3 jamais (Follow). */
    public int followMode = 1;
    /** Force du zoom façon OptiFine. */
    public double zoomPower = 4;
    public int mode = 0;
    public Profile[] profiles = defaults();
    // interface
    public boolean hotbarVertical;
    public double hudScale = 1.0;
    public boolean hideFlightIcon = true;
    /** Banderole « Chat messages can't be verified » du jeu. */
    public boolean hideChatWarning = true;
    /** Missions affichées à droite par ZenkaiExtra, et son message « Press O ». */
    public boolean hideStoryQuest, hideSideQuest, hideMissionsHint;
    /** Livre des missions et sa touche, en bas à droite. */
    public boolean hideMissionsBook;
    /** Bouton Vente auto dans /ah. */
    public boolean marketButton = true;
    /** Confirmation d'un achat au marché, à partir de ce prix. */
    public boolean buyAsk = true;
    public long buyAskFrom = BuyLogic.START;
    /** Item en main : stack fini remplacé, et total affiché en même temps. */
    public boolean handRefill = true, handTotal = true;
    /** /nv renvoyé quand une téléportation fait perdre la vision nocturne. */
    public boolean nightKeep;
    /** Dragon balls (DragonBalls) : flèche vers la plus proche, alerte de fin de repos, heure de fin du repos de chaque dragon, place des homes de chaque compte. */
    public boolean dragonTrack, dragonAlert;
    public Map<String, Long> dragonRest = new HashMap<>();
    public Map<String, Map<String, DragonLogic.Spot>> homeSpots = new HashMap<>();
    /** Objets jetés tout seuls (liste dans DropRules), et barre 1-9 comprise. */
    public boolean dropOn, dropBar;
    /** Coffres : bouton Ranger, rangement dès l'ouverture (ChestSort), bouton pour y vider un vault, et son numéro (VaultRun). */
    public boolean sortButton = true, chestSort, vaultButton = true;
    public static final int MAX_VAULT = 50;
    public int vaultPour = 1;
    /** Objets choisis rangés tout seuls dans les vaults, dès ce nombre de stacks ; barre 1-9 comprise ou non. */
    public boolean vaultOn, vaultBar;
    public int vaultStacks = 9;
    /** Favoris impossibles à jeter (liste dans Favorites). */
    public boolean favoriteItems = true;
    /** Keycraft : clés choisies, prix de vente de chacune, vente après fabrication, coffres de l'atelier seulement, et nombre par lancement (0 : autant que possible). */
    public List<String> keyForge = new ArrayList<>();
    public Map<String, Long> keyPrices = new HashMap<>();
    public boolean keySell, keyMine;
    public int keyMost;
    /** Molette dans les menus à pages du serveur. */
    public boolean pageWheel = true;
    public Map<String, Element> layout = new HashMap<>();
    public List<Zone> zones = new ArrayList<>();
    public List<HudProfile> hudProfiles = new ArrayList<>();
    /** L'interface d'avant le dernier profil utilisé. */
    public String hudUndo = "";
    /** Panneau de l'éditeur : place dans l'écran (0 à 1) et taille. */
    public double editorX = 0.5, editorY = 0.02, editorScale = 1;
    /** Aperçu des éléments absents de l'écran dans l'éditeur. */
    public boolean editorPreview = true;
    // roue
    /** Dessin des roues (WheelSkin) : 0 celle du serveur, 1 la première du mod, 2 les boules de cristal. */
    public int wheelStyle;
    /** Couleurs des roues : 0 celles d'origine, 1 le thème choisi pour les menus, 2 « Mes couleurs ». */
    public int wheelColors;
    /** Liste des homes du joueur à côté du raccourci /home, et les noms connus de chaque compte (jamais réinitialisés). */
    public boolean wheelHomes = true;
    public Map<String, List<String>> homes = new HashMap<>();
    public int wheelRadius = 90;
    public double wheelOpacity = 0.6;
    public boolean wheelAnimation = true;
    public boolean wheelSound = true;
    /** Clic gauche : roue précédente. */
    public boolean wheelLeftBack = true;
    /** Un raccourci se choisit au clic gauche, comme sur la roue du serveur ; sinon en relâchant la touche. */
    public boolean wheelClick;
    /** Le raccourci du menu a déjà été ajouté aux roues : supprimé par le joueur, il ne revient pas. */
    public boolean menuShortcut;
    /** Pareil pour la cuisson auto. */
    public boolean smeltShortcut;
    /** Pareil pour la carte du lobby. */
    public boolean lobbyShortcut;
    /** Pareil pour l'atelier (blocs, recettes) et les planètes. */
    public boolean toolShortcuts;
    /** De 1 à MAX_WHEELS roues. */
    public List<List<Shortcut>> wheels;
    /** Anciennes roues 1 et 2, lues une seule fois pour les reprendre. */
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

    /** Ajoute une roue vide à la fin. Faux si la limite est atteinte. */
    boolean addWheel() {
        if (wheels.size() >= MAX_WHEELS) return false;
        wheels.add(new ArrayList<>());
        return true;
    }

    /** Il reste toujours au moins une roue. */
    boolean removeWheel(int index) {
        if (wheels.size() <= 1 || index < 0 || index >= wheels.size()) return false;
        wheels.remove(index);
        return true;
    }

    /** Première roue qui a de la place, sinon une nouvelle. */
    void place(Shortcut added) {
        if (!Wheels.room(this, added) && addWheel()) wheels.get(wheels.size() - 1).add(added);
    }

    /** Distance de caméra après quelques crans de molette, dans les limites. */
    double zoomed(double distance, double steps) {
        return clamp(distance * Math.pow(1.0 - zoomStep, steps), MIN_DISTANCE, MAX_DISTANCE);
    }

    /** Un nombre impossible (NaN) passerait entre les bornes et empêcherait d'enregistrer les réglages : 1, la taille et l'opacité normales. */
    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) value = 1;
        return Math.max(min, Math.min(max, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static List<String> defaultFavorites() {
        return new ArrayList<>(List.of("4:Teleport window", "4:Automatic teleport", "4:Leave finished dungeons", "4:Join my party", "4:Join my clan"));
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

    /** Les présets sont gardés : ils se suppriment un par un. */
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

    /** La langue est gardée. */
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

    /** La liste des ignorés est gardée. */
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

    /** Les présets et les pièces débloquées sont gardés. */
    public void resetSkins() {
        Settings d = new Settings();
        for (int i = 0; i < LookLogic.PARTS; i++) Looks.choose(i, "");
        beerusHd = d.beerusHd;
        armorsHd = d.armorsHd;
        champaSkin = d.champaSkin;
        if (OutfitPack.ADDED != null) OutfitPack.ADDED.choose(0);
        doomNoMask = d.doomNoMask;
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
        menuOrder.clear();
        toolOrder.clear();
        Theme.refresh();
    }

    public void resetIgnored() {
        ignored.clear();
        ignoreOn = new Settings().ignoreOn;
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

    /** Les profils enregistrés sont gardés. */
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
    /** Dernier texte confié au disque. Vide : à réécrire. */
    private static volatile String written = "";

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + ".json");
    }

    /** Réglages laissés par l'ancien identifiant du mod : lus une fois, jamais modifiés. */
    private static Path oldFile() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.OLD_ID + ".json");
    }

    /** Copie hors de l'instance : survit à une réinstallation du modpack. */
    private static Path backup() {
        return Paths.get(System.getProperty("user.home"), "ZenkaiSMPUtilities", "settings.json");
    }

    private static Settings read(Path path) {
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, Settings.class);
        } catch (NoSuchFileException e) {
            return null;
        } catch (Exception e) {
            // Fichier abîmé : il sera remplacé, une copie reste à côté pour le récupérer.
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
                // Une mise à jour du modpack peut remplacer la config : la copie fait foi.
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

    void sanitize() {
        if (profiles == null || profiles.length != 3) profiles = defaults();
        for (int i = 0; i < 3; i++) if (profiles[i] == null) profiles[i] = defaults()[i];
        // Mêmes bornes que les curseurs des menus.
        for (Profile p : profiles) {
            p.distance = clamp(p.distance, MIN_DISTANCE, MAX_DISTANCE);
            p.screenPos = clamp(p.screenPos, 0, 0.9);
            p.side = clamp(p.side, -0.6, 0.6);
            p.fov = clamp(p.fov, 30, 110);
            p.smoothing = clamp(p.smoothing, 2, 30);
        }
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
        if (emotePick != null) emotePick = new ArrayList<>(emotePick.stream().filter(id -> id != null && id.length() <= 60).distinct().limit(MAX_EMOTES).toList());
        emoteOpacity = clamp(emoteOpacity, MIN_EMOTE_OPACITY, 1);
        if (!Arrays.asList(L.CODES).contains(language)) language = "en";
        kiWeaponView = clamp(kiWeaponView, 0, 100);
        flightTrail = clamp(flightTrail, 0, 100);
        azertyKeys = clamp(azertyKeys, -1, 1);
        hudOpacity = clamp(hudOpacity, 0.1, 1.0);
        hudScale = clamp(hudScale, 0.5, 2.0);
        if (layout == null) layout = new HashMap<>();
        layout.values().removeIf(Objects::isNull);
        // Élément d'une ancienne version.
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
        armorLooks.values().removeIf(Objects::isNull);
        armorUnlocked.values().removeIf(Objects::isNull);
        for (Map<String, String> look : armorLooks.values()) {
            look.entrySet().removeIf(e -> !LookLogic.SLOTS.contains(e.getKey()) || e.getValue() == null || e.getValue().length() > PresetLogic.MAX_ID);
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
        // Une horloge reculée ne bloque pas un délai pour toujours.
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
        // Ordre d'origine : rien n'est noté, pour suivre celui des prochaines versions.
        menuOrder = MenuLogic.clean(menuOrder, ConfigScreen.GROUPS);
        if (MenuLogic.original(menuOrder, ConfigScreen.GROUPS)) menuOrder = new ArrayList<>();
        List<List<Integer>> tools = toolOrder == null ? null : List.of(toolOrder);
        toolOrder = MenuLogic.original(MenuLogic.clean(tools, ToolsScreen.CARDS), ToolsScreen.CARDS) ? new ArrayList<>() : MenuLogic.clean(tools, ToolsScreen.CARDS).get(0);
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
        // Réglages des touches réunis dans leur propre onglet : les favoris suivent.
        favorites.replaceAll(id -> MOVED.getOrDefault(id, id));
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
        // Affichage est maintenant dans Interface, et l'onglet Tutoriel dans Infos ; Menus auto et Personnalisation ont leur écran.
        if (lastTab == 3) lastTab = 1;
        else if (lastTab == 8) lastTab = 5;
        else if (lastTab < 0 || lastTab == 6 || lastTab > 7 && lastTab != ConfigScreen.FAVORITES && lastTab != ConfigScreen.KEYS && lastTab != ConfigScreen.COMBAT && lastTab != ConfigScreen.SKINS) lastTab = 0;
    }

    private static List<String> names(List<String> list, int most) {
        return list == null ? new ArrayList<>() : new ArrayList<>(list.stream()
                .filter(name -> name != null && !name.isBlank() && name.length() <= MarketLogic.MAX_NAME).distinct().limit(most).toList());
    }

    /** Les touches choisies avec l'ancien identifiant du mod passent sous le nouveau. */
    private void renameKeys() {
        String old = "key." + ZenkaiSMPUtilities.OLD_ID + ".";
        for (String name : List.copyOf(keys.keySet())) {
            if (!name.startsWith(old)) continue;
            String saved = keys.remove(name);
            keys.putIfAbsent("key." + ZenkaiSMPUtilities.ID + "." + name.substring(old.length()), saved);
        }
    }

    /** N'écrit que si quelque chose a changé. */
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

    /** Écriture par fichier temporaire : une coupure ne laisse pas un fichier à moitié écrit. */
    static boolean write(Path path, String json) {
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
