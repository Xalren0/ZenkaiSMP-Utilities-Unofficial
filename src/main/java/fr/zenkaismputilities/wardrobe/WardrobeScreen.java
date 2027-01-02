package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.PhotoScreen;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.Mannequin;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wheel.WheelSettings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Wardrobe of the Skins tab: preview the server's armour and cosmetics on the character, and keep presets. The preview stays in Preview;
 * only "Wear" and "Apply" ask the server for something (Wardrobe).
 */
public final class WardrobeScreen extends ZScreen {
    private static final int HEAD = 20, FOOT = 24, CARD_H = 50, GAP = 5, SIDE = 150;
    private static final String PRESETS = "presets";
    private static final String[] TABS = {WardrobeList.ARMOR, PresetLogic.HEAD, PresetLogic.BACK, PresetLogic.SHOULDER, PresetLogic.HALO,
            PresetLogic.CAPE, PresetLogic.AURA, WardrobeList.WEAPON, PRESETS};

    private static String tab = WardrobeList.ARMOR, search = "";
    private static boolean mine;
    /** Part shown in the Armour tab: feet, legs, chest, head; WHOLE: the whole outfit. */
    private static final int WHOLE = -1;
    private static final int[] PARTS = {WHOLE, 3, 2, 1, 0};
    private static final String MINE = "mine";
    private static int part = WHOLE;
    private static final ItemStack[] BARE = new ItemStack[LookLogic.PARTS];
    static {
        Arrays.fill(BARE, ItemStack.EMPTY);
    }
    /** Shop chosen in the Armour tab; empty: all the outfits. */
    private static String shop = "";

    private final Screen parent;
    private Map<String, List<WardrobeList.Piece>> all = Map.of();
    private List<WardrobeList.Piece> shown = List.of();
    private Map<String, String> worn = Map.of();
    private int known = -1;
    private WardrobeList.Piece chosen;
    private WardrobeSettings.SkinPreset preset;
    private boolean sure, leaving;

    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, sideX, sideY, sideH, buttonsLeft;
    private float scroll, target, turn = 20, turnTo = 20, zoom = 1;
    private boolean dragging, turning;
    private long last = System.nanoTime();
    private EditBox box;

    public WardrobeScreen(Screen parent) {
        super(L.t("Wardrobe"));
        this.parent = parent;
        Wardrobe.forget();
        WardrobeList.ask();
    }

    public static WardrobeScreen presets(Screen parent) {
        tab = PRESETS;
        return new WardrobeScreen(parent);
    }

    // ------------------------------------------------------------------ data

    private void refresh() {
        if (known != WardrobeList.version() || all.isEmpty()) {
            known = WardrobeList.version();
            all = WardrobeList.catalog();
        }
        worn = Wardrobe.worn();
        if (tab.equals(PRESETS)) {
            shown = List.of();
            return;
        }
        String wanted = search.toLowerCase(Locale.ROOT).strip();
        List<WardrobeList.Piece> list = new ArrayList<>();
        if (byPart() && (shop.isEmpty() || shop.equals(MINE)) && wanted.isEmpty())
            list.add(new WardrobeList.Piece(WardrobeList.ARMOR, Looks.NONE, L.t("Wear nothing"),
                L.t("Hides the armor you wear here"), "", new ItemStack(Items.BARRIER), null, 0,
                0, BARE));
        for (WardrobeList.Piece piece : all.getOrDefault(tab, List.of())) {
            if (tab.equals(WardrobeList.ARMOR)) {
                if (part != WHOLE && !Looks.has(piece.id(), part)) continue;
                if (shop.equals(MINE) ? !unlocked(piece) : !shop.isEmpty() && !Shops.sold(shop).containsKey(piece.id())) continue;
            }
            if (mine && ownable() && !WardrobeList.owned(tab, piece.id())) continue;
            if (wanted.isEmpty() || piece.title().toLowerCase(Locale.ROOT).contains(wanted) || piece.detail().toLowerCase(Locale.ROOT)
                    .contains(wanted)) list.add(piece);
        }
        // Unlocked pieces first, without changing the order of the rest.
        if (byPart()) list.sort(Comparator.comparing(piece -> !Looks.unlocked(piece.id(), part)));
        shown = list;
    }

    private static boolean byPart() {
        return tab.equals(WardrobeList.ARMOR) && part != WHOLE;
    }

    /** Unlocked for this part, or at least partly for a whole outfit. */
    private static boolean unlocked(WardrobeList.Piece piece) {
        if (part != WHOLE) return Looks.unlocked(piece.id(), part);
        for (int i = 0; i < LookLogic.PARTS; i++) if (Looks.has(piece.id(), i) && Looks.unlocked(piece.id(), i)) return true;
        return false;
    }

    private static String partTitle(int part) {
        return switch (part) {
            case 3 -> L.t("Head");
            case 2 -> L.t("Chest");
            case 1 -> L.t("Leggings");
            case 0 -> L.t("Boots");
            default -> L.t("Whole outfit");
        };
    }

    /** The server only says who owns the /skins, halos, capes and auras. */
    private static boolean ownable() {
        return !tab.equals(WardrobeList.ARMOR);
    }

    private static String title(String tab) {
        return switch (tab) {
            case WardrobeList.ARMOR -> L.t("Armors");
            case PresetLogic.HEAD -> L.t("Head");
            case PresetLogic.BACK -> L.t("On the back");
            case PresetLogic.SHOULDER -> L.t("Shoulder");
            case PresetLogic.HALO -> L.t("Halos");
            case PresetLogic.CAPE -> L.t("Capes");
            case PresetLogic.AURA -> L.t("Auras");
            case WardrobeList.WEAPON -> L.t("Weapons");
            default -> L.t("Presets");
        };
    }

    private int count() {
        return tab.equals(PRESETS) ? Wardrobe.presets().size() : shown.size();
    }

    // ------------------------------------------------------------------ layout

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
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
        boolean armors = tab.equals(WardrobeList.ARMOR);
        gridY = top + (armors ? 57 : 38);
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
            button(x + 8 + from, top, Math.round((i + 1) * chip) - from - (i == TABS.length - 1 ? 0 : 2), () -> title(to), () -> show(to))
                    .lit(() -> tab.equals(to));
        }
        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close"), this::onClose).cross();
        if (tab.equals(PRESETS)) initPresets(top + 19);
        else {
            if (armors) {
                float wide = gridW / (float) PARTS.length;
                for (int i = 0; i < PARTS.length; i++) {
                    int to = PARTS[i], from = Math.round(i * wide);
                    button(gridX + from, top + 19, Math.round((i + 1) * wide) - from - 2, () -> partTitle(to), () -> {
                        part = to;
                        chosen = null;
                        target = 0;
                    }).lit(() -> part == to);
                }
            }
            initPieces(top + (armors ? 38 : 19));
        }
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
        box = Market.input(gridX, row, gridW - mineW - offW - 8, L.t("Search"), L.t("Search..."), 40);
        box.setValue(search);
        box.setResponder(text -> {
            search = text;
            target = 0;
            refresh();
        });
        addRenderableWidget(box);
        if (tab.equals(WardrobeList.ARMOR)) {
            button(gridX + gridW - mineW - offW - 4, row, mineW,
                    () -> shop.isEmpty() ? L.t("All outfits") : shop.equals(MINE) ? L.t("Unlocked") : Shops.title(shop), () -> {
                shop = shop.isEmpty() ? MINE : shop.equals(MINE) ? Shops.DUNGEON : shop.equals(Shops.DUNGEON) ? Shops.GEM : "";
                target = 0;
            }).lit(() -> !shop.isEmpty()).tip(L.t("Only what you unlocked, then what is sold in /dungeonshop, then in /gemshop."));
        } else button(gridX + gridW - mineW - offW - 4, row, mineW, () -> L.t("Mine"), () -> {
            mine = !mine;
            target = 0;
        }).check().lit(() -> mine).tip(L.t("Only what you own."));
        button(gridX + gridW - offW, row, offW, () -> L.t("Take off"), () -> {
            Preview.clear();
            chosen = null;
        }).usable(() -> !Preview.empty()).tip(L.t("Stops trying: back to what you really wear."));

        int by = y + h - FOOT + 4, right = x + w - 8;
        right = foot(right, 50, by, () -> parent != null ? L.t("Back") : L.t("Close"), this::onClose, null);
        right = move(right, by);
        right = foot(right, 92, by, () -> L.t("Save as preset"), this::create,
                L.t("Keeps the accessories, halo, cape, aura, weapon skin and unlocked armor pieces shown on the character."));
        right = foot(right, 62, by, () -> equipped() ? L.t("Take it off") : L.t("Put on"), this::equip,
                tab.equals(WardrobeList.ARMOR) ? L.t("Shown over the armor you wear. Players with the mod see it, the others see your real armor.")
                        : tab.equals(WardrobeList.WEAPON) ? L.t("Really changes it on the server. The weapon only has to be in your hotbar.")
                        : L.t("Really changes it on the server.")).intValue();
        ((Market.Button) children().get(children().size() - 1)).look(Market.Look.GOLD).usable(this::equipable);
        buttonsLeft = right;
    }

    private Integer foot(int right, int bw, int by, Supplier<String> label, Runnable action, String tip) {
        Market.Button made = button(right - bw, by, bw, label, action);
        if (tip != null) made.tip(tip);
        return right - bw - 3;
    }

    private int move(int right, int by) {
        return foot(right, 72, by, () -> L.t("Move (F6)"), () -> {
            leaving = true;
            PhotoMode.startDressed();
        }, L.t("Opens photo mode with this outfit on: press C there to walk with it. Only you see it."));
    }

    private void initPresets(int row) {
        box = Market.input(gridX, row, gridW - 88, L.t("Name"), L.t("Choose a preset"), PresetLogic.MAX_NAME);
        box.setValue(preset == null ? "" : preset.name);
        box.setEditable(preset != null);
        box.setResponder(this::rename);
        addRenderableWidget(box);
        button(gridX + gridW - 84, row, 84, () -> L.t("New preset"), this::create)
                .tip(L.t("With what the character shows now."));

        int by = y + h - FOOT + 4, right = x + w - 8;
        right = foot(right, 50, by, () -> parent != null ? L.t("Back") : L.t("Close"), this::onClose, null);
        right = move(right, by);
        right = foot(right, 62, by, () -> sure ? L.t("Sure?") : L.t("Delete"), this::delete, null);
        needsPreset(sure ? Market.Look.RED : Market.Look.PLAIN);
        right = foot(right, 52, by, () -> L.t("Wheel"), () -> {
            Settings.get().wheel.place(new WheelSettings.Shortcut(preset.name, "/" + ModCommands.PRESET + " " + preset.name,
                    "minecraft:armor_stand"));
            Sfx.play(Sfx.Slot.PICK);
        }, L.t("Adds a shortcut to your wheel, to change in one move."));
        needsPreset(Market.Look.PLAIN);
        right = foot(right, 62, by, () -> L.t("Overwrite"), () -> {
            preset.slots = outfit();
            if (preset.body != null || Bodies.worn()) preset.body = Bodies.text();
        },
                L.t("Replaces its content with what the character shows now."));
        needsPreset(Market.Look.PLAIN);
        right = foot(right, 62, by, () -> L.t("Apply"), () -> Wardrobe.apply(preset), null);
        needsPreset(Market.Look.GOLD);
        buttonsLeft = right;
    }

    private void needsPreset(Market.Look look) {
        ((Market.Button) children().get(children().size() - 1)).look(look).usable(() -> preset != null);
    }

    // ------------------------------------------------------------------ actions

    private void pick(WardrobeList.Piece piece) {
        chosen = piece;
        String slot = piece.slot(), id = piece.id();
        if (byPart()) {
            boolean off = Preview.PARTS[part].equals(id);
            Preview.part(part, off ? "" : id, piece.armor()[part]);
        } else if (slot.equals(WardrobeList.ARMOR)) {
            boolean off = Preview.armorId().equals(id);
            Preview.wear(off ? "" : id, off ? null : piece.armor());
        } else if (slot.equals(WardrobeList.WEAPON)) {
            boolean off = Preview.weaponId().equals(id);
            Preview.hold(off ? "" : id, off ? ItemStack.EMPTY : piece.icon());
        } else if (id.equals(Preview.LOOK.get(slot))) Preview.LOOK.remove(slot);
        else if (!Preview.LOOK.containsKey(slot) && id.equals(worn.get(slot)) && !id.isEmpty()) Preview.LOOK.put(slot, "");
        else Preview.LOOK.put(slot, id);
    }

    private String showing(String slot) {
        String tried = Preview.LOOK.get(slot);
        return tried != null ? tried : worn.getOrDefault(slot, "");
    }

    private boolean tried(WardrobeList.Piece piece) {
        if (byPart()) return Preview.PARTS[part].equals(piece.id());
        if (piece.slot().equals(WardrobeList.ARMOR)) return Preview.armorId().equals(piece.id());
        if (piece.slot().equals(WardrobeList.WEAPON)) return Preview.weaponId().equals(piece.id());
        return showing(piece.slot()).equals(piece.id());
    }

    /** Whole Champa outfit: a setting of the mod, not pieces to unlock. */
    private static boolean champa(WardrobeList.Piece piece) {
        return part == WHOLE && piece.slot().equals(WardrobeList.ARMOR) && piece.id().equals(Looks.CHAMPA);
    }

    private boolean equipped(WardrobeList.Piece piece) {
        if (champa(piece)) return "1".equals(worn.get(PresetLogic.CHAMPA));
        if (byPart()) return piece.id().equals(worn.get(LookLogic.slot(part)));
        if (piece.slot().equals(WardrobeList.ARMOR)) {
            boolean any = false;
            for (int i = 0; i < LookLogic.PARTS; i++) {
                if (!Looks.has(piece.id(), i) || !Looks.unlocked(piece.id(), i)) continue;
                if (!piece.id().equals(worn.get(LookLogic.slot(i)))) return false;
                any = true;
            }
            return any;
        }
        return piece.id().equals(worn.get(piece.slot()));
    }

    private boolean equipped() {
        return chosen != null && equipped(chosen) && !chosen.id().isEmpty();
    }

    private boolean equipable() {
        if (chosen == null || Wardrobe.busy()) return false;
        if (champa(chosen)) return true;
        if (chosen.slot().equals(WardrobeList.ARMOR)) return unlocked(chosen);
        return WardrobeList.owned(chosen.slot(), chosen.id());
    }

    private void equip() {
        boolean off = equipped();
        if (champa(chosen)) {
            Settings.get().wardrobe.champaSkin = !off;
            Preview.wear("", null);
            return;
        }
        if (chosen.slot().equals(WardrobeList.ARMOR)) {
            for (int i = 0; i < LookLogic.PARTS; i++) {
                if (part != WHOLE && part != i || !Looks.has(chosen.id(), i)) continue;
                Looks.choose(i, off ? "" : chosen.id());
                Preview.part(i, "", null);
            }
            return;
        }
        if (chosen.slot().equals(WardrobeList.WEAPON)) Preview.hold("", ItemStack.EMPTY);
        else Preview.LOOK.remove(chosen.slot());
        Wardrobe.apply(off ? L.t("Nothing") : chosen.title(), Map.of(chosen.slot(), off ? "" : chosen.id()));
    }

    /** What the character shows: the preview, and what is worn for the rest. */
    private Map<String, String> outfit() {
        Map<String, String> slots = new HashMap<>(Wardrobe.worn());
        slots.putAll(Preview.LOOK);
        // Without a weapon at hand, the preset leaves its skin alone.
        if (!Preview.weaponId().isEmpty()) slots.put(WardrobeList.WEAPON, Preview.weaponId());
        else if (slots.getOrDefault(WardrobeList.WEAPON, "").isEmpty()) slots.remove(WardrobeList.WEAPON);
        for (int i = 0; i < LookLogic.PARTS; i++) {
            String id = !Preview.PARTS[i].isEmpty() ? Preview.PARTS[i] : Preview.armorId();
            if (Preview.armorId().equals(Looks.CHAMPA) || !Looks.has(id, i) || !Looks.unlocked(id, i)) continue;
            slots.put(LookLogic.slot(i), id);
            // Pieces and a whole outfit do not go together.
            slots.put(PresetLogic.CHAMPA, "0");
        }
        if (Preview.armorId().equals(Looks.CHAMPA)) {
            slots.put(PresetLogic.CHAMPA, "1");
            for (String slot : LookLogic.SLOTS) slots.put(slot, "");
        }
        return slots;
    }

    private void create() {
        List<WardrobeSettings.SkinPreset> presets = Wardrobe.presets();
        if (minecraft.player == null || presets.size() >= PresetLogic.MAX) return;
        WardrobeSettings.SkinPreset made = new WardrobeSettings.SkinPreset(PresetLogic.free(Wardrobe.names(), L.t("Preset")));
        made.slots = outfit();
        if (Bodies.worn()) made.body = Bodies.text();
        presets.add(made);
        select(made);
        show(PRESETS);
        // The name can be written right away.
        setFocused(box);
        box.setHighlightPos(0);
        target = maxScroll();
    }

    private void rename(String text) {
        String name = PresetLogic.clean(text);
        if (preset == null || name.isEmpty()) return;
        int at = PresetLogic.find(Wardrobe.names(), name);
        if (at >= 0 && Wardrobe.presets().get(at) != preset) return;
        if (preset.name.equals(Settings.get().wardrobe.lastPreset)) Settings.get().wardrobe.lastPreset = name;
        // The wheel shortcut follows the new name.
        String before = "/" + ModCommands.PRESET + " " + preset.name;
        for (List<WheelSettings.Shortcut> wheel : Settings.get().wheel.wheels) {
            for (WheelSettings.Shortcut shortcut : wheel) {
                if (!before.equals(shortcut.command)) continue;
                shortcut.command = "/" + ModCommands.PRESET + " " + name;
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

    private void select(WardrobeSettings.SkinPreset to) {
        preset = to;
        sure = false;
        Preview.clear();
        if (to == null) return;
        for (String slot : PresetLogic.WORN)
            if (to.slots.containsKey(slot) && !slot.equals(WardrobeList.WEAPON)) Preview.LOOK.put(slot, to.slots.get(slot));
        String arm = to.slots.getOrDefault(WardrobeList.WEAPON, "");
        for (WardrobeList.Piece piece : all.getOrDefault(WardrobeList.WEAPON, List.of())) if (piece.id().equals(arm))
            Preview.hold(arm, piece.icon());
        for (int i = 0; i < LookLogic.PARTS; i++) {
            String id = to.slots.getOrDefault(LookLogic.slot(i), "");
            if (Looks.has(id, i)) Preview.part(i, id, Looks.piece(id, i));
        }
    }

    // ------------------------------------------------------------------ mouse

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
            WardrobeSettings.SkinPreset clicked = Wardrobe.presets().get(i);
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

    // ------------------------------------------------------------------ leaving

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
        // A server menu, a death: the photo mode waiting behind closes too.
        if (!leaving) PhotoMode.stop();
    }

    @Override
    public void tick() {
        if (minecraft.player == null) return;
        // Attacked during photo mode: control is given back right away, like its panel does.
        if (PhotoMode.active() && (minecraft.player.hurtTime > 0 || minecraft.player.isDeadOrDying())) {
            open(null);
            return;
        }
        if (known != WardrobeList.version() || minecraft.player.tickCount % 10 == 0) refresh();
    }

    // ------------------------------------------------------------------ drawing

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
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, L.t("Wardrobe"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String status = Wardrobe.status();
        String text = status.isEmpty() ? tab.equals(PRESETS) ? L.t("A preset changes everything at once")
                : L.t("Click to try. Only you see it.") : status;
        int room = w - 40;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room,
                status.isEmpty() ? Market.SOFT : Wardrobe.good() ? Market.GREEN : Market.RED);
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
            if (tab.equals(WardrobeList.ARMOR) && !shop.isEmpty() && Shops.sold(shop).isEmpty()) {
                Market.center(g, L.t("Open /%s once").formatted(shop), cx, cy - 10, gridW - 10, Market.TEXT);
                Market.center(g, L.t("Its outfits then show here, with their price."), cx, cy + 4, gridW - 10, Market.DIM);
                return;
            }
            boolean waiting = tab.equals(WardrobeList.WEAPON) && !WardrobeList.listed(tab);
            Market.center(g, tab.equals(PRESETS) ? L.t("No preset yet") : waiting ? L.t("Waiting for the server")
                    : L.t("Nothing found"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, tab.equals(PRESETS) ? L.t("Try things on, then save.") : waiting
                    ? L.t("This list comes from /skins.")
                    : L.t("Try another search or filter."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        int pitch = CARD_H + GAP, first = Math.max(0, (int) (scroll / pitch)) * columns,
                end = Math.min(count, first + (gridH / pitch + 2) * columns);
        List<WardrobeSettings.SkinPreset> presets = tab.equals(PRESETS) ? Wardrobe.presets() : null;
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

    private void card(GuiGraphics g, WardrobeList.Piece piece, int cx, int cy, boolean hover) {
        int middle = cx + cardW / 2;
        frameCard(g, cx, cy, tried(piece), hover);
        if (piece.image() != null) {
            float fit = Math.min(18f / piece.imageH(), (cardW - 8f) / piece.imageW());
            int iw = Math.round(piece.imageW() * fit), ih = Math.round(piece.imageH() * fit);
            g.blit(piece.image(), middle - iw / 2, cy + 4 + (18 - ih) / 2, iw, ih, 0f, 0f, piece.imageW(), piece.imageH(),
                    piece.imageW(), piece.imageH());
        } else g.renderItem(byPart() && piece.armor() != BARE ? piece.armor()[part] : piece.icon(), middle - 8, cy + 5);
        boolean locked = ownable() ? WardrobeList.listed(piece.slot()) && !WardrobeList.owned(piece.slot(), piece.id()) : byPart()
                && !Looks.unlocked(piece.id(), part);
        Market.center(g, piece.title(), middle, cy + 25, cardW - 6, locked ? Market.SOFT : Market.TEXT);
        boolean on = equipped(piece);
        Market.center(g, on ? L.t("Worn") : state(piece, locked), middle, cy + 38, cardW - 6, on ? Market.GREEN : Market.DIM);
    }

    private String state(WardrobeList.Piece piece, boolean locked) {
        if (byPart()) return locked ? L.t("Locked") : L.t("Unlocked");
        if (locked) return L.t("Not owned");
        return ownable() && WardrobeList.listed(piece.slot()) && piece.detail().isEmpty() ? L.t("Yours") : piece.detail();
    }

    private void presetCard(GuiGraphics g, WardrobeSettings.SkinPreset p, int cx, int cy, boolean hover) {
        int middle = cx + cardW / 2, things = 0;
        frameCard(g, cx, cy, p == preset, hover);
        for (String slot : PresetLogic.WORN) if (!p.slots.getOrDefault(slot, "").isEmpty()) things++;
        Market.center(g, p.name, middle, cy + 10, cardW - 6, Market.TEXT);
        Market.center(g, L.t("Cosmetics: %s").formatted(things), middle, cy + 24, cardW - 6, Market.SOFT);
        if (PresetLogic.same(p.slots, worn)) Market.center(g, L.t("Worn"), middle, cy + 37, cardW - 6, Market.GREEN);
    }

    private void side(GuiGraphics g, float partialTick) {
        int middle = sideX + SIDE / 2, words = tab.equals(PRESETS) ? preset == null ? 0 : 12 : chosen == null ? 0
                : chosen.source().isEmpty()
                && chosen.detail().isEmpty() ? 14 : 24;
        Market.box(g, sideX, sideY, SIDE, sideH, Market.PANEL, Market.LINE);
        g.fill(sideX + 1, sideY, sideX + SIDE - 1, sideY + 2, Market.GOLD);
        int floor = sideY + sideH - 12 - words, size = Math.round((floor - sideY - 22) / 2.1f * zoom);
        String aura = Preview.LOOK.get(PresetLogic.AURA);
        if (aura == null && tab.equals(PresetLogic.AURA)) aura = showing(PresetLogic.AURA);
        // A normal aura is only of interest in its own tab.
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
            boolean locked = byPart() && !Looks.unlocked(chosen.id(), part);
            Market.center(g, locked ? L.t("Wear it 3 minutes to unlock it") : chosen.source().isEmpty() ? chosen.detail() : chosen.source(),
                    middle, ty + 12, SIDE - 10, Market.DIM);
        }
        g.pose().popPose();
    }
}
