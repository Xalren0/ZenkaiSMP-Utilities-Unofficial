package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Deux panneaux sur les côtés, le personnage reste visible au centre. Ici : onglets, recherche, favoris, clavier et dessin. */
public final class ConfigScreen extends ConfigTabs {
    /**
     * Icônes d'origine des onglets, dans l'ordre de tabNames. Les numéros ne changent pas : les icônes choisies par
     * les joueurs sont rangées avec. 3 (Affichage) et 8 (Tutoriel) ne servent plus, réunis avec 1 et 5.
     */
    static final String[] TABS = {"minecraft:spyglass", "minecraft:painting", "minecraft:compass",
            "minecraft:glass_pane", "minecraft:clock", "minecraft:poppy", "minecraft:hopper",
            "minecraft:writable_book", "minecraft:book", "minecraft:brush", "minecraft:nether_star", "minecraft:tripwire_hook", "minecraft:leather_chestplate", "minecraft:blaze_powder"};
    /** Les catégories d'origine : le visuel, les outils, le social et les infos. Le joueur peut déplacer les onglets (order). */
    static final int[][] GROUPS = {{0, 1, SKINS, 9}, {FAVORITES, 2, COMBAT, 6, 4}, {KEYS, 7, 5}};
    private static final int COUNT = Arrays.stream(GROUPS).mapToInt(group -> group.length).sum();
    private static final int WIDEST = 5;
    /** Largeur gardée entre les panneaux : cinq icônes de 16. En dessous de ONE_LINE, une ligne ne suffit plus. */
    private static final int MIN_GAP = 96, ONE_LINE = 28 * COUNT - 6 * GROUPS.length + 12 * (GROUPS.length - 1) + 26;

    /** Recherche en cours, gardée quand on revient d'un sous-menu. */
    private static String search = "";
    private EditBox searchBox;
    private List<Entry> catalog = List.of();
    private final MenuDrag drag = new MenuDrag();

    private static long changedAt;
    private int leftW, rightX, panelY, panelH;

    /** Ouvert sur les réglages des automatismes. */
    static ConfigScreen automations() {
        tab = Settings.get().lastTab = 4;
        scroll = 0;
        search = "";
        return new ConfigScreen();
    }

    static List<List<Integer>> groups() {
        return MenuLogic.clean(Settings.get().menuOrder, GROUPS);
    }

    /** Tous les onglets, dans l'ordre du joueur. */
    static List<Integer> order() {
        return groups().stream().flatMap(List::stream).toList();
    }

    /** Icône d'un onglet : celle choisie par le joueur, sinon celle d'origine. */
    static String icon(int index) {
        return Settings.get().tabIcons.getOrDefault("" + index, TABS[index]);
    }

    static String[] tabNames() {
        return new String[]{L.t("Camera", "Caméra"), L.t("Interface", "Interface"), L.t("Wheel", "Roue"),
                "", L.t("Automations", "Automatismes"), L.t("Info", "Infos"), L.t("Auto menus", "Menus auto"), "Chat",
                "", L.t("Customize", "Personnalisation"), L.t("Favorites", "Favoris"), L.t("Keybinds", "Touches"), "Skins", L.t("Combat", "Combat")};
    }

    @Override
    protected void init() {
        // Ouvrir le menu ne change jamais la vue du joueur (F5 ou vue libre).
        if (tab < 0) tab = Settings.get().lastTab;
        rightW = Math.min(190, width / 2 - 10);
        // La place des icônes d'abord ; trop étroit, le panneau de gauche disparaît.
        leftW = Math.min(140, width - rightW - 12 - MIN_GAP);
        if (leftW < 90) leftW = 0;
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
            ids.putIfAbsent(entry.tab() + ":" + entry.label(), source.id());
            all.add(new Entry(entry.tab(), source.id(), entry.label(), entry.tip(), entry.row()));
        }
        catalog = all;
    }

    private List<Entry> everything() {
        List<Entry> found = collecting = new ArrayList<>();
        try {
            for (int index : order()) {
                if (index == FAVORITES) continue;
                building = index;
                if (index == 6) menus();
                else if (index == 9) looks();
                else build(index);
            }
        } finally {
            collecting = null;
        }
        // Le fast spell a quitté l'onglet Roue : les favoris du joueur le suivent.
        Settings.get().favorites.replaceAll(id -> id.startsWith("2:") && found.stream().noneMatch(e -> e.id().equals(id))
                && found.stream().anyMatch(e -> e.id().equals(COMBAT + id.substring(1))) ? COMBAT + id.substring(1) : id);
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
        button(L.t("Auto drop", "Jeter tout seul"), "", L.t("The items you never want to keep", "Les objets que tu ne veux jamais garder"), () -> open(new DropScreen()));
        button(L.t("Favorite items", "Objets favoris"), "", L.t("The items you can no longer drop", "Les objets que tu ne peux plus jeter"), () -> open(new DropScreen(DropScreen.KEEP)));
        button(L.t("Auto vault", "Vaults auto"), "", L.t("Chosen items go to your vaults", "Les objets choisis vont dans tes vaults"), () -> open(new DropScreen(DropScreen.VAULT)));
        button("Keycraft", "", L.t("The /keyforge keys, made from nearby chests", "Les clés de /keyforge, depuis les coffres proches"), () -> open(new KeyForgeScreen()));
    }

    private void looks() {
        String[] names = CustomScreen.pages();
        for (int i = 0; i < names.length; i++) {
            int page = i;
            button(names[i], "", L.t("Opens the Customize menu.", "Ouvre le menu Personnalisation."), () -> open(new CustomScreen(this, page)));
        }
    }

    private void results() {
        for (int index : order()) {
            boolean titled = false;
            // Les noms avant les descriptions.
            for (int wanted = 3; wanted > 0; wanted--) {
                for (Entry entry : catalog) {
                    if (entry.tab() != index || SearchLogic.score(search, entry.label(), entry.tip() + ' ' + entry.id() + ' ' + tabNames()[index]) != wanted) continue;
                    if (!titled) section(tabNames()[index]);
                    titled = true;
                    rows.add(starred(entry.id(), entry.row()));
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
            for (Entry entry : catalog) if (entry.id().equals(id)) rows.add(starred(id, entry.row()));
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

    /** Les menus en bas de l'écran, par catégorie ; une catégorie par ligne si la place manque. */
    private void addTabs() {
        int start = 6 + leftW, gap = rightX - start, middle = start + gap / 2;
        boolean square = gap < ONE_LINE;
        int size = square ? Math.max(16, Math.min(22, gap / WIDEST - 6)) : 22, between = square ? Math.max(2, Math.min(6, (gap - 4 - WIDEST * size) / (WIDEST - 1))) : 6, step = size + between;
        // Entre deux catégories : un blanc sur une ligne, la hauteur du titre en carré.
        int apart = square ? 18 : Math.min(26, (gap - 26 - step * COUNT + 6 * GROUPS.length) / (GROUPS.length - 1));
        int x = middle - (step * COUNT - 6 * GROUPS.length + apart * (GROUPS.length - 1)) / 2;
        // Au-dessus de la barre d'objets, avec la place du nom.
        List<List<Integer>> groups = groups();
        // En carré, une catégorie de plus de cinq onglets prend plusieurs lignes.
        int lines = groups.stream().mapToInt(group -> (group.size() + WIDEST - 1) / WIDEST).sum();
        int y = square ? height - 28 - GROUPS.length * apart - lines * size - (lines - GROUPS.length) * between : height - 66;
        drag.clear();
        String[] names = tabNames(), titles = {L.t("Visual", "Visuel"), L.t("Tools", "Outils"), L.t("Keys, chat, info", "Touches, chat, infos")};
        for (int group = 0; group < groups.size(); group++) {
            List<Integer> tabs = groups.get(group);
            int wide = (square ? Math.min(WIDEST, tabs.size()) : tabs.size()) * step - between;
            if (square) x = middle - wide / 2;
            title(titles[group], x + wide / 2, y - (square ? 12 : 21), square ? gap - 6 : wide + apart - 4);
            for (int at = 0; at < tabs.size(); at++) {
                int index = tabs.get(at);
                if (square && at > 0 && at % WIDEST == 0) {
                    y += size + between;
                    x = middle - (Math.min(WIDEST, tabs.size() - at) * step - between) / 2;
                }
                Ui.Tab button = new Ui.Tab(x, y, size, index, names[index], icon(index), tab == index, !square, () -> choose(index));
                button.setTooltip(Tooltip.create(Ui.text(L.t("Drag it to move it.", "Glisse-le pour le déplacer."))));
                button.setTooltipDelay(900);
                addRenderableWidget(button);
                drag.add(new MenuDrag.Place(index, group, at, x, y, size, size));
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
                // Ces touches-là sont facultatives : Suppr les enlève.
                boolean none = ClientEvents.optional(binding) && keyCode == GLFW.GLFW_KEY_DELETE;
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
        // Un onglet s'ouvre au relâchement : d'ici là, il peut être déplacé.
        if (button == 0 && drag.press(mouseX, mouseY)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return button == 0 && drag.drag(mouseX, mouseY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || drag.held() < 0) return super.mouseReleased(mouseX, mouseY, button);
        int clicked = drag.clicked();
        List<List<Integer>> next = drag.drop(mouseX, mouseY, groups());
        if (clicked >= 0 || next != null) Sfx.click();
        if (clicked >= 0) choose(clicked);
        else if (next != null) {
            Settings.get().menuOrder = next;
            Settings.get().save();
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (drag.held() >= 0) drag.draw(g, mouseX, mouseY, icon(drag.held()));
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
        if (leftW > 0) {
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
        }

        Ui.frame(g, rightX, panelY, rightW, panelH);
        Ui.banner(g, rightX + rightW / 2, panelY + 7, rightW - 24, L.t("Settings", "Réglages"));
        Market.field(g, searchBox);
        Ui.scrollbar(g, rightX + rightW - 7, panelY + 48, visible * 18, scroll * 18, (rows.size() - visible) * 18);
    }
}
