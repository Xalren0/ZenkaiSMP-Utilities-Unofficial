package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** Deux panneaux sur les côtés, le personnage reste visible au centre. */
public final class ConfigScreen extends ZScreen {
    private interface Row {
        void add(int x, int y, int w);
    }

    /** Une ligne du mot de l'auteur. */
    private record Words(FormattedCharSequence text, int color) {}

    /**
     * Icônes d'origine des onglets, dans l'ordre de tabNames. Les numéros ne changent pas : les icônes choisies par
     * les joueurs sont rangées avec. 3 (Affichage) et 8 (Tutoriel) ne servent plus, réunis avec 1 et 5.
     */
    static final String[] TABS = {"minecraft:spyglass", "minecraft:painting", "minecraft:compass",
            "minecraft:glass_pane", "minecraft:clock", "minecraft:poppy", "minecraft:hopper",
            "minecraft:writable_book", "minecraft:book", "minecraft:brush", "minecraft:nether_star"};
    static final int FAVORITES = 10;
    /** Les catégories : le visuel, les outils, le social et les infos. */
    private static final int[][] GROUPS = {{0, 1, 9}, {FAVORITES, 2, 6, 4}, {7, 5}};
    static final int[] ORDER = {0, 1, 9, FAVORITES, 2, 6, 4, 7, 5};
    private static final int WIDEST = 4;

    /** Un réglage de n'importe quel onglet. id : « onglet:nom anglais », le même dans toutes les langues. */
    private record Entry(int tab, String id, String label, String tip, Row row) {}

    /** Recherche en cours, gardée quand on revient d'un sous-menu. */
    private static String search = "";
    private EditBox searchBox;
    /** Pas null : build() range les réglages ici au lieu de les afficher, sous-catégories fermées comprises. */
    private List<Entry> collecting;
    /** Nom affiché, précédé de son onglet, vers l'identifiant. */
    private final Map<String, String> ids = new HashMap<>();
    private List<Entry> catalog = List.of();
    private int building;

    /** Sous-catégories dépliées, et celle qui vient de l'être. */
    private static final Set<String> OPEN = new HashSet<>();
    private String opened;

    private static int tab = -1, scroll;
    private static long changedAt;
    /** Touche en attente de réaffectation, sinon null. */
    private KeyMapping binding;
    /** Bouton de réinitialisation qui attend un second clic. */
    private String confirming;
    private boolean copied;
    private final List<Row> rows = new ArrayList<>();
    private final List<Words> words = new ArrayList<>();
    private int leftW, rightW, rightX, panelY, panelH, visible;

    public ConfigScreen() {
        super(ZenkaiSMPUtilities.NAME);
    }

    /** Ouvert sur les réglages des automatismes. */
    static ConfigScreen automations() {
        tab = Settings.get().lastTab = 4;
        scroll = 0;
        search = "";
        return new ConfigScreen();
    }

    static String onOff(boolean value) {
        return value ? L.t("ON", "OUI") : L.t("OFF", "NON");
    }

    private static String modeName(int mode) {
        if (mode == 0) return L.t("Cinematic", "Cinématique");
        if (mode == 1) return L.t("Combat", "Combat");
        return L.t("Custom", "Perso");
    }

    /** Icône d'un onglet : celle choisie par le joueur, sinon celle d'origine. */
    static String icon(int index) {
        return Settings.get().tabIcons.getOrDefault("" + index, TABS[index]);
    }

    static String[] tabNames() {
        return new String[]{L.t("Camera", "Caméra"), L.t("Interface", "Interface"), L.t("Wheel", "Roue"),
                "", L.t("Automations", "Automatismes"), L.t("Info", "Infos"), L.t("Auto menus", "Menus auto"), "Chat",
                "", L.t("Customize", "Personnalisation"), L.t("Favorites", "Favoris")};
    }

    @Override
    protected void init() {
        // Ouvrir le menu ne change jamais la vue du joueur (F5 ou vue libre).
        if (tab < 0) tab = Settings.get().lastTab;
        rightW = Math.min(190, width / 2 - 10);
        leftW = Math.min(140, width - rightW - 60);
        rightX = width - rightW - 6;
        // Comme le menu des stats : deux panneaux de même hauteur, centrés.
        panelH = Math.min(height - 12, 300);
        panelY = (height - panelH) / 2;
        addTabs();
        addSearch();
        rows.clear();
        visible = Math.max(1, (panelH - 58) / 18);
        collect();
        if (!search.isBlank()) results();
        else if (tab == FAVORITES) favorites();
        else build(tab);
        scroll = Math.max(0, Math.min(scroll, rows.size() - visible));
        for (int i = 0; i < visible && i + scroll < rows.size(); i++) {
            rows.get(i + scroll).add(rightX + 8, panelY + 48 + i * 18, rightW - 16);
        }
    }

    // ------------------------------------------------------------------ recherche et favoris

    /** Le même champ est remis après chaque lettre : le curseur ne bouge pas. */
    private void addSearch() {
        if (searchBox == null) {
            searchBox = Market.input(rightX + 8, panelY + 27, rightW - 16, L.t("Search", "Recherche"), L.t("Search a setting...", "Chercher un réglage..."), 40);
            searchBox.setValue(search);
            searchBox.setResponder(text -> {
                if (text.equals(search)) return;
                search = text;
                scroll = 0;
                confirming = null;
                binding = null;
                rebuildWidgets();
                setFocused(searchBox);
            });
        }
        searchBox.setX(rightX + 13);
        searchBox.setY(panelY + 31);
        searchBox.setWidth(rightW - 26);
        addRenderableWidget(searchBox);
    }

    /** Relève tous les réglages : une fois en anglais pour les identifiants, une fois dans la langue du joueur, dans le même ordre. */
    private void collect() {
        List<Entry> english, shown;
        try {
            L.english = true;
            english = everything();
        } finally {
            L.english = false;
        }
        shown = everything();
        ids.clear();
        List<Entry> all = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++) {
            Entry entry = shown.get(i), source = english.get(i);
            ids.putIfAbsent(entry.tab + ":" + entry.label, source.id);
            all.add(new Entry(entry.tab, source.id, entry.label, entry.tip, entry.row));
        }
        catalog = all;
    }

    private List<Entry> everything() {
        List<Entry> found = collecting = new ArrayList<>();
        try {
            for (int index : ORDER) {
                if (index == FAVORITES) continue;
                building = index;
                if (index == 6) menus();
                else if (index == 9) looks();
                else build(index);
            }
        } finally {
            collecting = null;
        }
        return found;
    }

    /** Les menus qui ont leur propre écran se trouvent aussi par la recherche. */
    private void menus() {
        button(L.t("Sell", "Vente"), "", L.t("Your items to /ah, lot after lot", "Tes objets à l'AH, lot après lot"), () -> open(new SellScreen()));
        button(L.t("Smelt", "Cuisson"), "", L.t("Several items in a row", "Plusieurs objets à la suite"), () -> open(new SmeltScreen(SmeltScreen.SMELT)));
        button(L.t("Blocks", "Blocs"), "", L.t("Ingots and gems into blocks", "Lingots et gemmes en blocs"), () -> open(new SmeltScreen(SmeltScreen.BLOCKS)));
        button(L.t("Recipes", "Recettes"), "", L.t("Yours, crafted in one click", "Les tiennes, fabriquées en un clic"), () -> open(new SmeltScreen(SmeltScreen.RECIPES)));
        button(L.t("Chests", "Coffres"), "", L.t("Everything your base holds", "Tout ce que ta base contient"), () -> open(new SmeltScreen(SmeltScreen.STOCK)));
        button(L.t("Planets", "Planètes"), "", L.t("What you destroyed, and the loot", "Ce que tu as détruit, et les loots"), () -> open(new PlanetScreen()));
    }

    private void looks() {
        String[] names = CustomScreen.pages();
        for (int i = 0; i < names.length; i++) {
            int page = i;
            button(names[i], "", L.t("Opens the Customize menu.", "Ouvre le menu Personnalisation."), () -> open(new CustomScreen(this, page)));
        }
    }

    private void add(String label, String tip, Row row) {
        if (collecting != null) {
            collecting.add(new Entry(building, building + ":" + label, label, tip, row));
            return;
        }
        String id = ids.get(tab + ":" + label);
        rows.add(id == null ? row : starred(id, row));
    }

    /** Le réglage, avec son étoile devant. */
    private Row starred(String id, Row row) {
        return (x, y, w) -> {
            List<String> list = Settings.get().favorites;
            addRenderableWidget(new Ui.Star(x, y, list.contains(id), () -> {
                if (!list.remove(id)) list.add(id);
                rebuildWidgets();
            }));
            row.add(x + 10, y, w - 10);
        };
    }

    private void results() {
        for (int index : ORDER) {
            boolean titled = false;
            // Les noms avant les descriptions.
            for (int wanted = 3; wanted > 0; wanted--) {
                for (Entry entry : catalog) {
                    if (entry.tab != index || SearchLogic.score(search, entry.label, entry.tip + ' ' + entry.id + ' ' + tabNames()[index]) != wanted) continue;
                    if (!titled) section(tabNames()[index]);
                    titled = true;
                    rows.add(starred(entry.id, entry.row));
                }
            }
        }
        if (rows.isEmpty()) note(L.t("No setting found.", "Aucun réglage trouvé."));
    }

    private void favorites() {
        Settings s = Settings.get();
        section(L.t("Your favorites", "Tes favoris"));
        int before = rows.size();
        for (String id : s.favorites) {
            for (Entry entry : catalog) if (entry.id.equals(id)) rows.add(starred(id, entry.row));
        }
        if (rows.size() == before) note(L.t("Click a star in any tab.", "Clique une étoile dans un onglet."));
        section(L.t("Quick stop", "Arrêt rapide"));
        rows.add((x, y, w) -> addRenderableWidget(new Ui.Btn(x, y, w, L.t("Stop automatic trips", "Couper les trajets auto"), "", () -> {
            Quick.off(null);
            rebuildWidgets();
        }).tip(L.t("Turns off at once: automatic teleport, leaving and joining dungeons. Also: /zmpuoff.",
                "Désactive d'un coup : téléportation automatique, sortie et entrée des donjons. Aussi : /zmpuoff."))));
        fold("resetFavorites", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset favorites", "Réinitialiser les favoris"), L.t(
                "The list goes back to the one you had at first. No setting changes.",
                "La liste redevient celle du départ. Aucun réglage ne change."), s::resetFavorites));
    }

    private void note(String text) {
        rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.center(g, text, x + w / 2, y + 4, w, Ui.MUTED)));
    }

    /** Les neuf menus en bas de l'écran, par catégorie ; une catégorie par ligne si la place manque. */
    private void addTabs() {
        int start = 6 + leftW, gap = rightX - start, middle = start + gap / 2;
        boolean square = gap < 290;
        int size = square ? Math.max(16, Math.min(22, gap / WIDEST - 6)) : 22, step = size + 6;
        // Entre deux catégories : un blanc sur une ligne, la hauteur du titre en carré.
        int apart = square ? 18 : Math.min(26, (gap - 26 - step * ORDER.length + 6 * GROUPS.length) / (GROUPS.length - 1));
        int x = middle - (step * ORDER.length - 6 * GROUPS.length + apart * (GROUPS.length - 1)) / 2;
        // Au-dessus de la barre d'objets, avec la place du nom.
        int y = square ? height - 28 - GROUPS.length * (size + apart) : height - 66;
        String[] names = tabNames(), titles = {L.t("Visual", "Visuel"), L.t("Tools", "Outils"), L.t("Social and info", "Social et infos")};
        for (int group = 0; group < GROUPS.length; group++) {
            int[] tabs = GROUPS[group];
            int wide = tabs.length * step - 6;
            if (square) x = middle - wide / 2;
            title(titles[group], x + wide / 2, y - (square ? 12 : 21), square ? gap - 6 : wide + apart - 4);
            for (int index : tabs) {
                addRenderableWidget(new Ui.Tab(x, y, size, index, names[index], icon(index), tab == index, !square, () -> choose(index)));
                x += step;
            }
            if (square) y += size + apart;
            else x += apart - 6;
        }
    }

    private void title(String text, int centerX, int y, int room) {
        addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.center(g, text, centerX, y, room, Ui.SECTION));
    }

    private void choose(int index) {
        // Ces deux menus ont leur propre écran, plus large.
        if (index == 6 || index == 9) {
            open(index == 6 ? new ToolsScreen() : new CustomScreen(this));
            return;
        }
        search = "";
        searchBox = null;
        if (tab != index) changedAt = System.nanoTime();
        tab = index;
        confirming = null;
        binding = null;
        copied = false;
        Settings.get().lastTab = index;
        scroll = 0;
        rebuildWidgets();
    }

    private void button(String label, String value, String tip, Runnable action) {
        add(label, tip, (x, y, w) -> {
            Ui.Btn button = new Ui.Btn(x, y, w, label, value, () -> {
                confirming = null;
                action.run();
                rebuildWidgets();
            }).tip(tip);
            addRenderableWidget(value.isEmpty() ? button : button.flat());
        });
    }

    /** Réglage oui/non, avec un petit interrupteur. */
    private void toggle(String label, boolean on, String tip, Runnable action) {
        add(label, tip, (x, y, w) -> addRenderableWidget(new Ui.Toggle(x, y, w, label, on, () -> {
            confirming = null;
            action.run();
            rebuildWidgets();
        }).tip(tip)));
    }

    /** Titre d'un groupe de réglages. */
    private void section(String title) {
        if (collecting == null) rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.section(g, title, x, y, w)));
    }

    /** Sous-catégorie dépliable, pour les réglages plus poussés. Son état est gardé jusqu'à la fermeture du jeu. */
    private void fold(String id, String title, Runnable content) {
        if (collecting != null) {
            content.run();
            return;
        }
        boolean open = OPEN.contains(id);
        rows.add((x, y, w) -> addRenderableWidget(new Ui.Fold(x, y, w, title, open, () -> {
            confirming = null;
            binding = null;
            if (!OPEN.remove(id)) {
                OPEN.add(id);
                opened = id;
            }
            rebuildWidgets();
        })));
        if (!open) return;
        int start = rows.size();
        content.run();
        // Décalés sous leur titre, avec un trait qui montre où le groupe finit.
        for (int i = start; i < rows.size(); i++) {
            Row row = rows.get(i);
            rows.set(i, (x, y, w) -> {
                addRenderableOnly((g, mouseX, mouseY, partialTick) -> g.fill(x + 3, y - 1, x + 4, y + 17, Ui.ORANGE_DARK));
                row.add(x + 7, y, w - 7);
            });
        }
        if (id.equals(opened)) {
            opened = null;
            // Le contenu vient d'apparaître : on descend juste assez pour le voir.
            if (rows.size() > scroll + visible) scroll = Math.min(start - 1, rows.size() - visible);
        }
    }

    /** Réinitialisation en deux clics, pour éviter les accidents. */
    private void reset(String label, String tip, Runnable action) {
        boolean asked = label.equals(confirming);
        // Sans sa description : elle cite tous les réglages, et sortirait à chaque recherche.
        add(label, "", (x, y, w) -> addRenderableWidget(new Ui.Btn(x, y, w,
                asked ? L.t("Click again to confirm", "Reclique pour confirmer") : label, "", () -> {
            if (asked) action.run();
            confirming = asked ? null : label;
            rebuildWidgets();
        }).tip(tip)));
    }

    private void slider(String label, double value, double min, double max, String tip, DoubleConsumer set,
                        DoubleFunction<String> text) {
        add(label, tip, (x, y, w) -> addRenderableWidget(new Ui.Slider(x, y, w, label, value, min, max, set, text)
                .tip(tip)));
    }

    private void element(String name, String id) {
        Settings s = Settings.get();
        toggle(name, !s.isHidden(id),
                L.t("Show or hide: %s", "Afficher ou masquer : %s").formatted(name),
                () -> s.setHidden(id, !s.isHidden(id)));
    }

    private void keyRow(String label, String tip, KeyMapping key) {
        button(label, binding == key ? L.t("Press a key...", "Appuie...")
                : key.getTranslatedKeyMessage().getString(), tip, () -> binding = key);
    }

    private void resetAll(Settings s) {
        s.resetCamera();
        s.resetInterface();
        s.resetWheel();
        s.resetDisplay();
        s.resetGeneral();
        s.resetChat();
        s.resetIgnored();
        s.resetSell();
        s.resetLook();
        s.resetFavorites();
        SellRules.clear();
        ClientEvents.resetAllKeys();
    }

    private void build(int tab) {
        Settings s = Settings.get();
        Settings.Profile p = s.profile();
        if (tab == 0) {
            section(L.t("View", "La vue"));
            toggle(L.t("Mod camera", "Caméra du mod"), s.cameraModule, L.t(
                    "OFF: the mod leaves your camera and F5 exactly as in the game. Everything else keeps working.",
                    "NON : le mod ne touche plus à ta caméra ni à ton F5. Le reste du mod fonctionne toujours."),
                    () -> {
                        FreeLook.stop();
                        s.cameraModule = !s.cameraModule;
                    });
            toggle(L.t("Steady camera", "Caméra sans tremblement"), s.steadyCamera, L.t(
                    "The camera no longer moves at each step, nor when you take a hit or charge your ki. Also works without the mod camera.",
                    "La caméra ne bouge plus à chaque pas, ni quand tu prends un coup ou charges ton ki. Marche aussi sans la caméra du mod."),
                    () -> s.steadyCamera = !s.steadyCamera);
            if (!s.cameraModule) {
                // Désactivée : les autres réglages n'auraient aucun effet, on les cache.
                photoKey();
                section(L.t("OptiFine zoom", "Zoom OptiFine"));
                opticZoom(s);
                return;
            }
            button("Mode", modeName(s.mode), L.t("Three camera presets. Each keeps its own framing, zoom and FOV.",
                    "Trois préréglages de caméra. Chacun garde son cadrage, son zoom et son FOV."),
                    () -> s.mode = (s.mode + 1) % 3);
            toggle("Shift lock", s.enabled, L.t(
                    "Turns on the mod's third person camera. OFF gives the game's normal back view.",
                    "Active la caméra 3e personne du mod. NON : vue de dos normale du jeu."),
                    () -> s.enabled = !s.enabled);
            section(L.t("Framing", "Cadrage"));
            slider("Zoom", p.distance, Settings.MIN_DISTANCE, Settings.MAX_DISTANCE,
                    L.t("Distance between the camera and your character.", "Distance entre la caméra et le personnage."),
                    v -> p.distance = v, v -> String.format("%.1f", v));
            slider(L.t("Lower by", "Vers le bas"), p.screenPos, 0, 0.9,
                    L.t("How low your character sits on screen.", "Place le personnage plus ou moins bas à l'écran."),
                    v -> p.screenPos = v, Ui::percent);
            slider(L.t("Sideways", "De côté"), p.side, -0.6, 0.6,
                    L.t("Moves your character left or right (over the shoulder).",
                            "Décale le personnage à gauche ou à droite (vue par-dessus l'épaule)."),
                    v -> p.side = v, Ui::percent);
            slider("FOV", p.fov, 30, 110, L.t("Field of view: higher shows more around you.",
                    "Champ de vision : plus haut, on voit plus large."), v -> p.fov = v, Ui::whole);
            section(L.t("Free view and photo", "Vue libre et photo"));
            keyRow(L.t("Free view key", "Touche vue libre"), L.t(
                    "Look around your character without turning it. The wheel zooms. Hold the zoom key to turn its head.",
                    "Regarde autour de ton personnage sans le faire tourner. La molette zoome. Maintiens la touche de zoom pour tourner sa tête."),
                    ClientEvents.FREE);
            photoKey();
            fold("optic", L.t("OptiFine zoom", "Zoom OptiFine"), () -> opticZoom(s));
            fold("view", L.t("More view options", "Plus d'options de vue"), () -> {
                toggle(L.t("Body follows camera", "Corps aligné"), s.alignBody, L.t(
                        "Your body always faces where the camera looks.",
                        "Le corps reste toujours tourné vers la direction de la caméra."),
                        () -> s.alignBody = !s.alignBody);
                toggle(L.t("F5 view lock", "Verrou vue F5"), s.lockView, L.t(
                        "Stops the game or other mods from changing your view. It is also restored when you come back.",
                        "Empêche le jeu ou d'autres mods de changer ta vue. Elle est aussi reprise à ton retour."),
                        () -> s.lockView = !s.lockView);
                button(L.t("Free view", "Vue libre"), s.freeViewToggle ? L.t("Toggle", "Bascule")
                        : L.t("Hold", "Maintenir"), L.t("Hold: active while the key is down. Toggle: press once to enter, once to leave.",
                        "Maintenir : active tant que la touche est enfoncée. Bascule : un appui pour entrer, un pour sortir."),
                        () -> {
                            FreeLook.stop();
                            s.freeViewToggle = !s.freeViewToggle;
                        });
                slider(L.t("Responsiveness", "Réactivité"), p.smoothing, 2, 30,
                        L.t("How fast the camera reaches new settings. Low is smooth, high is snappy.",
                                "Vitesse des transitions de la caméra. Bas : fluide. Haut : sec."),
                        v -> p.smoothing = v, Ui::whole);
            });
            fold("zoom", L.t("Mouse wheel zoom", "Zoom à la molette"), () -> {
                slider(L.t("Zoom speed", "Vitesse du zoom"), s.zoomStep, 0.05, 0.4,
                        L.t("How much each wheel notch zooms.", "Puissance de chaque cran de molette."),
                        v -> s.zoomStep = v, Ui::percent);
                toggle(L.t("Zoom lock", "Bloquer le zoom"), s.zoomLocked, L.t(
                        "The mouse wheel no longer changes the normal camera zoom.",
                        "La molette ne change plus le zoom de la caméra normale."),
                        () -> s.zoomLocked = !s.zoomLocked);
                toggle(L.t("Zoom needs key", "Zoom avec touche"), s.zoomNeedsCtrl, L.t(
                        "ON: zoom only while the zoom key is held, so the wheel still changes your hotbar slot.",
                        "OUI : zoom seulement avec la touche, la molette continue de changer de case."),
                        () -> s.zoomNeedsCtrl = !s.zoomNeedsCtrl);
                keyRow(L.t("Zoom key", "Touche de zoom"), L.t("Key to hold while scrolling to zoom. In free view, it turns the head.",
                        "Touche à maintenir pendant la molette pour zoomer. En vue libre, elle tourne la tête."), ClientEvents.ZOOM);
                toggle(L.t("Zoom out of first person", "Dézoomer depuis la 1re personne"), s.zoomFromFirst, L.t(
                        "In first person, zoom key + wheel glides out to the mod camera, and back in when you zoom all the way.",
                        "En première personne, touche de zoom + molette recule en douceur vers la caméra du mod, et y revient en zoomant à fond."),
                        () -> s.zoomFromFirst = !s.zoomFromFirst);
                toggle(L.t("Invert zoom", "Inverser le zoom"), s.invertZoom,
                        L.t("Reverses the wheel direction for zooming.", "Inverse le sens de la molette pour le zoom."),
                        () -> s.invertZoom = !s.invertZoom);
            });
            fold("resetCamera", L.t("Reset", "Réinitialiser"), () -> {
                reset(L.t("Reset this mode", "Réinitialiser ce mode"), L.t(
                        "Framing, zoom, FOV and responsiveness of the current mode only.",
                        "Cadrage, zoom, FOV et réactivité du mode actuel seulement."), s::resetCurrent);
                reset(L.t("Reset camera", "Réinit. toute la caméra"), L.t(
                        "All camera options, the three modes, the zoom key and the free view key.",
                        "Toutes les options caméra, les trois modes, les touches de zoom et de vue libre."), () -> {
                    FreeLook.stop();
                    s.resetCamera();
                    ClientEvents.resetKeys(ClientEvents.ZOOM, ClientEvents.FREE, ClientEvents.PHOTO, ClientEvents.LOOK);
                });
            });
        } else if (tab == 1) {
            section(L.t("Layout", "Disposition"));
            button(L.t("Move & resize elements", "Déplacer et redimensionner"), "", L.t(
                    "Opens the editor: drag elements, resize them with the wheel.",
                    "Ouvre l'éditeur : fais glisser les éléments, change leur taille à la molette."),
                    () -> open(new HudEditor()));
            button(L.t("Interface profiles", "Profils d'interface"), "", L.t(
                    "Save your interface, send it to a friend as a text, or import one. It fits your screen by itself.",
                    "Enregistre ton interface, envoie-la à un ami en texte, ou importe la sienne. Elle s'adapte à ton écran."),
                    () -> open(new HudProfileScreen()));
            slider(L.t("All elements size", "Taille de tout"), s.hudScale, 0.5, 2.0,
                    L.t("Size of the whole interface at once.", "Taille de toute l'interface d'un coup."),
                    v -> s.hudScale = v, Ui::percent);
            slider(L.t("Interface opacity", "Opacité interface"), s.hudOpacity, 0.1, 1.0, L.t(
                    "Transparency of the game interface. Each element can also be set in the editor.",
                    "Transparence de l'interface du jeu. Chaque élément se règle aussi dans l'éditeur."),
                    v -> s.hudOpacity = v, Ui::percent);
            section(L.t("Window", "Fenêtre"));
            toggle("Borderless", s.borderless, L.t("Full screen window without borders: fast Alt+Tab.",
                    "Fenêtre plein écran sans bordure : Alt+Tab rapide."), Borderless::toggle);
            toggle(L.t("HDR friendly", "Compatible HDR"), s.borderlessHdr, L.t(
                    "With Borderless: keeps Windows HDR by making the window one pixel taller.",
                    "Avec Borderless : garde le HDR de Windows grâce à une fenêtre plus haute d'un pixel."),
                    () -> s.borderlessHdr = !s.borderlessHdr);
            fold("announce", L.t("On-screen announcements", "Annonces à l'écran"), () -> {
                slider(L.t("Announcement size", "Taille des annonces"), s.announceScale, 0.3, 1.0, L.t(
                        "Big titles of the server, saga cards, regions, invasions, trophies and the fight alert.",
                        "Grands titres du serveur, sagas, régions, invasions, trophées et alerte de combat."),
                        v -> s.announceScale = v, Ui::percent);
                slider(L.t("Announcement opacity", "Opacité des annonces"), s.announceAlpha, 0, 1.0, L.t(
                        "Lower: you see the fight through them. 0% hides them.",
                        "Plus bas : tu vois le combat à travers. 0% les cache."),
                        v -> s.announceAlpha = v, Ui::percent);
                toggle(L.t("Only in combat", "Seulement en combat"), s.announceCombat, L.t(
                        "ON: size and opacity change only during a fight, until 10 seconds after the last hit. OFF: all the time.",
                        "OUI : taille et opacité changent seulement pendant un combat, jusqu'à 10 secondes après le dernier coup. NON : tout le temps."),
                        () -> s.announceCombat = !s.announceCombat);
            });
            fold("elements", L.t("Game elements", "Éléments du jeu"), () -> {
                element(L.t("Chat", "Chat"), HudLayout.CHAT);
                element(L.t("Health hearts", "Cœurs"), "minecraft:player_health");
                element(L.t("Armor bar", "Barre d'armure"), "minecraft:armor_level");
                element(L.t("Food bar", "Faim"), "minecraft:food_level");
                element(L.t("XP bar", "Barre d'XP"), "minecraft:experience_bar");
                toggle(L.t("Mastery bar", "Barre de mastery"), s.masteryBar, L.t(
                        "Your current form and its mastery replace the XP bar. Without a form, the XP bar comes back.",
                        "Ta forme en cours et sa mastery remplacent la barre d'XP. Sans forme, la barre d'XP revient."),
                        () -> s.masteryBar = !s.masteryBar);
                toggle(L.t("Hide my own name", "Cacher mon pseudo"), s.hideOwnName, L.t(
                        "In F5, your name, rank and title no longer show above you. You still see those of other players, and they still see yours.",
                        "En F5, ton pseudo, ton grade et ton titre ne s'affichent plus au-dessus de toi. Tu vois toujours ceux des autres, et eux voient le tien."),
                        () -> s.hideOwnName = !s.hideOwnName);
                toggle(L.t("Flight icon", "Icône de vol"), !s.hideFlightIcon, L.t(
                        "The small flight icon next to the hotbar.", "La petite icône de vol à côté de la barre 1-9."),
                        () -> s.hideFlightIcon = !s.hideFlightIcon);
            });
            fold("server", L.t("Server elements", "Éléments du serveur"), () -> {
                toggle("Story Quest", !s.hideStoryQuest, L.t("The story quest on the right of the screen.",
                        "La mission d'histoire à droite de l'écran."), () -> s.hideStoryQuest = !s.hideStoryQuest);
                toggle("Side Quest", !s.hideSideQuest, L.t("The side quest on the right of the screen.",
                        "La mission secondaire à droite de l'écran."), () -> s.hideSideQuest = !s.hideSideQuest);
                toggle(L.t("Press O reminder", "Rappel Press O"), !s.hideMissionsHint, L.t(
                        "The message Press O to check your missions. Hidden: it never comes back, only the book stays.",
                        "Le message Press O to check your missions. Masqué : il ne revient jamais, seul le livre reste."),
                        () -> s.hideMissionsHint = !s.hideMissionsHint);
                toggle(L.t("Missions book", "Livre des missions"), !s.hideMissionsBook, L.t(
                        "The book and its key (O) at the bottom right. Hidden: the Press O reminder goes too, but the key still works.",
                        "Le livre et sa touche (O) en bas à droite. Masqué : le rappel Press O part aussi, mais la touche marche toujours."),
                        () -> s.hideMissionsBook = !s.hideMissionsBook);
            });
            fold("hotbar", L.t("Hotbar and chat position", "Place de la barre et du chat"), () -> {
                button(L.t("Hotbar 1-9", "Barre 1-9"), s.hotbarVertical ? L.t("Vertical", "Verticale")
                        : L.t("Horizontal", "Horizontale"), L.t("Lays the item bar flat or standing on the left.",
                        "Barre d'objets à l'horizontale ou debout à gauche."), () -> {
                    s.hotbarVertical = !s.hotbarVertical;
                    s.layout.remove(HudLayout.HOTBAR);
                });
                button(L.t("Preset: bar left, chat right", "Barre à gauche, chat à droite"), "", L.t(
                        "Ready-made layout: vertical hotbar, chat at the top right.",
                        "Disposition toute prête : barre verticale, chat en haut à droite."), this::preset);
            });
            slider(L.t("Ki weapons", "Armes de ki"), s.kiWeaponView, 0, 100, L.t(
                    "How much of your blade, scythe or claw you see in first person. 0 hides it, 100 is normal.",
                    "Ce que tu vois de ta lame, faux ou griffe en première personne. 0 : cachée, 100 : normal."),
                    v -> s.kiWeaponView = (int) Math.round(v), v -> Math.round(v) + "%");
            section(L.t("Auras", "Auras"));
            toggle(L.t("Hide aura stones", "Cacher les pierres d'aura"), s.hideAuraRocks, L.t(
                    "The small stones that auras tear from the ground no longer show. Also in photo mode.",
                    "Les petites pierres que les auras arrachent du sol ne s'affichent plus. Aussi dans le mode photo."),
                    () -> s.hideAuraRocks = !s.hideAuraRocks);
            toggle(L.t("Hide my aura", "Cacher mon aura"), s.hideOwnAura, L.t(
                    "First person only: your own aura, its lightning and its stones no longer cover the screen. You still see those of other players, and yours in F5.",
                    "Première personne seulement : ton aura, ses éclairs et ses pierres ne couvrent plus l'écran. Tu vois toujours celles des autres, et la tienne en F5."),
                    () -> s.hideOwnAura = !s.hideOwnAura);
            toggle(L.t("Hide my aura in flight", "Cacher mon aura en vol"), s.hideFlightAura, L.t(
                    "First person only: the veil of your aura disappears while you fly, and comes back when you land.",
                    "Première personne seulement : le voile de ton aura disparaît quand tu voles, et revient quand tu te poses."),
                    () -> s.hideFlightAura = !s.hideFlightAura);
            fold("resetInterface", L.t("Reset", "Réinitialiser"), () -> {
                reset(L.t("Reset interface", "Réinitialiser l'interface"), L.t(
                        "Positions, sizes, hidden elements and erased zones go back to default.",
                        "Positions, tailles, éléments masqués et zones effacées reviennent à l'origine."),
                        s::resetInterface);
                reset(L.t("Reset display", "Réinitialiser l'affichage"), L.t("Window options go back to default.",
                        "Les options de fenêtre reviennent à l'origine."), s::resetDisplay);
            });
        } else if (tab == 2) {
            section(L.t("Shortcuts", "Raccourcis"));
            button(L.t("Edit shortcuts", "Modifier les raccourcis"), "", L.t(
                    "Names, commands and icons of every wheel (8 per wheel).",
                    "Noms, commandes et icônes de toutes les roues (8 par roue)."), () -> open(new WheelEditor()));
            keyRow(L.t("Key", "Touche"), L.t("Key to hold to open the wheel.",
                    "Touche à maintenir pour ouvrir la roue."), ClientEvents.WHEEL);
            toggle(L.t("Better lobby map", "Carte du lobby améliorée"), s.lobbyMapExtras, L.t(
                    "On /lobbymap: favorite NPCs, last visited, and NPCs to put on your wheels.",
                    "Sur /lobbymap : PNJ favoris, derniers visités, et PNJ à mettre dans tes roues."),
                    () -> s.lobbyMapExtras = !s.lobbyMapExtras);
            toggle(L.t("List of my homes", "Liste de mes homes"), s.wheelHomes, L.t(
                    "On the Home shortcut, push the cursor out of the wheel: the list of your own homes opens. Release on one to go there.",
                    "Sur le raccourci Home, pousse le curseur hors de la roue : la liste de tes homes s'ouvre. Relâche sur l'un d'eux pour y aller."),
                    () -> {
                        s.wheelHomes = !s.wheelHomes;
                        if (s.wheelHomes) Homes.refresh();
                    });
            toggle(L.t("Left click goes back", "Clic gauche : retour"), s.wheelLeftBack, L.t(
                    "While the wheel is open, left click shows the previous wheel. On an empty wheel, click a slot to fill it, or the center to go back.",
                    "Pendant que la roue est ouverte, le clic gauche montre la roue précédente. Sur une roue vide, clique une part pour la remplir, ou le centre pour revenir."),
                    () -> s.wheelLeftBack = !s.wheelLeftBack);
            section(L.t("Look", "Apparence"));
            button(L.t("Wheel style", "Style de roue"), WheelSkin.name(s.wheelStyle), L.t(
                    "Three looks: the server's wheel, the mod's first wheel, and the Dragon Balls. Click to see the next one on the left.",
                    "Trois styles : la roue du serveur, la première roue du mod et les boules de cristal. Clique pour voir le suivant à gauche."),
                    () -> s.wheelStyle = (s.wheelStyle + 1) % WheelSkin.COUNT);
            button(L.t("Wheel colors", "Couleurs de la roue"), WheelSkin.colors(s.wheelColors), L.t(
                    "Original, the theme chosen for the menus, or your own colors. Works with the three styles.",
                    "D'origine, le thème choisi pour les menus, ou tes propres couleurs. Marche avec les trois styles."),
                    () -> s.wheelColors = (s.wheelColors + 1) % 3);
            if (s.wheelColors == 2) button(L.t("Choose my colors", "Choisir mes couleurs"), "", L.t(
                    "One color or a gradient. The menus can use it too: Customize > Themes > My colors.",
                    "Une couleur ou un dégradé. Les menus peuvent aussi l'utiliser : Personnalisation > Thèmes > Mes couleurs."),
                    () -> open(new ColorScreen(this)));
            fold("wheels", L.t("Add and delete wheels", "Ajouter et supprimer"), () -> {
                keyRow(L.t("Add a wheel", "Ajouter une roue"), L.t(
                        "While the wheel is open. 20 wheels maximum. Right click: next wheel.",
                        "Pendant que la roue est ouverte. 20 roues maximum. Clic droit : roue suivante."),
                        ClientEvents.WHEEL_ADD);
                keyRow(L.t("Delete a wheel", "Supprimer une roue"), L.t(
                        "While the wheel is open. A wheel with shortcuts asks for a second press.",
                        "Pendant que la roue est ouverte. Une roue avec des raccourcis demande un second appui."),
                        ClientEvents.WHEEL_REMOVE);
            });
            fold("look", L.t("Size, opacity, sound", "Taille, opacité, son"), () -> {
                slider(L.t("Size", "Taille"), s.wheelRadius, 60, 110, L.t("Radius of the wheels.", "Rayon des roues."),
                        v -> s.wheelRadius = (int) Math.round(v), Ui::whole);
                slider(L.t("Opacity", "Opacité"), s.wheelOpacity, 0.2, 0.9,
                        L.t("How solid the wheel background is.", "Transparence du fond des roues."),
                        v -> s.wheelOpacity = v, Ui::percent);
                slider(L.t("Whole wheel", "Roue entière"), s.wheelAllOpacity, 0.2, 1.0,
                        L.t("Transparency of the whole wheel, icons and text included.",
                                "Transparence de toute la roue, icônes et texte compris."),
                        v -> s.wheelAllOpacity = v, Ui::percent);
                toggle("Animation", s.wheelAnimation, L.t("Small opening animation. OFF: instant.",
                        "Petite animation d'ouverture. NON : instantané."), () -> s.wheelAnimation = !s.wheelAnimation);
                toggle(L.t("Sound", "Son"), s.wheelSound, L.t("The server's wheel sound when it opens or changes.",
                        "Le son de la roue du serveur à l'ouverture et au changement."), () -> s.wheelSound = !s.wheelSound);
            });
            fold("resetWheel", L.t("Reset", "Réinitialiser"), () -> {
                reset(L.t("Reset wheels", "Réinitialiser les roues"), L.t(
                        "Warning: all your wheels are replaced by the two default ones.",
                        "Attention : toutes tes roues sont remplacées par les deux roues d'origine."),
                        () -> {
                            s.resetWheel();
                            ClientEvents.resetKeys(ClientEvents.WHEEL, ClientEvents.WHEEL_ADD, ClientEvents.WHEEL_REMOVE);
                        });
            });
        } else if (tab == 4) {
            section(L.t("Time rifts", "Timerifts"));
            toggle(L.t("Back to time rifts", "Retour aux timerifts"), s.riftReturn, L.t(
                    "After a cleared time rift and /exit, sends you back to the time rifts.",
                    "Après une timerift terminée puis /exit, te renvoie aux timerifts."),
                    () -> s.riftReturn = !s.riftReturn);
            toggle(L.t("Automatic /exit", "/exit automatique"), s.riftAutoExit, L.t(
                    "Sends /exit for you when a time rift is cleared. Needs Back to time rifts.",
                    "Envoie /exit à ta place quand une timerift est terminée. Nécessite Retour aux timerifts."),
                    () -> s.riftAutoExit = !s.riftAutoExit);
            section(L.t("Dungeons", "Donjons"));
            toggle(L.t("Leave finished dungeons", "Quitter les donjons finis"), s.dungeonExit, L.t(
                    "Sends /exit for you once the dungeon is won and its rewards are given. No teleport after that.",
                    "Envoie /exit à ta place une fois le donjon gagné et les récompenses données. Aucune téléportation ensuite."),
                    () -> s.dungeonExit = !s.dungeonExit);
            slider(L.t("Dungeon exit delay", "Délai de sortie"), s.dungeonExitDelayMs / 1000.0, 0, 5, L.t(
                    "Wait between the death of the dungeon boss and /exit. At 0, you leave as soon as the rewards are given.",
                    "Attente entre la mort du boss du donjon et /exit. À 0, tu pars dès que les récompenses sont données."),
                    v -> s.dungeonExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
            toggle(L.t("Join my party", "Rejoindre ma party"), s.dungeonParty, L.t(
                    "A member of your DMZ party enters a dungeon and you have its key: you join by yourself, with your key. Never during a fight, a dungeon or a time rift.",
                    "Un membre de ta DMZ party entre dans un donjon et tu as sa clé : tu le rejoins tout seul, avec ta clé. Jamais pendant un combat, un donjon ou une timerift."),
                    () -> s.dungeonParty = !s.dungeonParty);
            toggle(L.t("Join my clan", "Rejoindre mon clan"), s.dungeonClan, L.t(
                    "The same for the dungeons of your clan members. Your key is used each time.",
                    "Pareil pour les donjons des membres de ton clan. Ta clé est utilisée à chaque fois."),
                    () -> s.dungeonClan = !s.dungeonClan);
            section(L.t("Fights", "Combats"));
            toggle(L.t("Fight alert", "Alerte de combat"), s.fightAlert, L.t(
                    "A big banner and a sound as soon as you can fight again: Money Tournament and Christmas fights.",
                    "Une grande annonce et un son dès que tu peux recombattre : Money Tournament et combats de Noël."),
                    () -> s.fightAlert = !s.fightAlert);
            toggle(L.t("Teleport window", "Fenêtre de téléportation"), s.fightPopup, L.t(
                    "When your next Money Tournament is ready, a window in the middle of the screen offers to take you to its NPC.",
                    "Quand ton prochain Money Tournament est prêt, une fenêtre au milieu de l'écran propose de t'emmener au PNJ."),
                    () -> s.fightPopup = !s.fightPopup);
            toggle(L.t("Automatic teleport", "Téléportation automatique"), s.fightTravel, L.t(
                    "Goes to the NPC without asking. Your movement keys are held just before and until you arrive, so the teleport is not cancelled.",
                    "Va au PNJ sans rien demander. Tes touches de marche sont bloquées juste avant et jusqu'à l'arrivée, pour ne pas annuler la téléportation."),
                    () -> s.fightTravel = !s.fightTravel);
            section(L.t("Sagas", "Sagas"));
            toggle(L.t("Saga quests in a row", "Enchaîner les sagas"), s.sagaChain, L.t(
                    "Start a saga quest: rewards, next chapter and next quest follow by themselves until the saga ends. /zmpusaga stops or resumes.",
                    "Démarre une quête de saga : récompenses, chapitre et quête suivants s'enchaînent jusqu'à la fin. /zmpusaga arrête ou reprend."),
                    () -> s.sagaChain = !s.sagaChain);
            section(L.t("Workshop", "Atelier"));
            button(L.t("Smelt, blocks, recipes", "Cuisson, blocs, recettes"), "", L.t(
                    "One menu, four tabs: smelt several items in a row, turn ingots into blocks, craft your saved recipes, count your chests. Also: /zmpuautosmelt and /zmpuautocraft.",
                    "Un menu, quatre onglets : cuire plusieurs objets à la suite, changer les lingots en blocs, fabriquer tes recettes, compter tes coffres. Aussi : /zmpuautosmelt et /zmpuautocraft."),
                    () -> open(new SmeltScreen()));
            toggle(L.t("Automatic blocks", "Blocs automatiques"), s.autoBlocks, L.t(
                    "Inventory full, with more than two slots of items that fit into blocks (ingots, raw ores, gems, coal...): they become blocks by themselves. Needs /craft (Patroller rank or higher).",
                    "Inventaire plein, avec plus de deux cases d'objets qui se rangent en blocs (lingots, minerais bruts, gemmes, charbon...) : ils deviennent des blocs tout seuls. Il faut /craft (grade Patroller ou plus)."),
                    () -> {
                        s.autoBlocks = !s.autoBlocks;
                        BlockEngine.retry();
                    });
            toggle(L.t("Buttons on crafting tables", "Boutons sur l'établi"), s.blockButton, L.t(
                    "On an open crafting table: everything into blocks in one click, and save a recipe. No rank needed.",
                    "Sur un établi ouvert : tout en blocs en un clic, et enregistrer une recette. Aucun grade nécessaire."),
                    () -> s.blockButton = !s.blockButton);
            toggle(L.t("Button on chests", "Bouton sur les coffres"), s.chestButton, L.t(
                    "On an open chest: count its content in your workshop.", "Sur un coffre ouvert : compte son contenu dans ton atelier."),
                    () -> s.chestButton = !s.chestButton);
            section(L.t("Planets", "Planètes"));
            toggle(L.t("Planet tracker", "Suivi des planètes"), s.planetTracker, L.t(
                    "Remembers every planet you destroy and its loot, from one session to the next.",
                    "Retient chaque planète que tu détruis et son loot, d'une session à l'autre."),
                    () -> s.planetTracker = !s.planetTracker);
            button(L.t("Destroyed planets", "Planètes détruites"), "", L.t(
                    "Your history: by planet, by loot, or in order. Also: /zmpuplanets.",
                    "Ton historique : par planète, par loot ou dans l'ordre. Aussi : /zmpuplanets."), () -> open(new PlanetScreen()));
            section(L.t("Farms", "Farms"));
            toggle(L.t("Farm in the background", "Farm en arrière-plan"), s.farmFocus, L.t(
                    "In /farms with the auto click on (B), switch to another window: the pause menu no longer opens and the farm goes on. No more F3+P.",
                    "Dans les /farms avec l'autoclick activé (B), passe sur une autre fenêtre : le menu pause ne s'ouvre plus et le farm continue. Plus besoin de F3+P."),
                    () -> s.farmFocus = !s.farmFocus);
            section(L.t("Item in hand", "Item en main"));
            toggle(L.t("Refill my hand", "Recharger ma main"), s.handRefill, L.t(
                    "The slot you hold shows how many you have in your whole inventory. When the stack runs out, another stack of the same item takes its place. Both hands.",
                    "La case tenue montre combien tu en as dans tout ton inventaire. Quand le stack est fini, un autre stack du même item prend sa place. Les deux mains."),
                    () -> s.handRefill = !s.handRefill);
            section(L.t("Auction house and vaults", "AH et vaults"));
            toggle(L.t("Auto sell button in /ah", "Bouton Vente auto dans /ah"), s.marketButton, L.t(
                    "The Auto sell button at the top left of /ah opens the sell menu.",
                    "Le bouton Vente auto, en haut à gauche de /ah, ouvre le menu de vente."),
                    () -> s.marketButton = !s.marketButton);
            toggle(L.t("Back to vaults", "Retour aux vaults"), s.vaultBack, L.t(
                    "Escape in a vault goes back to the vault menu. Escape again closes it. The inventory key closes right away.",
                    "Échap dans un vault revient au menu des vaults. Échap encore le ferme. La touche inventaire ferme directement."),
                    () -> s.vaultBack = !s.vaultBack);
            section(L.t("Start", "Démarrage"));
            toggle(L.t("Auto join server", "Connexion auto"), s.autoJoin, L.t(
                    "Joins %s as soon as the game starts. Hold Shift at launch to skip.",
                    "Rejoint %s dès le lancement du jeu. Maintiens Maj au lancement pour l'éviter.").formatted(AutoJoin.ADDRESS),
                    () -> s.autoJoin = !s.autoJoin);
            toggle(L.t("Keep the server pack", "Garder le pack du serveur"), s.keepPack, L.t(
                    "Loads the server's textures with the game and keeps them: no more red screen when you join, unless the pack was updated.",
                    "Charge les textures du serveur avec le jeu et les garde : plus d'écran rouge à la connexion, sauf si le pack a changé."),
                    () -> s.keepPack = !s.keepPack);
            toggle(L.t("Read my trophies", "Lire mes trophées"), s.trophyAuto, L.t(
                    "Once per launch, asks the server for your trophies without opening /trophies: your themes are ready.",
                    "Une fois par lancement, demande tes trophées au serveur sans ouvrir /trophies : tes thèmes sont prêts."),
                    () -> s.trophyAuto = !s.trophyAuto);
            fold("delays", L.t("Delays and loading screen", "Délais et chargement"), () -> {
                toggle(L.t("Loading screen", "Écran de chargement"), s.riftBlack, L.t(
                        "Shows a game loading screen over the spawn during the trip back.",
                        "Affiche un écran de chargement du jeu par-dessus le spawn pendant le retour."),
                        () -> s.riftBlack = !s.riftBlack);
                slider(L.t("Return delay", "Délai de retour"), s.riftDelay() / 1000.0, 0,
                        RiftLogic.MAX_DELAY_MS / 1000.0, L.t(
                                "Optional. Wait between reaching spawn and the warp command. 0 is fastest; raise it if the return fails.",
                                "Optionnel. Attente entre l'arrivée au spawn et la commande. 0 est le plus rapide ; augmente si le retour échoue."),
                        v -> s.riftDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
                slider(L.t("/exit delay", "Délai du /exit"), s.riftExitDelayMs / 1000.0, 0, 5, L.t(
                        "Time rifts: wait between the victory and /exit. Raise it if rewards are missing.",
                        "Timerifts : attente entre la victoire et /exit. Augmente si des récompenses manquent."),
                        v -> s.riftExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
                slider(L.t("Pause before a quest", "Pause avant la quête"), s.sagaDelay, 0, 30, L.t(
                        "Time to heal before the next saga quest starts.",
                        "Le temps de te soigner avant que la quête de saga suivante démarre."),
                        v -> s.sagaDelay = (int) Math.round(v), v -> Math.round(v) + " s");
            });
            fold("resetGeneral", L.t("Reset", "Réinitialiser"), () -> {
                reset(L.t("Reset these options", "Réinitialiser cet onglet"), L.t(
                        "Time rift, dungeon, saga, planet, block, alert, auction house, vault and start options.",
                        "Options timerift, donjons, sagas, planètes, blocs, alertes, AH, vaults et démarrage."), s::resetGeneral);
            });
        } else if (tab == 7) {
            section("Chat");
            toggle(L.t("Chat filter", "Filtre du chat"), s.chatFilter, L.t(
                    "Replaces swear words and insults with asterisks (*) in the chat. English, Spanish, Portuguese, French.",
                    "Remplace les grossièretés et les insultes du chat par des astérisques (*). Anglais, espagnol, portugais, français."),
                    () -> s.chatFilter = !s.chatFilter);
            button(L.t("Server announcements", "Annonces du serveur"), AdScreen.count(), L.t(
                    "Choose, one by one, the repeated server messages you no longer want in the chat.",
                    "Choisis, un par un, les messages répétés du serveur que tu ne veux plus dans le chat."),
                    () -> open(new AdScreen(this)));
            button(L.t("Chat tabs", "Onglets du chat"), ChatTabsScreen.count(), L.t(
                    "Up to 5 tabs above the open chat. Choose the name and the messages of each one: clan, private messages, party...",
                    "Jusqu'à 5 onglets au-dessus du chat ouvert. Choisis le nom et les messages de chacun : clan, messages privés, groupe..."),
                    () -> open(new ChatTabsScreen(this)));
            toggle(L.t("Emote bar", "Barre d'émotes"), s.emoteBar, L.t(
                    "The server's emotes above the typing line. One click adds one. The most used in the chat come first.",
                    "Les émotes du serveur au-dessus de la zone de saisie. Un clic en ajoute une. Les plus utilisées dans le chat sont devant."),
                    () -> s.emoteBar = !s.emoteBar);
            if (Emotes.ready()) button(L.t("Edit the emote bar", "Modifier la barre d'émotes"), EmoteScreen.state(), L.t(
                    "Your emotes, their order, and how transparent the bar is. Also: right click the bar in the chat.",
                    "Tes émotes, leur ordre et la transparence de la barre. Aussi : clic droit sur la barre dans le chat."),
                    () -> open(new EmoteScreen(this)));
            slider(L.t("Messages kept", "Messages gardés"), s.chatHistory, Settings.MIN_HISTORY, Settings.MAX_HISTORY, L.t(
                    "How far up you can scroll in the chat. The game keeps 100. Lower it on a small PC.",
                    "Jusqu'où tu peux remonter dans le chat. Le jeu en garde 100. Baisse-le sur un petit PC."),
                    v -> s.chatHistory = (int) Math.round(v / 100) * 100, v -> "" + Math.round(v / 100) * 100);
            toggle(L.t("Time of the messages", "Heure des messages"), s.chatTime, L.t(
                    "Shows your local time in front of each message, like [21:45].",
                    "Affiche ton heure locale devant chaque message, comme [21:45]."), () -> {
                s.chatTime = !s.chatTime;
                minecraft.gui.getChat().rescaleChat();
            });
            toggle(L.t("Keep the chat between lobbies", "Garder le chat entre les lobbys"), s.keepChat, L.t(
                    "Changing lobby or teleporting no longer empties the chat. It also stays if you leave and come back, until you close the game.",
                    "Changer de lobby ou te téléporter ne vide plus le chat. Il reste aussi si tu pars et reviens, jusqu'à la fermeture du jeu."),
                    () -> s.keepChat = !s.keepChat);
            toggle(L.t("Chat warning banner", "Banderole du chat"), !s.hideChatWarning, L.t(
                    "The banner Chat messages can't be verified when you join the server.",
                    "La banderole Chat messages can't be verified à l'arrivée sur le serveur."),
                    () -> s.hideChatWarning = !s.hideChatWarning);
            section(L.t("Auction house listings", "Mises en vente à l'AH"));
            toggle(L.t("Real item colors", "Vraies couleurs des items"), s.listingColors, L.t(
                    "The server writes color codes as letters: dlCharge Crate becomes Charge Crate, in its own colors.",
                    "Le serveur écrit les codes couleur en lettres : dlCharge Crate devient Charge Crate, dans ses couleurs."),
                    () -> s.listingColors = !s.listingColors);
            toggle(L.t("Group repeated listings", "Grouper les répétitions"), s.listingRepeats, L.t(
                    "Same player, same item: one line with a counter (x2, x3...) instead of a full chat. A new line after 30 seconds.",
                    "Même joueur, même item : une seule ligne avec un compteur (x2, x3...) au lieu d'un chat rempli. Nouvelle ligne après 30 secondes."),
                    () -> s.listingRepeats = !s.listingRepeats);
            button(L.t("Items and price alerts", "Items et alertes de prix"), "", L.t(
                    "Choose which listings show in the chat, and get a sound at your price.",
                    "Choisis quelles mises en vente s'affichent dans le chat, et reçois un son à ton prix."),
                    () -> open(new ListingScreen(false)));
            section(L.t("Ignored players", "Joueurs ignorés"));
            toggle(L.t("Hide their messages", "Cacher leurs messages"), s.ignoreOn, L.t(
                    "OFF: their messages come back, but the list and the notes are kept.",
                    "NON : leurs messages reviennent, mais la liste et les notes sont gardées."),
                    () -> s.ignoreOn = !s.ignoreOn);
            button(L.t("Ignored list", "Liste des ignorés"), "" + s.ignored.size(), L.t(
                    "Add or unblock a player, and write a note to remember why.",
                    "Ajoute ou débloque un joueur, et écris une note pour te souvenir de la raison."),
                    () -> open(new IgnoreScreen()));
            fold("chatMore", L.t("More chat options", "Plus d'options du chat"), () -> {
                toggle(L.t("Show the tabs", "Afficher les onglets"), s.chatTabs, L.t(
                        "OFF: the chat shows everything, without tabs. Your tabs are kept.",
                        "NON : le chat montre tout, sans onglets. Tes onglets sont gardés."), () -> {
                    s.chatTabs = !s.chatTabs;
                    ChatTabs.select(0);
                });
                button(L.t("Reset the emote order", "Ordre des émotes d'origine"), "", L.t(
                        "The bar follows the emotes written in the chat. This starts over.",
                        "La barre suit les émotes écrites dans le chat. Ceci repart de zéro."), () -> {
                    s.emotes.clear();
                    s.emotePick = null;
                });
            });
            fold("resetChat", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset these options", "Réinitialiser cet onglet"), L.t(
                    "Chat filter, server announcements, tabs, emotes, messages kept and warning banner. The ignored list is kept.",
                    "Filtre du chat, annonces du serveur, onglets, émotes, messages gardés et banderole. La liste des ignorés est gardée."), s::resetChat));
        } else {
            section(L.t("Discover", "Découvrir"));
            button(L.t("What's new", "Nouveautés"), "", L.t("The latest version first, then the previous updates.",
                    "La dernière version d'abord, puis les mises à jour précédentes."),
                    () -> open(new NewsScreen(this, Features.newest())));
            button(L.t("Tutorial", "Tutoriel"), "", L.t("The guide of the mod, page by page.",
                    "Le guide du mod, page par page."), () -> open(new TutorialScreen(this)));
            button(L.t("Replay setup", "Revoir la configuration"), "", L.t("The animated first launch guide, to choose again.",
                    "Le guide animé du premier lancement, pour refaire tes choix."), () -> open(new SetupScreen(this)));
            section(L.t("The mod", "Le mod"));
            button(L.t("Language", "Langue"), L.NAMES[L.index()],
                    L.t("Language of the mod's menus.", "Langue des menus du mod."),
                    () -> s.language = L.CODES[(L.index() + 1) % L.CODES.length]);
            fold("resetAll", L.t("Reset", "Réinitialiser"), () -> {
                reset(L.t("Reset ALL the mod", "TOUT réinitialiser"), L.t(
                        "Every option of the mod, its keys, all wheels and the ignored players. Only the language is kept.",
                        "Toutes les options du mod, ses touches, les roues et les joueurs ignorés. Seule la langue est gardée."), () -> {
                    FreeLook.stop();
                    resetAll(s);
                });
            });
            withLove();
        }
    }

    /** Le mot de l'auteur : deux lignes de texte par ligne de réglage, pour défiler avec le reste. */
    private void withLove() {
        if (collecting != null) return;
        section(L.t("With love", "Avec amour"));
        words.clear();
        paragraph(L.t("Made with Claude, for the ZenkaiSMP server, to make every day of play a little nicer.",
                "Créé avec Claude, pour le serveur ZenkaiSMP, pour rendre chaque partie un peu plus agréable."), Ui.TEXT);
        paragraph(L.t("A better camera, a HUD your way, and your shortcuts one flick away.",
                "Une meilleure caméra, une interface à ton goût et tes raccourcis à portée de main."), Ui.LABEL);
        paragraph(L.t("Got an idea or a suggestion? Add @Xaalren on Discord and send a DM!",
                "Une idée, une suggestion ? Ajoute @Xaalren sur Discord et envoie un DM !"), Ui.VALUE);
        paragraph(L.t("Thank you for playing with it. Train hard, have fun, and see you on the server!",
                "Merci de l'utiliser. Entraîne-toi bien, amuse-toi et à bientôt sur le serveur !"), Ui.TEXT);
        paragraph(L.t("Want to support? Zeni donations to Off_ (that's me in game) are very welcome. No pressure... but my Saiyan eats a LOT.",
                "Envie de soutenir ? Les dons de zenis à Off_ (c'est moi en jeu, mdr) sont les bienvenus. Aucune obligation... mais mon Saiyan mange BEAUCOUP."), Ui.VALUE);
        paragraph(L.t("Unofficial mod, made by a player", "Mod non officiel, créé par un joueur"), Ui.MUTED);
        for (int i = 0; i < words.size(); i += 2) {
            Words first = words.get(i), second = i + 1 < words.size() ? words.get(i + 1) : null;
            rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> {
                Ui.draw(g, first.text(), x + (w - font.width(first.text())) / 2, y, first.color());
                if (second != null) Ui.draw(g, second.text(), x + (w - font.width(second.text())) / 2, y + 9, second.color());
            }));
        }
        button(copied ? L.t("Copied! See you on Discord", "Copié ! À vite sur Discord")
                : L.t("Copy my Discord name", "Copier le pseudo Discord"), "", "Discord: Xaalren", () -> {
            minecraft.keyboardHandler.setClipboard("Xaalren");
            copied = true;
        });
    }

    private void paragraph(String text, int color) {
        for (FormattedCharSequence part : font.split(Ui.text(text), rightW - 18)) words.add(new Words(part, color));
        words.add(new Words(FormattedCharSequence.EMPTY, color));
    }

    /** Indépendant de la caméra du mod : visible même si elle est désactivée. */
    private void opticZoom(Settings s) {
        keyRow(L.t("Key to hold", "Touche à maintenir"), L.t(
                "Zooms on what you aim at while held, like OptiFine. No key at first. Delete: removes the key.",
                "Zoome sur ce que tu vises tant qu'elle est maintenue, comme OptiFine. Aucune touche au départ. Suppr : enlève la touche."),
                ClientEvents.LOOK);
        slider(L.t("Strength", "Puissance"), s.zoomPower, Zoom.MIN, Zoom.MAX, L.t("How much closer it looks. OptiFine: 4.",
                "De combien l'image se rapproche. OptiFine : 4."), v -> s.zoomPower = v, v -> String.format("x%.1f", v));
    }

    private void photoKey() {
        keyRow(L.t("Photo mode key", "Touche mode photo"), L.t(
                "Hides the interface and frees the camera for screenshots. Everything comes back on exit.",
                "Cache l'interface et libère la caméra pour les captures. Tout revient à la sortie."),
                ClientEvents.PHOTO);
    }

    /** Barre verticale à gauche, chat en haut à droite. */
    private void preset() {
        Settings s = Settings.get();
        s.hotbarVertical = true;
        s.layout.remove(HudLayout.HOTBAR);
        s.layout.remove(HudLayout.CHAT);
        double[] chat = HudLayout.shown(HudLayout.CHAT, width, height);
        Settings.Element e = s.element(HudLayout.CHAT);
        e.dx = (width - chat[2] - 4 - chat[0]) / width;
        e.dy = (4 - chat[1]) / height;
    }

    private void bind(InputConstants.Key key) {
        KeyBind.set(binding, key);
        binding = null;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                binding = null;
                rebuildWidgets();
            } else {
                // Cette touche-là est facultative : Suppr l'enlève.
                boolean none = binding == ClientEvents.LOOK && keyCode == GLFW.GLFW_KEY_DELETE;
                bind(none ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode));
            }
            return true;
        }
        // Échap vide d'abord la recherche.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) {
            searchBox.setValue("");
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (binding != null) {
            bind(InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (rows.size() > visible && mouseX >= rightX) {
            scroll -= (int) Math.signum(scrollY);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int gap = rightX - 6 - leftW;
        int plateW = Math.min(180, gap - 8);
        if (plateW >= 130) {
            int cx = 6 + leftW + gap / 2;
            Ui.frame(g, cx - plateW / 2, 3, plateW, 27);
            g.blit(Ui.EMBLEM, cx - plateW / 2 + 7, 7, 18, 18, 0f, 0f, 64, 64, 64, 64);
            Ui.center(g, ZenkaiSMPUtilities.NAME, cx + 11, 13, plateW - 42, 0xFF5BE4F0);
        }

        // Le panneau de gauche glisse à chaque changement d'onglet.
        double t = Math.min(1, (System.nanoTime() - changedAt) / 2.5e8);
        float slide = (float) (-(1 - t) * (1 - t) * (1 - t) * (leftW + 8));
        g.pose().pushPose();
        g.pose().translate(slide, 0, 0);
        Ui.frame(g, 6, panelY, leftW, panelH);
        Ui.banner(g, 6 + leftW / 2, panelY + 7, leftW - 20, tabNames()[tab]);
        g.pose().popPose();
        if (t >= 1) {
            Visuals.draw(g, tab, 16, leftW - 20, panelY + 32, panelY + panelH - 6, (System.nanoTime() % 1_000_000_000_000L) / 1.0e9);
        }

        Ui.frame(g, rightX, panelY, rightW, panelH);
        Ui.banner(g, rightX + rightW / 2, panelY + 7, rightW - 24, L.t("Settings", "Réglages"));
        Market.field(g, searchBox);
        Ui.scrollbar(g, rightX + rightW - 7, panelY + 48, visible * 18, scroll * 18, (rows.size() - visible) * 18);
    }
}
