package fr.zenkaismputilities.slot;

import fr.zenkaismputilities.body.BodyScreen;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormScreen;
import fr.zenkaismputilities.slot.SheetApi.Pick;
import fr.zenkaismputilities.slot.SlotBook.Slot;
import fr.zenkaismputilities.slot.SlotChoices.Cell;
import fr.zenkaismputilities.slot.SlotChoices.Choice;
import fr.zenkaismputilities.slot.SlotChoices.Page;
import fr.zenkaismputilities.slot.SlotChoices.Tint;
import fr.zenkaismputilities.slot.SlotLogic.Need;
import fr.zenkaismputilities.slot.SlotLogic.Part;
import fr.zenkaismputilities.spell.SpellBook;
import fr.zenkaismputilities.spell.SpellPresetScreen;
import fr.zenkaismputilities.ui.Mannequin;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** The character slots: every character side by side, the chosen one in the middle, and its editor. Only a drawing until a button sends it. */
public final class SlotScreen extends ZScreen {
    private static final int TOP = 26, CARD_W = 46, CARD_H = 62, GAP = 4, ROW = 18, COLUMNS = 3, NOW = 0xFF5BE07A, LATER = 0xFFFFB84D;
    private static final String PLAIN_AURA = PresetLogic.FREE_3D + "smooth";

    private final Screen parent;
    private Slot slot;
    boolean editing, aura, formed, asking, sure;
    Page page = Page.RACE;
    private Pick pick = Pick.EYES;
    int tint, scroll, first, choices, ticks;
    private float turn = 20, zoom, hue, sat, val;
    private double chosenAt = Motion.LONG_AGO;
    /** What the mouse holds: 1 the character, 2 the square of colors, 3 the hues. */
    private int held;
    private List<Cell> cells = List.of();
    private List<Part> parts = List.of();
    private Sheet mine;
    private EditBox hex;
    /** Names of the techniques of this character, those the player owns. */
    private final List<String> spells = new ArrayList<>();
    /** By outfit: another one is another object. */
    private final Map<Map<String, String>, Preview.Costume> costumes = new IdentityHashMap<>();
    private final Map<String, PanoramaRenderer> places = new HashMap<>();

    public SlotScreen(Screen parent) {
        super(L.t("Character slots"));
        this.parent = parent;
        if (!SlotBook.all().isEmpty()) slot = SlotBook.all().get(0);
    }

    // ------------------------------------------------------------------ places on the screen

    private int side() {
        return Math.min(168, width * 30 / 100);
    }

    private int rightX() {
        return width - side() - 6;
    }

    /** Bottom of the two panels. */
    private int bottom() {
        return editing ? height - 6 : height - CARD_H - 14;
    }

    private int listY() {
        return TOP + 24;
    }

    private int stripX() {
        int count = Math.min(SlotLogic.MAX, SlotBook.all().size() + 1), all = count * (CARD_W + GAP) - GAP;
        if (all <= width - 16) return (width - all) / 2;
        // Too many for the screen: the chosen one stays in view.
        return Mth.clamp(width / 2 - SlotBook.all().indexOf(slot) * (CARD_W + GAP) - CARD_W / 2, width - 8 - all, 8);
    }

    private int cellW() {
        return (side() - 16) / COLUMNS;
    }

    private int cellH() {
        return whole() ? 58 : 42;
    }

    /** The whole body in the cells, or only the head. */
    private boolean whole() {
        return page != Page.HAIR && page != Page.FACE;
    }

    /** These pages show characters, the others a list of names. */
    private boolean shown() {
        return page != Page.CLASS && page != Page.SPELLS;
    }

    private boolean more() {
        return page.ordinal() >= Page.OUTFIT.ordinal();
    }

    private int gridY() {
        return listY() + (page == Page.FACE ? 40 : tints().isEmpty() ? 0 : ROW + 4);
    }

    /** The color chooser takes the bottom of the panel. */
    private int pickerY() {
        return bottom() - 76;
    }

    private int gridRows() {
        return Math.max(1, ((more() ? bottom() - ROW - 6 : tints().isEmpty() ? bottom() - 4 : pickerY() - 2) - gridY()) / (cellH() + 2));
    }

    private int listRows() {
        return Math.max(1, ((page == Page.CLASS ? pickerY() - ROW - 6 : bottom() - ROW - 8) - listY()) / ROW);
    }

    // ------------------------------------------------------------------ content

    private Pick pick() {
        return switch (page) {
            case BODY -> Pick.BODY;
            case HAIR -> Pick.HAIR;
            case FACE -> pick;
            default -> null;
        };
    }

    private static String part(Part part) {
        return switch (part) {
            case RACE -> L.t("Race");
            case CLASS -> L.t("Class");
            case BODY -> L.t("Body type");
            case FACE -> L.t("Face");
            case HAIR -> L.t("Hair and head");
            case COLORS -> L.t("Colors");
            case AURA -> L.t("Ki color");
        };
    }

    private SlotChoices offer() {
        return new SlotChoices(slot, page, pick(), costume(slot));
    }

    private List<Tint> tints() {
        return editing ? SlotChoices.tints(page) : List.of();
    }

    void select(Slot to) {
        if (to == slot) return;
        slot = to;
        sure = formed = false;
        chosenAt = Motion.now();
    }

    void fresh() {
        rebuildWidgets();
    }

    private void compare() {
        mine = SheetApi.read(SheetApi.mine());
        parts = mine == null || slot == null ? List.of() : SlotLogic.differences(mine, slot.sheet);
    }

    // ------------------------------------------------------------------ widgets

    private Ui.Btn btn(int x, int y, int w, String label, Runnable run) {
        return addRenderableWidget(new Ui.Btn(x, y, w, label, "", run));
    }

    @Override
    protected void init() {
        cells = List.of();
        spells.clear();
        hex = null;
        compare();
        if (slot == null) {
            btn(width / 2 - 90, height / 2 + 6, 180, L.t("Save my character"), this::add);
            return;
        }
        if (asking) confirm();
        else if (editing) editor();
        else gallery();
    }

    private void add() {
        Slot made = SlotBook.create();
        if (made == null) return;
        select(made);
        fresh();
    }

    private void gallery() {
        int x = 12, w = side() - 12, half = (w - 2) / 2, y = bottom() - ROW - 4;
        btn(x, y, half, L.t("Edit"), () -> {
            editing = true;
            fresh();
        });
        btn(x + half + 2, y, half, L.t("Duplicate"), () -> {
            Slot made = SlotBook.duplicate(slot);
            if (made != null) select(made);
            fresh();
        });
        btn(x, y - ROW, w, sure ? L.t("Sure? Click again to delete") : L.t("Delete"), () -> {
            if (!sure) sure = true;
            else {
                int at = SlotBook.all().indexOf(slot);
                SlotBook.all().remove(slot);
                SlotBook.save();
                slot = null;
                if (!SlotBook.all().isEmpty()) select(SlotBook.all().get(Math.max(0, at - 1)));
            }
            fresh();
        });
        x = rightX() + 6;
        Need need = SlotLogic.need(parts);
        if (need != Need.NOTHING) {
            btn(x, y, w, need == Need.CLASS ? L.t("Use a class change...") : L.t("Use a race reset..."), () -> {
                asking = true;
                fresh();
            });
            y -= ROW;
        }
        btn(x, y, w, need == Need.NOTHING ? L.t("Play this character") : L.t("Only what changes now"), () -> {
            SlotPlay.dress(slot);
            onClose();
        }).lit(need == Need.NOTHING);
        views(width / 2);
    }

    /** Under the character: its aura and its form. */
    private void views(int middle) {
        boolean has = !SlotBook.form(slot).isEmpty();
        int y = TOP + 2, x = has ? middle - 62 : middle - 30;
        btn(x, y, 60, L.t("Aura"), () -> {
            aura = !aura;
            fresh();
        }).lit(aura);
        if (has) btn(x + 64, y, 60, L.t("Form"), () -> {
            formed = !formed;
            fresh();
        }).lit(formed);
    }

    private void editor() {
        int x = 12, w = side() - 12, y = listY();
        EditBox name = Ui.input(x + 1, TOP + 6, w - 2, 14, L.t("Name"), PresetLogic.MAX_NAME);
        name.setValue(slot.name);
        name.setResponder(text -> {
            String clean = PresetLogic.clean(text);
            if (!clean.isEmpty()) slot.name = clean;
        });
        addRenderableWidget(name);
        int pitch = Math.min(ROW, (bottom() - ROW - 5 - y) / Page.values().length);
        for (Page to : Page.values()) {
            btn(x, y, w, SlotChoices.title(to), () -> {
                page = to;
                scroll = first = tint = 0;
                fresh();
            }).lit(page == to);
            y += pitch;
        }
        btn(x, bottom() - ROW - 4, w, L.t("Done"), this::leave);
        views(width / 2);
        x = rightX() + 6;
        Pick pick = pick();
        if (page == Page.FACE) {
            Pick[] all = {Pick.EYES, Pick.NOSE, Pick.MOUTH, Pick.TATTOO};
            String[] names = {L.t("Eyes"), L.t("Nose"), L.t("Mouth"), L.t("Marks")};
            int part = (w - 6) / 4;
            for (int i = 0; i < 4; i++) {
                Pick to = all[i];
                btn(x + i * (part + 2), listY(), part, names[i], () -> {
                    this.pick = to;
                    scroll = 0;
                    fresh();
                }).lit(to == pick);
            }
        }
        if (shown()) {
            cells = offer().cells();
            scroll = Mth.clamp(scroll, 0, Math.max(0, (cells.size() + COLUMNS - 1) / COLUMNS - gridRows()));
        } else {
            if (page == Page.SPELLS && slot.spells != null) for (String id : slot.spells) {
                String title = id == null || id.isEmpty() ? null : SpellBook.title(id);
                if (title != null) spells.add(title);
            }
            List<Choice> all = offer().names();
            choices = all.size();
            int rows = listRows();
            first = Mth.clamp(first, 0, Math.max(0, all.size() - rows));
            for (int i = first; i < Math.min(all.size(), first + rows); i++) {
                Choice one = all.get(i);
                btn(x, listY() + (i - first) * ROW, w - 4, one.label(), () -> {
                    one.run().run();
                    fresh();
                }).lit(one.lit());
            }
        }
        if (more()) btn(x, bottom() - ROW - 4, w, switch (page) {
            case OUTFIT -> L.t("Wardrobe");
            case LOOK -> L.t("Tattoos and beard");
            case FORM -> L.t("Form presets");
            default -> L.t("Spell presets");
        }, () -> open(switch (page) {
            case OUTFIT -> new WardrobeScreen(this);
            case LOOK -> new BodyScreen(this);
            case FORM -> new FormScreen(this);
            default -> new SpellPresetScreen(this);
        }));
        if (!tints().isEmpty()) {
            load();
            hex = Ui.input(x + w - 50, pickerY() + 58, 48, 12, L.t("Color"), 7);
            hex.setValue(tints().get(tint).get().apply(slot.sheet));
            hex.setResponder(text -> {
                String read = SlotLogic.color(text, "");
                if (read.isEmpty() || read.equals(tints().get(tint).get().apply(slot.sheet))) return;
                tints().get(tint).set().accept(slot.sheet, read);
                load();
                recolor();
            });
            addRenderableWidget(hex);
        }
    }

    private void leave() {
        editing = false;
        SlotBook.save();
        fresh();
    }

    private void confirm() {
        int w = 200, x = width / 2 - w / 2, y = height / 2 + 42;
        Need need = SlotLogic.need(parts);
        btn(x, y, w, need == Need.CLASS ? L.t("Use one of my class changes") : L.t("Use one of my race resets"), () -> {
            SlotPlay.ask(slot, need);
            asking = false;
            onClose();
        });
        btn(x, y + ROW, w / 2 - 1, L.t("Dungeon shop"), () -> {
            minecraft.player.connection.sendCommand("dungeonshop");
            asking = false;
            onClose();
        });
        btn(x + w / 2 + 1, y + ROW, w / 2 - 1, L.t("Cancel"), () -> {
            asking = false;
            fresh();
        });
    }

    // ------------------------------------------------------------------ colors

    private void load() {
        int rgb = rgb(tints().get(tint).get().apply(slot.sheet));
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float most = Math.max(r, Math.max(g, b)), least = Math.min(r, Math.min(g, b)), wide = most - least;
        val = most;
        sat = most == 0 ? 0 : wide / most;
        // A gray has no hue: the one chosen before stays.
        if (wide > 0) hue = ((most == r ? (g - b) / wide : most == g ? 2 + (b - r) / wide : 4 + (r - g) / wide) / 6 + 1) % 1;
    }

    private static int rgb(String color) {
        return Integer.parseInt(color.substring(1), 16);
    }

    private void paint() {
        String made = "#%06X".formatted(Mth.hsvToRgb(Math.min(hue, 0.9999f), sat, val) & 0xFFFFFF);
        tints().get(tint).set().accept(slot.sheet, made);
        if (hex != null && !hex.getValue().equals(made)) hex.setValue(made);
        recolor();
    }

    /** The small previews take the new color too. */
    private void recolor() {
        for (Cell cell : cells) for (Tint one : tints()) one.set().accept(cell.sheet(), one.get().apply(slot.sheet));
    }

    private int pickerW() {
        return side() - 12;
    }

    private void hold(double mx, double my) {
        int x = rightX() + 6, y = pickerY();
        if (held == 1) return;
        if (held == 2) {
            sat = (float) Mth.clamp((mx - x) / (pickerW() - 1), 0, 1);
            val = (float) (1 - Mth.clamp((my - y) / 41, 0, 1));
        } else hue = (float) Mth.clamp((mx - x) / (pickerW() - 1), 0, 1);
        paint();
    }

    // ------------------------------------------------------------------ mouse

    private int cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - rightX() - 6) / (cellW() + 1)), r = (int) Math.floor((my - gridY()) / (cellH() + 2));
        if (cells.isEmpty() || c < 0 || c >= COLUMNS || r < 0 || r >= gridRows()) return -1;
        int i = (r + scroll) * COLUMNS + c;
        return i < cells.size() ? i : -1;
    }

    private int cardAt(double mx, double my) {
        if (editing || my < height - CARD_H - 8 || my >= height - 8) return -1;
        int i = (int) Math.floor((mx - stripX()) / (CARD_W + GAP));
        return i >= 0 && i <= SlotBook.all().size() && mx - stripX() - i * (CARD_W + GAP) < CARD_W ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0 || slot == null || asking) return false;
        int card = cardAt(mx, my), cell = cellAt(mx, my);
        if (card >= 0) {
            Sfx.click();
            if (card == SlotBook.all().size()) add();
            else {
                select(SlotBook.all().get(card));
                fresh();
            }
            return true;
        }
        if (cell >= 0) {
            Sfx.click();
            cells.get(cell).run().run();
            if (page == Page.RACE) chosenAt = Motion.now();
            if (page == Page.FORM) formed = true;
            fresh();
            return true;
        }
        int x = rightX() + 6;
        List<Tint> tints = tints();
        if (!tints.isEmpty() && mx >= x && mx < x + pickerW()) {
            int y = tintY();
            if (my >= y && my < y + 14) {
                int i = (int) ((mx - x) / (pickerW() / (double) tints.size()));
                tint = Mth.clamp(i, 0, tints.size() - 1);
                Sfx.click();
                fresh();
                return true;
            }
            held = my >= pickerY() && my < pickerY() + 42 ? 2 : my >= pickerY() + 45 && my < pickerY() + 54 ? 3 : 0;
            if (held > 0) {
                hold(mx, my);
                return true;
            }
        }
        if (mx > side() + 8 && mx < rightX()) held = 1;
        return held == 1;
    }

    private int tintY() {
        return page == Page.CLASS ? pickerY() - ROW : gridY() - ROW - 2;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held == 0) return super.mouseDragged(mx, my, button, dx, dy);
        if (held == 1) turn -= (float) dx * 2;
        else hold(mx, my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = 0;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int by = (int) Math.signum(dy);
        if (slot == null || asking) return false;
        if (!editing) {
            List<Slot> all = SlotBook.all();
            select(all.get(Math.floorMod(all.indexOf(slot) - by, all.size())));
            fresh();
        } else if (mx >= rightX()) {
            if (shown()) scroll = Mth.clamp(scroll - by, 0, Math.max(0, (cells.size() + COLUMNS - 1) / COLUMNS - gridRows()));
            else {
                first = Math.max(0, first - by);
                fresh();
            }
        }
        return true;
    }

    @Override
    public void tick() {
        // The sheet of the player changes when the server answers.
        if (++ticks % 20 == 0 && !editing && !asking && slot != null) {
            List<Part> before = parts;
            compare();
            if (!before.equals(parts)) fresh();
        }
    }

    @Override
    public void onClose() {
        if (asking || editing) {
            asking = false;
            if (editing) leave();
            else fresh();
            return;
        }
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        SlotBook.save();
        SheetApi.undress();
        super.removed();
    }

    // ------------------------------------------------------------------ drawing

    private PanoramaRenderer place(String race) {
        return places.computeIfAbsent(race, id -> {
            String name = "textures/gui/background/" + id + "_panorama";
            boolean there = ResourceLocation.isValidPath(name)
                    && minecraft.getResourceManager().getResource(new ResourceLocation("dragonminez", name + "_0.png")).isPresent();
            return new PanoramaRenderer(new CubeMap(new ResourceLocation("dragonminez", there ? name : "textures/gui/background/roshi")));
        });
    }

    private Preview.Costume costume(Slot of) {
        return of.outfit == null ? null : costumes.computeIfAbsent(of.outfit, Preview.Costume::new);
    }

    private void character(GuiGraphics g, Sheet sheet, Preview.Costume costume, String look, String form, int x, int feet, int size, float turn, String aura,
            float partialTick) {
        if (!SheetApi.dress(sheet, form)) return;
        try {
            Preview.put(costume);
            if (look != null) Bodies.tryWhole(look);
            Mannequin.draw(g, x, feet, size, turn, aura, partialTick);
        } finally {
            if (look != null) Bodies.tryWhole(null);
            Preview.clear();
            SheetApi.undress();
        }
    }

    private boolean bare() {
        return editing && (page == Page.RACE || page == Page.BODY || page == Page.HAIR || page == Page.FACE || page == Page.LOOK);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Motion.frame();
        backdrop(g);
        if (slot == null) {
            g.fill(0, 0, width, height, 0xB0000000);
            Ui.frame(g, width / 2 - 130, height / 2 - 50, 260, 84);
            Ui.banner(g, width / 2, height / 2 - 56, 240, L.t("Character slots"));
            lines(g, SheetApi.broken() ? L.t("The character of DragonMineZ cannot be read right now.")
                    : L.t("Keep your whole character here: race, looks, outfit, tattoos, form and spells. Then make others, and go from one to the other."),
                    width / 2 - 120, height / 2 - 32, 240, Ui.LABEL);
            return;
        }
        place(slot.sheet.race).render(partialTick, 1);
        g.fillGradient(0, 0, width, height, 0x90000000, 0x50000000);
        g.fillGradient(0, height * 2 / 3, width, height, 0x00000000, 0xC0000000);
        stage(g, partialTick);
        Ui.banner(g, width / 2, 6, 220, L.t("Character slots"));
        if (editing && page == Page.FACE && SheetApi.skin(slot.sheet)) {
            g.fill(side() + 12, height - 32, rightX() - 6, height - 7, 0xA0000000);
            lines(g, L.t("This body is your Minecraft skin: choose another body to see the face."), side() + 16, height - 29, rightX() - side() - 26, LATER);
        }
        Ui.frame(g, 6, TOP, side(), bottom() - TOP);
        Ui.frame(g, rightX(), TOP, side(), bottom() - TOP);
        if (editing) {
            Ui.center(g, SlotChoices.title(page), rightX() + side() / 2, TOP + 9, side() - 12, Ui.SECTION);
            grid(g, mouseX, mouseY, partialTick);
            picker(g);
        } else {
            sheet(g);
            changes(g);
            strip(g, mouseX, mouseY, partialTick);
        }
        if (asking) question(g);
    }

    private void stage(GuiGraphics g, float partialTick) {
        int middle = width / 2, floor = editing ? height - 30 : height - CARD_H - 28, ki = rgb(slot.sheet.aura);
        float target = editing && (page == Page.HAIR || page == Page.FACE) ? 1 : 0;
        zoom += (target - zoom) * (float) Math.min(1, Motion.delta() * 10);
        // Light on the ground, in the color of the Ki.
        int round = Math.round((floor - TOP) * 0.42f);
        if (zoom < 0.5f) for (int i = -12; i <= 12; i++) {
            int half = (int) (round * Math.sqrt(1 - i * i / 144.0));
            g.fill(middle - half, floor - 4 + i, middle + half, floor - 3 + i, 0x38000000 | ki);
            if (half > 14) g.fill(middle - half + 14, floor - 4 + i, middle + half - 14, floor - 3 + i, 0x30000000 | ki);
        }
        int size = Math.round((floor - TOP - 26) / 2.05f);
        int large = Math.round(size * (1 + (page == Page.HAIR ? 0.9f : 1.4f) * zoom)), feet = Math.round(Mth.lerp(zoom, floor, (TOP + floor) / 2f + 1.5f * large));
        double k = Motion.out(Motion.at(chosenAt, 0, 450));
        Preview.Costume costume = bare() ? SlotChoices.BARE : costume(slot);
        String worn = costume == null ? "" : costume.aura();
        g.enableScissor(side() + 7, 0, rightX() - 1, editing ? height : height - CARD_H - 9);
        character(g, slot.sheet, costume, slot.look, formed ? SlotBook.form(slot) : "", middle, feet, large, turn + (float) (220 * (1 - k)),
                aura ? worn.isEmpty() ? PLAIN_AURA : worn : null, partialTick);
        g.disableScissor();
    }

    /** Left panel: who this is. */
    private void sheet(GuiGraphics g) {
        int x = 14, w = side() - 16, y = TOP + 10;
        Sheet s = slot.sheet;
        g.pose().pushPose();
        float scale = Math.min(1.6f, w / (float) Math.max(1, Ui.width(slot.name)));
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        Ui.draw(g, slot.name, 0, 0, Ui.TEXT);
        g.pose().popPose();
        y += 18;
        Ui.fit(g, SheetApi.race(s.race) + " - " + SheetApi.cls(s.cls), x, y, w, Ui.ORANGE_LIGHT);
        y += 14;
        String[] colors = {s.skin, s.skin2, s.skin3, s.hairColor, s.eye1, s.eye2, s.aura};
        int part = w / colors.length;
        for (int i = 0; i < colors.length; i++) {
            g.fill(x + i * part, y, x + i * part + part - 2, y + 9, 0xFF000000);
            g.fill(x + i * part + 1, y + 1, x + i * part + part - 3, y + 8, 0xFF000000 | rgb(colors[i]));
        }
        y += 16;
        y = line(g, L.t("Outfit"), slot.outfit == null ? L.t("Do not change") : slot.outfitName.isEmpty() ? L.t("Its own") : slot.outfitName, x, y, w);
        y = line(g, L.t("Tattoos and beard"), slot.look == null ? L.t("Do not change") : slot.look.equals(SlotChoices.NO_LOOK) ? L.t("None") : L.t("Its own"), x, y, w);
        y = line(g, L.t("Form preset"), slot.form.isEmpty() ? L.t("None") : slot.form, x, y, w);
        line(g, L.t("Spells"), slot.spells == null ? L.t("Do not change") : slot.spellsName.isEmpty() ? L.t("Its own") : slot.spellsName, x, y, w);
    }

    private static int line(GuiGraphics g, String label, String value, int x, int y, int w) {
        g.fill(x, y + 11, x + w, y + 12, Ui.LINE);
        int room = w * 55 / 100;
        Ui.fit(g, label, x, y, room, Ui.MUTED);
        int wide = Math.min(w - room - 4, Ui.width(value));
        Ui.fit(g, value, x + w - wide, y, w - room - 4, Ui.TEXT);
        return y + 15;
    }

    private static int lines(GuiGraphics g, String text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : Ui.split(text, w)) {
            Ui.draw(g, line, x, y, color);
            y += 10;
        }
        return y;
    }

    /** Right panel: what changes now, and what the server only changes with a reset. */
    private void changes(GuiGraphics g) {
        int x = rightX() + 8, w = side() - 16, y = TOP + 9, floor = bottom() - 2 * ROW - 8;
        g.fill(x, y + 2, x + 4, y + 6, NOW);
        Ui.fit(g, L.t("Changes right away"), x + 8, y, w - 8, NOW);
        y = lines(g, L.t("Outfit, tattoos and beard, spells and form."), x, y + 12, w, Ui.LABEL) + 6;
        boolean free = parts.isEmpty();
        g.fill(x, y + 2, x + 4, y + 6, free ? NOW : LATER);
        Need need = SlotLogic.need(parts);
        Ui.fit(g, need == Need.CLASS ? L.t("Needs a class change") : L.t("Needs a race reset"), x + 8, y, w - 8, free ? Ui.MUTED : LATER);
        y += 12;
        if (free) lines(g, L.t("Nothing: you already have this race and these looks."), x, y, w, Ui.LABEL);
        else for (Part one : parts) {
            if (y > floor - 9) break;
            String from = mine == null ? "" : one == Part.RACE ? SheetApi.race(mine.race) : one == Part.CLASS ? SheetApi.cls(mine.cls) : "";
            String to = one == Part.RACE ? SheetApi.race(slot.sheet.race) : one == Part.CLASS ? SheetApi.cls(slot.sheet.cls) : "";
            Ui.fit(g, from.isEmpty() ? part(one) : part(one) + ": " + from + " > " + to, x, y, w, Ui.TEXT);
            y += 11;
        }
    }

    /** All the characters, at the bottom of the screen. */
    private void strip(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        List<Slot> all = SlotBook.all();
        int over = asking ? -1 : cardAt(mouseX, mouseY), y = height - CARD_H - 8;
        for (int i = 0; i <= all.size(); i++) {
            int x = stripX() + i * (CARD_W + GAP);
            boolean plus = i == all.size(), lit = !plus && all.get(i) == slot;
            if (plus && i >= SlotLogic.MAX) break;
            int up = lit ? 4 : over == i ? 2 : 0;
            Ui.card(g, x, y - up, CARD_W, CARD_H, lit || over == i);
            if (plus) {
                g.fill(x + CARD_W / 2 - 1, y + 18, x + CARD_W / 2 + 1, y + 34, Ui.ORANGE_LIGHT);
                g.fill(x + CARD_W / 2 - 8, y + 25, x + CARD_W / 2 + 8, y + 27, Ui.ORANGE_LIGHT);
                Ui.center(g, L.t("Me, now"), x + CARD_W / 2, y + CARD_H - 11, CARD_W - 4, Ui.LABEL);
                continue;
            }
            Slot one = all.get(i);
            g.fillGradient(x + 1, y + 1 - up, x + CARD_W - 1, y + CARD_H - 13 - up, 0x00000000, 0x70000000 | rgb(one.sheet.aura));
            g.enableScissor(x + 1, y + 1 - up, x + CARD_W - 1, y + CARD_H - 12 - up);
            character(g, one.sheet, costume(one), one.look, "", x + CARD_W / 2, y + CARD_H + 22 - up, 40, lit ? 0 : 25, null, partialTick);
            g.disableScissor();
            g.fill(x + 1, y + CARD_H - 13 - up, x + CARD_W - 1, y + CARD_H - 1 - up, 0xC0000000);
            Ui.center(g, one.name, x + CARD_W / 2, y + CARD_H - 11 - up, CARD_W - 4, lit ? Ui.ORANGE_LIGHT : Ui.TEXT);
        }
    }

    private void grid(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int rows = gridRows();
        if (!shown()) {
            int hidden = Math.max(0, choices - listRows());
            Ui.scrollbar(g, rightX() + side() - 5, listY(), listRows() * ROW, first * ROW, hidden * ROW);
            int y = listY() + Math.min(choices, listRows()) * ROW + 6;
            for (String spell : spells) {
                if (y > bottom() - ROW - 16) break;
                Ui.fit(g, spell, rightX() + 10, y, side() - 20, Ui.LABEL);
                y += 11;
            }
            return;
        }
        int over = asking ? -1 : cellAt(mouseX, mouseY), w = cellW(), h = cellH();
        for (int i = scroll * COLUMNS; i < Math.min(cells.size(), (scroll + rows) * COLUMNS); i++) {
            Cell cell = cells.get(i);
            int x = rightX() + 6 + i % COLUMNS * (w + 1), y = gridY() + (i / COLUMNS - scroll) * (h + 2), floor = y + h - (cell.name() == null ? 4 : 13);
            Ui.card(g, x, y, w, h, cell.lit() || i == over);
            g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
            if (whole()) character(g, cell.sheet(), cell.costume(), cell.look(), cell.form(), x + w / 2, floor, cell.name() == null ? 24 : 20, i == over ? -20 : 15, null, partialTick);
            else character(g, cell.sheet(), cell.costume(), cell.look(), "", x + w / 2, y + h / 2 + (page == Page.HAIR ? 78 : 92), page == Page.HAIR ? 49 : 60, page == Page.HAIR ? 30 : 0, null, partialTick);
            g.disableScissor();
            if (cell.name() != null) Ui.center(g, cell.name(), x + w / 2, y + h - 11, w - 4, cell.lit() ? Ui.ORANGE_LIGHT : Ui.TEXT);
            else if (cell.lit()) g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, Ui.ORANGE);
        }
        int all = (cells.size() + COLUMNS - 1) / COLUMNS;
        Ui.scrollbar(g, rightX() + side() - 5, gridY(), rows * (h + 2), scroll * h, Math.max(0, all - rows) * h);
    }

    private void picker(GuiGraphics g) {
        List<Tint> tints = tints();
        if (tints.isEmpty()) return;
        int x = rightX() + 6, w = pickerW(), y = tintY(), part = w / tints.size();
        for (int i = 0; i < tints.size(); i++) {
            g.fill(x + i * part, y, x + (i + 1) * part - 2, y + 14, i == tint ? Ui.ORANGE : 0xFF000000);
            g.fill(x + i * part + 1, y + 1, x + (i + 1) * part - 3, y + 13, 0xFF000000 | rgb(tints.get(i).get().apply(slot.sheet)));
            if (!tints.get(i).label().isEmpty()) Ui.center(g, tints.get(i).label(), x + i * part + part / 2, y + 3, part - 6, Ui.TEXT);
        }
        y = pickerY();
        for (int i = 0; i < w; i += 2)
            g.fillGradient(x + i, y, Math.min(x + w, x + i + 2), y + 42, 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.9999f), i / (float) w, 1), 0xFF000000);
        for (int i = 0; i < w; i += 2) g.fill(x + i, y + 45, Math.min(x + w, x + i + 2), y + 54, 0xFF000000 | Mth.hsvToRgb(i / (float) w * 0.9999f, 1, 1));
        int px = x + Math.round(sat * (w - 1)), py = y + Math.round((1 - val) * 41), hx = x + Math.round(hue * (w - 1));
        g.renderOutline(px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        g.renderOutline(hx - 1, y + 44, 3, 11, 0xFFFFFFFF);
        Ui.draw(g, L.t("Color"), x + 1, y + 60, Ui.MUTED);
    }

    private void question(GuiGraphics g) {
        // Above the characters, which are drawn in depth.
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, 0xC8000000);
        int w = 232, x = width / 2 - w / 2, y = height / 2 - 72;
        Ui.frame(g, x, y, w, 158);
        boolean cls = SlotLogic.need(parts) == Need.CLASS;
        Ui.banner(g, width / 2, y - 6, w - 20, cls ? L.t("Class change") : L.t("Race reset"));
        y = lines(g, cls ? L.t("The server opens its class menu, with the class of this character already chosen. You confirm there.")
                : L.t("This uses one of your race resets. Your stats, TP, skills, techniques and forms are kept. The creation screen opens already filled in: you check it and confirm there."),
                x + 12, y + 16, w - 24, Ui.TEXT) + 3;
        lines(g, L.t("None left? They are sold in the Utility page of the dungeon shop. This menu never buys anything."), x + 12, y, w - 24, Ui.MUTED);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!asking) {
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }
        renderBackground(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, 410);
        for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable one) one.render(g, mouseX, mouseY, partialTick);
        g.pose().popPose();
    }
}
