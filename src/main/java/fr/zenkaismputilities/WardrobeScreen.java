package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Garde-robe de l'onglet Skins : essayer les armures et les cosmétiques du serveur sur son personnage, et garder des présets.
 * L'essai reste dans Preview ; seuls « Mettre » et « Appliquer » demandent quelque chose au serveur (Wardrobe).
 */
public final class WardrobeScreen extends ZScreen {
    private static final int HEAD = 20, FOOT = 24, CARD_H = 50, GAP = 5, SIDE = 150;
    private static final String PRESETS = "presets";
    private static final String[] TABS = {Wardrobe.ARMOR, PresetLogic.HEAD, PresetLogic.BACK, PresetLogic.SHOULDER, PresetLogic.HALO,
            PresetLogic.CAPE, PresetLogic.AURA, Wardrobe.WEAPON, PRESETS};

    private static String tab = Wardrobe.ARMOR, search = "";
    private static boolean mine;
    /** Boutique choisie dans l'onglet Armures ; vide : toutes les tenues. */
    private static String shop = "";

    private final Screen parent;
    private Map<String, List<Wardrobe.Piece>> all = Map.of();
    private List<Wardrobe.Piece> shown = List.of();
    private Map<String, String> worn = Map.of();
    private int known = -1;
    private Wardrobe.Piece chosen;
    private Settings.SkinPreset preset;
    private boolean sure, leaving;

    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, sideX, sideY, sideH, buttonsLeft;
    private float scroll, target, turn = 20, turnTo = 20, zoom = 1;
    private boolean dragging, turning;
    private long last = System.nanoTime();
    private EditBox box;

    WardrobeScreen(Screen parent) {
        super(L.t("Wardrobe", "Garde-robe"));
        this.parent = parent;
        Wardrobe.forget();
        Wardrobe.ask();
    }

    static WardrobeScreen presets(Screen parent) {
        tab = PRESETS;
        return new WardrobeScreen(parent);
    }

    // ------------------------------------------------------------------ données

    private void refresh() {
        if (known != Wardrobe.version || all.isEmpty()) {
            known = Wardrobe.version;
            all = Wardrobe.catalog();
        }
        worn = Wardrobe.worn();
        if (tab.equals(PRESETS)) {
            shown = List.of();
            return;
        }
        String wanted = search.toLowerCase(Locale.ROOT).strip();
        List<Wardrobe.Piece> list = new ArrayList<>();
        for (Wardrobe.Piece piece : all.getOrDefault(tab, List.of())) {
            if (tab.equals(Wardrobe.ARMOR) && !shop.isEmpty() && !Shops.sold(shop).containsKey(piece.id())) continue;
            if (mine && ownable() && !Wardrobe.owned(tab, piece.id())) continue;
            if (wanted.isEmpty() || piece.title().toLowerCase(Locale.ROOT).contains(wanted) || piece.detail().toLowerCase(Locale.ROOT).contains(wanted)) list.add(piece);
        }
        shown = list;
    }

    /** Le serveur dit seulement qui possède les /skins, halos, capes et auras. */
    private static boolean ownable() {
        return !tab.equals(Wardrobe.ARMOR);
    }

    private static String title(String tab) {
        return switch (tab) {
            case Wardrobe.ARMOR -> L.t("Armors", "Armures");
            case PresetLogic.HEAD -> L.t("Head", "Tête");
            case PresetLogic.BACK -> L.t("On the back", "Dos");
            case PresetLogic.SHOULDER -> L.t("Shoulder", "Épaule");
            case PresetLogic.HALO -> L.t("Halos", "Halos");
            case PresetLogic.CAPE -> L.t("Capes", "Capes");
            case PresetLogic.AURA -> L.t("Auras", "Auras");
            case Wardrobe.WEAPON -> L.t("Weapons", "Armes");
            default -> L.t("Presets", "Présets");
        };
    }

    private int count() {
        return tab.equals(PRESETS) ? Wardrobe.presets().size() : shown.size();
    }

    // ------------------------------------------------------------------ mise en page

    private Market.Button button(int bx, int by, int bw, java.util.function.Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            action.run();
            refresh();
        }));
    }

    @Override
    protected void init() {
        w = Math.min(500, width - 16);
        h = Math.min(310, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        box = null;
        int top = y + HEAD + 4;
        gridX = x + 8;
        gridW = w - 16 - SIDE - 6;
        gridY = top + 38;
        gridH = y + h - FOOT - 4 - gridY;
        columns = Math.max(1, Math.min(4, (gridW - 8 + GAP) / (72 + GAP)));
        cardW = (gridW - 8 - (columns - 1) * GAP) / columns;
        sideX = x + w - 8 - SIDE;
        sideY = top + 19;
        sideH = y + h - FOOT - 4 - sideY;

        float chip = (w - 16) / (float) TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            String to = TABS[i];
            int from = Math.round(i * chip);
            button(x + 8 + from, top, Math.round((i + 1) * chip) - from - (i == TABS.length - 1 ? 0 : 2), () -> title(to), () -> show(to)).lit(() -> tab.equals(to));
        }
        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close", "Fermer"), this::onClose).cross();
        if (tab.equals(PRESETS)) initPresets(top + 19);
        else initPieces(top + 19);
        refresh();
        scroll = target = Math.min(target, maxScroll());
    }

    private void show(String to) {
        tab = to;
        chosen = null;
        sure = false;
        target = 0;
        turnTo = to.equals(PresetLogic.BACK) || to.equals(PresetLogic.CAPE) ? 160 : 20;
        rebuildWidgets();
    }

    private void initPieces(int row) {
        int mineW = Math.min(78, gridW / 3), offW = Math.min(78, gridW / 3);
        box = Market.input(gridX, row, gridW - mineW - offW - 8, L.t("Search", "Recherche"), L.t("Search...", "Chercher..."), 40);
        box.setValue(search);
        box.setResponder(text -> {
            search = text;
            target = 0;
            refresh();
        });
        addRenderableWidget(box);
        if (tab.equals(Wardrobe.ARMOR)) {
            button(gridX + gridW - mineW - offW - 4, row, mineW, () -> shop.isEmpty() ? L.t("All outfits", "Toutes") : Shops.title(shop), () -> {
                shop = shop.isEmpty() ? Shops.DUNGEON : shop.equals(Shops.DUNGEON) ? Shops.GEM : "";
                target = 0;
            }).lit(() -> !shop.isEmpty()).tip(L.t("Only the outfits sold in /dungeonshop, then in /gemshop.", "Seulement les tenues vendues dans /dungeonshop, puis dans /gemshop."));
        } else button(gridX + gridW - mineW - offW - 4, row, mineW, () -> L.t("Mine", "Les miens"), () -> {
            mine = !mine;
            target = 0;
        }).check().lit(() -> mine).tip(L.t("Only what you own.", "Seulement ce que tu possèdes."));
        button(gridX + gridW - offW, row, offW, () -> L.t("Take off", "Tout enlever"), () -> {
            Preview.clear();
            chosen = null;
        }).usable(() -> !Preview.empty()).tip(L.t("Stops trying: back to what you really wear.", "Arrête l'essai : retour à ce que tu portes vraiment."));

        int by = y + h - FOOT + 4, right = x + w - 8;
        right = foot(right, 50, by, () -> parent != null ? L.t("Back", "Retour") : L.t("Close", "Fermer"), this::onClose, null);
        right = move(right, by);
        right = foot(right, 92, by, () -> L.t("Save as preset", "Garder en préset"), this::create,
                L.t("Keeps the accessories, halo, cape and aura shown on the character. Not the armor: it is a real item.",
                        "Garde les accessoires, le halo, la cape et l'aura montrés sur le personnage. Pas l'armure : c'est un vrai objet."));
        right = foot(right, 62, by, () -> equipped() ? L.t("Take it off", "Enlever") : L.t("Put on", "Mettre"), this::equip,
                L.t("Really changes it on the server.", "Le change vraiment sur le serveur.")).intValue();
        ((Market.Button) children().get(children().size() - 1)).look(Market.Look.GOLD).usable(this::equipable);
        buttonsLeft = right;
    }

    private Integer foot(int right, int bw, int by, java.util.function.Supplier<String> label, Runnable action, String tip) {
        Market.Button made = button(right - bw, by, bw, label, action);
        if (tip != null) made.tip(tip);
        return right - bw - 3;
    }

    private int move(int right, int by) {
        return foot(right, 72, by, () -> L.t("Move (F6)", "Bouger (F6)"), () -> {
            leaving = true;
            PhotoMode.startDressed();
        }, L.t("Opens photo mode with this outfit on: press C there to walk with it. Only you see it.",
                "Ouvre le mode photo avec cette tenue : appuie sur C pour marcher avec. Toi seul la vois."));
    }

    private void initPresets(int row) {
        box = Market.input(gridX, row, gridW - 88, L.t("Name", "Nom"), L.t("Choose a preset", "Choisis un préset"), PresetLogic.MAX_NAME);
        box.setValue(preset == null ? "" : preset.name);
        box.setEditable(preset != null);
        box.setResponder(this::rename);
        addRenderableWidget(box);
        button(gridX + gridW - 84, row, 84, () -> L.t("New preset", "Nouveau préset"), this::create)
                .tip(L.t("With what the character shows now.", "Avec ce que le personnage montre maintenant."));

        int by = y + h - FOOT + 4, right = x + w - 8;
        right = foot(right, 50, by, () -> parent != null ? L.t("Back", "Retour") : L.t("Close", "Fermer"), this::onClose, null);
        right = move(right, by);
        right = foot(right, 62, by, () -> sure ? L.t("Sure?", "Sûr ?") : L.t("Delete", "Supprimer"), this::delete, null);
        needsPreset(sure ? Market.Look.RED : Market.Look.PLAIN);
        right = foot(right, 52, by, () -> L.t("Wheel", "Roue"), () -> {
            Settings.get().place(new Settings.Shortcut(preset.name, "/" + ClientEvents.PRESET + " " + preset.name, "minecraft:armor_stand"));
            Sfx.play(Sfx.Slot.PICK);
        }, L.t("Adds a shortcut to your wheel, to change in one move.", "Ajoute un raccourci à ta roue, pour changer d'un seul geste."));
        needsPreset(Market.Look.PLAIN);
        right = foot(right, 62, by, () -> L.t("Overwrite", "Remplacer"), () -> preset.slots = outfit(),
                L.t("Replaces its content with what the character shows now.", "Remplace son contenu par ce que le personnage montre maintenant."));
        needsPreset(Market.Look.PLAIN);
        right = foot(right, 62, by, () -> L.t("Apply", "Appliquer"), () -> Wardrobe.apply(preset), null);
        needsPreset(Market.Look.GOLD);
        buttonsLeft = right;
    }

    private void needsPreset(Market.Look look) {
        ((Market.Button) children().get(children().size() - 1)).look(look).usable(() -> preset != null);
    }

    // ------------------------------------------------------------------ actions

    private void pick(Wardrobe.Piece piece) {
        chosen = piece;
        String slot = piece.slot(), id = piece.id();
        if (slot.equals(Wardrobe.ARMOR)) {
            boolean off = Preview.armorId.equals(id);
            Preview.wear(off ? "" : id, off ? null : piece.armor());
        } else if (slot.equals(Wardrobe.WEAPON)) {
            boolean off = Preview.weaponId.equals(id);
            Preview.hold(off ? "" : id, off ? net.minecraft.world.item.ItemStack.EMPTY : piece.icon());
        } else if (id.equals(Preview.LOOK.get(slot))) Preview.LOOK.remove(slot);
        else if (!Preview.LOOK.containsKey(slot) && id.equals(worn.get(slot)) && !id.isEmpty()) Preview.LOOK.put(slot, "");
        else Preview.LOOK.put(slot, id);
        // La capuche de Doom cache l'accessoire de tête : on montre ce qui vient d'être choisi.
        if (slot.equals(PresetLogic.HEAD) && Wardrobe.hood(showing(PresetLogic.CAPE)) != null) Preview.LOOK.put(PresetLogic.CAPE, "");
    }

    private String showing(String slot) {
        String tried = Preview.LOOK.get(slot);
        return tried != null ? tried : worn.getOrDefault(slot, "");
    }

    private boolean tried(Wardrobe.Piece piece) {
        if (piece.slot().equals(Wardrobe.ARMOR)) return Preview.armorId.equals(piece.id());
        if (piece.slot().equals(Wardrobe.WEAPON)) return Preview.weaponId.equals(piece.id());
        return showing(piece.slot()).equals(piece.id());
    }

    /** Réglage de tenue du mod derrière une carte d'armure, ou null. */
    private static String setting(Wardrobe.Piece piece) {
        if (!piece.slot().equals(Wardrobe.ARMOR)) return null;
        if (piece.id().equals("champa")) return PresetLogic.CHAMPA;
        return piece.id().startsWith("zeno") ? PresetLogic.ZENO : null;
    }

    private static String value(Wardrobe.Piece piece) {
        return piece.id().equals("champa") ? "1" : piece.id().substring(4);
    }

    private boolean equipped(Wardrobe.Piece piece) {
        String setting = setting(piece);
        if (setting != null) return value(piece).equals(worn.get(setting));
        return !piece.slot().equals(Wardrobe.ARMOR) && !piece.slot().equals(Wardrobe.WEAPON) && piece.id().equals(worn.get(piece.slot()));
    }

    private boolean equipped() {
        return chosen != null && equipped(chosen) && !chosen.id().isEmpty();
    }

    private boolean equipable() {
        if (chosen == null || Wardrobe.busy()) return false;
        String setting = setting(chosen);
        if (setting != null) return setting.equals(PresetLogic.CHAMPA) || Skins.zenoh();
        if (chosen.slot().equals(Wardrobe.ARMOR) || chosen.slot().equals(Wardrobe.WEAPON)) return false;
        return Wardrobe.owned(chosen.slot(), chosen.id());
    }

    private void equip() {
        String setting = setting(chosen);
        boolean off = equipped();
        if (setting != null) {
            Settings s = Settings.get();
            if (setting.equals(PresetLogic.CHAMPA)) s.champaSkin = !off;
            else s.zenoSkin = off ? 0 : Wardrobe.number(value(chosen));
            Preview.wear("", null);
            return;
        }
        Preview.LOOK.remove(chosen.slot());
        Wardrobe.apply(off ? L.t("Nothing", "Rien") : chosen.title(), Map.of(chosen.slot(), off ? "" : chosen.id()));
    }

    /** Ce que le personnage montre : l'essai, et ce qui est porté pour le reste. */
    private Map<String, String> outfit() {
        Map<String, String> slots = new HashMap<>(Wardrobe.worn());
        slots.putAll(Preview.LOOK);
        if (Preview.armorId.equals("champa")) {
            slots.put(PresetLogic.CHAMPA, "1");
            slots.put(PresetLogic.ZENO, "0");
        } else if (Preview.armorId.startsWith("zeno") && Skins.zenoh()) slots.put(PresetLogic.ZENO, Preview.armorId.substring(4));
        return slots;
    }

    private void create() {
        List<Settings.SkinPreset> presets = Wardrobe.presets();
        if (minecraft.player == null || presets.size() >= PresetLogic.MAX) return;
        Settings.SkinPreset made = new Settings.SkinPreset(PresetLogic.free(Wardrobe.names(), L.t("Preset", "Préset")));
        made.slots = outfit();
        presets.add(made);
        select(made);
        show(PRESETS);
        // Le nom s'écrit tout de suite.
        setFocused(box);
        box.setHighlightPos(0);
        target = maxScroll();
    }

    private void rename(String text) {
        String name = PresetLogic.clean(text);
        if (preset == null || name.isEmpty()) return;
        int at = PresetLogic.find(Wardrobe.names(), name);
        if (at >= 0 && Wardrobe.presets().get(at) != preset) return;
        if (preset.name.equals(Settings.get().lastPreset)) Settings.get().lastPreset = name;
        // Le raccourci de la roue suit le nouveau nom.
        String before = "/" + ClientEvents.PRESET + " " + preset.name;
        for (List<Settings.Shortcut> wheel : Settings.get().wheels) {
            for (Settings.Shortcut shortcut : wheel) {
                if (!before.equals(shortcut.command)) continue;
                shortcut.command = "/" + ClientEvents.PRESET + " " + name;
                if (preset.name.equals(shortcut.label)) shortcut.label = name;
            }
        }
        preset.name = name;
    }

    private void delete() {
        if (!sure) sure = true;
        else {
            Wardrobe.presets().remove(preset);
            preset = null;
            sure = false;
        }
        rebuildWidgets();
    }

    private void select(Settings.SkinPreset to) {
        preset = to;
        sure = false;
        Preview.clear();
        if (to == null) return;
        for (String slot : PresetLogic.WORN) if (to.slots.containsKey(slot)) Preview.LOOK.put(slot, to.slots.get(slot));
        int zeno = Wardrobe.number(to.slots.getOrDefault(PresetLogic.ZENO, "0"));
        if (zeno > 0) Preview.wear("zeno" + zeno, Skins.pieces(zeno));
    }

    // ------------------------------------------------------------------ souris

    private int maxScroll() {
        if (columns < 1) return 0;
        int rows = (count() + columns - 1) / columns;
        return Math.max(0, rows * (CARD_H + GAP) - GAP - gridH);
    }

    private int cardX(int i) {
        return gridX + i % columns * (cardW + GAP);
    }

    private int cardY(int i) {
        return gridY + i / columns * (CARD_H + GAP) - Math.round(scroll);
    }

    private int cardAt(double mx, double my) {
        if (mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), i = (int) (my - gridY + scroll) / (CARD_H + GAP) * columns + column;
        if (column >= columns || i >= count()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + CARD_H ? i : -1;
    }

    private boolean onCharacter(double mx, double my) {
        return mx >= sideX && mx < sideX + SIDE && my >= sideY && my < sideY + sideH;
    }

    private void dragTo(double my) {
        int thumb = Math.max(12, gridH * gridH / (gridH + maxScroll()));
        double part = (my - gridY - thumb / 2.0) / Math.max(1, gridH - thumb);
        target = scroll = (float) (Math.max(0, Math.min(1, part)) * maxScroll());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (button != 0) return false;
        if (onCharacter(mx, my)) return turning = true;
        if (maxScroll() > 0 && mx >= gridX + gridW - 7 && mx < gridX + gridW + 2 && my >= gridY && my < gridY + gridH) {
            dragging = true;
            dragTo(my);
            return true;
        }
        int i = cardAt(mx, my);
        if (i < 0) return false;
        Sfx.click();
        if (tab.equals(PRESETS)) {
            Settings.SkinPreset clicked = Wardrobe.presets().get(i);
            select(clicked == preset ? null : clicked);
            rebuildWidgets();
        } else pick(shown.get(i));
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (turning) {
            turnTo = turn -= (float) dx * 1.5f;
            return true;
        }
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        dragTo(my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = turning = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (onCharacter(mx, my)) zoom = Math.max(0.6f, Math.min(2.5f, zoom + (float) scrollY * 0.12f));
        else target = Math.max(0, Math.min(maxScroll(), target - (float) scrollY * 38));
        return true;
    }

    // ------------------------------------------------------------------ sortie

    @Override
    public void onClose() {
        leaving = true;
        if (PhotoMode.active()) {
            if (!Preview.empty()) Preview.inWorld(true);
            open(new PhotoScreen());
        } else open(parent);
    }

    @Override
    public void removed() {
        super.removed();
        // Un menu du serveur, une mort : le mode photo qui attendait derrière se ferme aussi.
        if (!leaving) PhotoMode.stop();
    }

    @Override
    public void tick() {
        if (minecraft.player == null) return;
        // Attaqué pendant le mode photo : on rend la main tout de suite, comme son panneau.
        if (PhotoMode.active() && (minecraft.player.hurtTime > 0 || minecraft.player.isDeadOrDying())) {
            open(null);
            return;
        }
        if (known != Wardrobe.version || minecraft.player.tickCount % 10 == 0) refresh();
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        target = Math.max(0, Math.min(maxScroll(), target));
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;
        turn += (turnTo - turn) * Math.min(1f, dt * 7f);

        backdrop(g);
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Wardrobe", "Garde-robe"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String status = Wardrobe.status();
        String text = status.isEmpty() ? tab.equals(PRESETS) ? L.t("A preset changes everything at once", "Un préset change tout d'un coup")
                : L.t("Click to try. Only you see it.", "Clique pour essayer. Toi seul le vois.") : status;
        int room = w - 40;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, status.isEmpty() ? Market.SOFT : Wardrobe.good() ? Market.GREEN : Market.RED);
        String count = String.valueOf(count());
        if (buttonsLeft - x - 10 > 14) Market.draw(g, count, x + 10, y + h - FOOT + 8, Market.DIM);
        Market.field(g, box);
        list(g, mouseX, mouseY);
        side(g, partialTick);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        int count = count();
        if (count == 0) {
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            if (tab.equals(Wardrobe.ARMOR) && !shop.isEmpty() && Shops.sold(shop).isEmpty()) {
                Market.center(g, L.t("Open /%s once", "Ouvre /%s une fois").formatted(shop), cx, cy - 10, gridW - 10, Market.TEXT);
                Market.center(g, L.t("Its outfits then show here, with their price.", "Ses tenues s'affichent ensuite ici, avec leur prix."), cx, cy + 4, gridW - 10, Market.DIM);
                return;
            }
            boolean waiting = tab.equals(Wardrobe.WEAPON) && !Wardrobe.listed(tab);
            Market.center(g, tab.equals(PRESETS) ? L.t("No preset yet", "Pas encore de préset") : waiting ? L.t("Waiting for the server", "En attente du serveur")
                    : L.t("Nothing found", "Rien trouvé"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, tab.equals(PRESETS) ? L.t("Try things on, then save.", "Essaie des choses, puis garde-les.") : waiting
                    ? L.t("This list comes from /skins.", "Cette liste vient de /skins.")
                    : L.t("Try another search or filter.", "Essaie une autre recherche ou un autre filtre."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        int pitch = CARD_H + GAP, first = Math.max(0, (int) (scroll / pitch)) * columns, end = Math.min(count, first + (gridH / pitch + 2) * columns);
        List<Settings.SkinPreset> presets = tab.equals(PRESETS) ? Wardrobe.presets() : null;
        for (int i = first; i < end; i++) {
            if (presets != null) presetCard(g, presets.get(i), cardX(i), cardY(i), i == hover);
            else card(g, shown.get(i), cardX(i), cardY(i), i == hover);
        }
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int thumb = Math.max(12, gridH * gridH / (gridH + max)), bx = gridX + gridW - 6;
            int ty = gridY + Math.round((gridH - thumb) * Math.min(1f, scroll / max));
            g.fill(bx, gridY, bx + 6, gridY + gridH, 0x78000000 | Market.LINE & 0xFFFFFF);
            g.fill(bx, ty, bx + 6, ty + thumb, Market.THUMB);
        }
    }

    private void frameCard(GuiGraphics g, int cx, int cy, boolean on, boolean hover) {
        int fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD;
        Market.box(g, cx, cy, cardW, CARD_H, fill, on ? Market.GOLD : hover ? Market.DIM : fill);
    }

    private void card(GuiGraphics g, Wardrobe.Piece piece, int cx, int cy, boolean hover) {
        int middle = cx + cardW / 2;
        frameCard(g, cx, cy, tried(piece), hover);
        if (piece.image() != null) {
            float fit = Math.min(18f / piece.imageH(), (cardW - 8f) / piece.imageW());
            int iw = Math.round(piece.imageW() * fit), ih = Math.round(piece.imageH() * fit);
            g.blit(piece.image(), middle - iw / 2, cy + 4 + (18 - ih) / 2, iw, ih, 0f, 0f, piece.imageW(), piece.imageH(), piece.imageW(), piece.imageH());
        } else g.renderItem(piece.icon(), middle - 8, cy + 5);
        boolean locked = ownable() && Wardrobe.listed(piece.slot()) && !Wardrobe.owned(piece.slot(), piece.id());
        Market.center(g, piece.title(), middle, cy + 25, cardW - 6, locked ? Market.SOFT : Market.TEXT);
        boolean on = equipped(piece);
        String state = on ? L.t("Worn", "Porté") : locked ? L.t("Not owned", "Pas à toi") : ownable() && Wardrobe.listed(piece.slot()) && piece.detail().isEmpty()
                ? L.t("Yours", "À toi") : piece.detail();
        Market.center(g, state, middle, cy + 38, cardW - 6, on ? Market.GREEN : Market.DIM);
    }

    private void presetCard(GuiGraphics g, Settings.SkinPreset p, int cx, int cy, boolean hover) {
        int middle = cx + cardW / 2, things = 0;
        frameCard(g, cx, cy, p == preset, hover);
        for (String slot : PresetLogic.WORN) if (!p.slots.getOrDefault(slot, "").isEmpty()) things++;
        Market.center(g, p.name, middle, cy + 10, cardW - 6, Market.TEXT);
        Market.center(g, L.t("Cosmetics: %s", "Cosmétiques : %s").formatted(things), middle, cy + 24, cardW - 6, Market.SOFT);
        if (PresetLogic.same(p.slots, worn)) Market.center(g, L.t("Worn", "Porté"), middle, cy + 37, cardW - 6, Market.GREEN);
    }

    private void side(GuiGraphics g, float partialTick) {
        int middle = sideX + SIDE / 2, words = tab.equals(PRESETS) ? preset == null ? 0 : 12 : chosen == null ? 0 : chosen.source().isEmpty() && chosen.detail().isEmpty() ? 14 : 24;
        Market.box(g, sideX, sideY, SIDE, sideH, Market.PANEL, Market.LINE);
        g.fill(sideX + 1, sideY, sideX + SIDE - 1, sideY + 2, Market.GOLD);
        int floor = sideY + sideH - 12 - words, size = Math.round((floor - sideY - 22) / 2.1f * zoom);
        String aura = Preview.LOOK.get(PresetLogic.AURA);
        if (aura == null && tab.equals(PresetLogic.AURA)) aura = showing(PresetLogic.AURA);
        // Une aura normale n'a d'intérêt que dans son onglet.
        if (aura != null && aura.isEmpty() && !tab.equals(PresetLogic.AURA)) aura = null;
        g.enableScissor(sideX + 1, sideY + 2, sideX + SIDE - 1, sideY + sideH - 1 - words);
        try {
            Mannequin.draw(g, middle, floor + Math.round((zoom - 1) * size * 0.9f), size, turn, aura, partialTick);
        } finally {
            g.disableScissor();
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        int ty = sideY + sideH - words;
        if (tab.equals(PRESETS)) {
            if (preset != null) Market.center(g, preset.name, middle, ty, SIDE - 10, Market.GOLD);
        } else if (chosen != null) {
            Market.center(g, chosen.title(), middle, ty, SIDE - 10, Market.GOLD);
            Market.center(g, chosen.source().isEmpty() ? chosen.detail() : chosen.source(), middle, ty + 12, SIDE - 10, Market.DIM);
        }
        g.pose().popPose();
    }
}
