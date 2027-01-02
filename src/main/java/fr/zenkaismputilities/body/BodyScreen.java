package fr.zenkaismputilities.body;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.ui.Mannequin;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Tattoos, scars and beard: the character on the left, the choices on the right. Everything is worn at once. */
public final class BodyScreen extends ZScreen {
    private static final int W = 384, H = 236, SHOW = 124, CELL = 27, COLUMNS = 8, LINES = 4, SWATCH = 13;
    private static final int SKIN = 0xFFE2AE86;
    /** Inks, then hair colors. */
    private static final int[] COLORS = {0x1C1A20, 0x4A4A52, 0xB4B4BC, 0xF4F4F4, 0x6E1A1A, 0xC62828, 0xE8792B, 0xF2C230, 0x2E7D32, 0x1E88A8, 0x2B4FB8,
            0x7B3FB0, 0xD65A9A, 0x3A2416, 0x7A4A24, 0xC48A3C};

    private record Swatch(int x, int y, int color, IntConsumer set) {}

    private final Screen parent;
    private BodyLook look;
    /** Where a look is worn: the base form, a form, or a preset. get gives null when it has none of its own. A title has neither. */
    private record Place(String label, Supplier<BodyLook> get, Consumer<BodyLook> set) {}

    private static final int ROWS = 8;
    private final List<Place> places = new ArrayList<>();
    private Place place;
    private int first;
    private final List<Integer> shown = new ArrayList<>();
    private final List<Swatch> swatches = new ArrayList<>();
    private int tab;
    /** Drawing being changed, -1 to choose a new one. */
    private int picked = -1;
    private int left, top, scroll, chosenColor;
    private float turn = 20, zoom;
    private boolean turning;

    public BodyScreen(Screen parent) {
        super(L.t("Tattoos and beard"));
        this.parent = parent;
        places();
        // The player's own drawing comes with its editor.
        for (int i = 1; i < Motif.COUNT; i++) shown.add(i);
    }

    private int right() {
        return left + SHOW + 20;
    }

    private int body() {
        return top + 48;
    }

    private BodyLook.Layer layer() {
        return look.layers.get(picked);
    }

    private void wear() {
        place.set.accept(look);
        Bodies.show(look);
    }

    /** The form worn now comes first when it has its own look: this is the one that is seen. */
    private void places() {
        places.add(new Place(L.t("Base form"), Bodies::base, look -> Bodies.wear(look == null ? new BodyLook() : look)));
        String[] now = Forms.now();
        int at = 0;
        places.add(new Place(L.t("Forms"), null, null));
        for (Map.Entry<String, String> form : Forms.known().entrySet()) {
            String id = form.getKey();
            if (now != null && Bodies.own(id) != null && (id.equals(now[1]) || at == 0 && id.equals(now[0]))) at = places.size();
            places.add(new Place(form.getValue(), () -> Bodies.own(id), look -> Bodies.own(id, look)));
        }
        if (!FormBook.all().isEmpty()) places.add(new Place(L.t("Form presets"), null, null));
        for (FormBook.Power preset : FormBook.all()) places.add(new Place(preset.name, () -> BodySettings.look(preset.body), look -> {
            preset.body = look == null ? null : BodySettings.text(look.bytes());
            saved = false;
        }));
        if (!Wardrobe.names().isEmpty()) places.add(new Place(L.t("Outfit presets"), null, null));
        for (WardrobeSettings.SkinPreset preset : Wardrobe.presets()) places.add(new Place(preset.name, () -> BodySettings.look(preset.body),
                look -> preset.body = look == null ? null : BodySettings.text(look.bytes())));
        go(places.get(at));
    }

    private boolean saved = true;

    /** Without a look of its own, the changes start from the one of the base form. */
    private void go(Place to) {
        place = to;
        BodyLook own = to.get.get();
        look = (own == null ? Bodies.base() : own).copy();
        picked = -1;
        Bodies.show(look);
    }

    
    public void removed() {
        Bodies.show(null);
        if (!saved) FormBook.save();
        super.removed();
    }

    private void forms(int x, int half) {
        int y = body(), w = half * 2;
        for (int i = first; i < Math.min(places.size(), first + ROWS); i++, y += 17) {
            Place to = places.get(i);
            if (to.get == null) continue;
            addRenderableWidget(new Ui.Btn(x, y, w - 6, to.label, i == 0 ? "" : to.get.get() == null ? L.t("None") : L.t("Its own look"), () -> {
                go(to);
                rebuildWidgets();
            }).lit(to == place));
        }
        y = body() + ROWS * 17 + 3;
        addRenderableWidget(new Ui.Btn(x, y, half - 2, L.t("Give it this look"), "", this::again)
                .tip(L.t("Choose a form or a preset above, then change its tattoos, its beard and its size in the other tabs. This button gives it the look shown here.")));
        boolean before = place == places.get(0) && Bodies.before() != null;
        // The look of the base form is never thrown away with one click.
        if (place != places.get(0) || before) addRenderableWidget(new Ui.Btn(x + half + 2, y, half - 2, before ? L.t("Previous look") : L.t("Remove its look"), "", () -> {
            if (before) Bodies.back();
            else place.set.accept(null);
            go(place);
            rebuildWidgets();
        }).tip(L.t("A form without a look of its own takes the one of the base form. A preset without one changes nothing.")));
    }

    private void again() {
        wear();
        rebuildWidgets();
    }

    // ------------------------------------------------------------------ widgets

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        swatches.clear();
        int x = right(), half = (W - SHOW - 30) / 2;
        String[] tabs = {L.t("Tattoos"), L.t("Beard"), L.t("Height and width"), L.t("Forms")};
        int w = (half * 2 - 6) / 4;
        for (int i = 0; i < 4; i++) {
            int tab = i;
            addRenderableWidget(new Ui.Btn(x + i * (w + 2), top + 27, w, tabs[i], "", () -> tab(tab)).lit(this.tab == i));
        }
        if (tab == 1) beards(x, half);
        else if (tab == 2) size(x, half * 2);
        else if (tab == 3) forms(x, half);
        else if (picked >= 0) edit(x, half);
        int y = top + H - 22;
        addRenderableWidget(new Ui.Toggle(x, y, half - 2, L.t("Server tattoo"), !look.hideServer, () -> {
            look.hideServer = !look.hideServer;
            wear();
        }).tip(L.t("The tattoo chosen at the server. Off: no longer drawn on you, for you and for the players who have the 3.1.")));
        addRenderableWidget(new Ui.Toggle(x + half + 2, y, half - 2, L.t("My tattoos"), !look.hideOwn, () -> {
            look.hideOwn = !look.hideOwn;
            wear();
        }).tip(L.t("The tattoos and scars chosen here. Off: they stay chosen, but are not drawn.")));
        addRenderableWidget(new Ui.Btn(left + 10, y, SHOW, L.t("Done"), "", this::onClose));
    }

    private void tab(int tab) {
        this.tab = tab;
        picked = -1;
        zoom = tab == 1 ? 1 : 0;
        if (tab > 0) turn = 20;
        rebuildWidgets();
    }

    private void slider(int x, int y, int w, String label, int value, int most, IntFunction<String> text, IntConsumer set) {
        addRenderableWidget(new Ui.Slider(x, y, w, label, value, 0, most, v -> {
            set.accept((int) Math.round(v));
            wear();
        }, v -> text.apply((int) Math.round(v))));
    }

    private static IntFunction<String> share(int most) {
        return v -> Ui.percent(v / (double) most);
    }

    private void edit(int x, int half) {
        BodyLook.Layer layer = layer();
        Motif motif = Motif.of(layer.motif);
        boolean sleeve = motif != null && motif.kind == Motif.Kind.SLEEVE;
        int y = body() + 30, w = half - 2, x2 = x + half + 2;
        addRenderableWidget(new Ui.Btn(x, y, w, L.t("On"), BodyNames.region(layer.region()), () -> {
            layer.region = (layer.region + 1) % Motif.Region.values().length;
            look(layer);
            again();
        }));
        slider(x2, y, w, L.t("Size"), layer.size, 15, share(15), v -> layer.size = v);
        slider(x, y += 18, w, L.t("Around"), layer.turn, 255, v -> Math.round(v * 360 / 256f) + "°", v -> {
            layer.turn = v;
            look(layer);
        });
        slider(x2, y, w, L.t("Height"), 63 - layer.height, 63, share(63), v -> layer.height = 63 - v);
        slider(x, y += 18, w, L.t("Ink"), layer.ink, 15, share(15), v -> layer.ink = v);
        if (!sleeve) slider(x2, y, w, L.t("Angle"), layer.angle, 31, v -> Math.round(v * 11.25f) + "°", v -> layer.angle = v);
        addRenderableWidget(new Ui.Toggle(x, y += 18, w, L.t("Both sides"), layer.both, () -> {
            layer.both = !layer.both;
            wear();
        }));
        addRenderableWidget(new Ui.Toggle(x2, y, w, L.t("Mirrored"), layer.flip, () -> {
            layer.flip = !layer.flip;
            wear();
        }));
        palette(x, y + 20, layer.color, v -> layer.color = v);
        addRenderableWidget(new Ui.Btn(x, body() + 122 + 18, w, L.t("Remove"), "", () -> {
            look.layers.remove(picked);
            picked = -1;
            again();
        }));
        addRenderableWidget(new Ui.Btn(x2, body() + 122 + 18, w, L.t("Choose another"), "", () -> {
            picked = -1;
            rebuildWidgets();
        }));
    }

    private void beards(int x, int half) {
        int y = body(), w = (half * 2 - 6) / 4;
        for (int i = 0; i < Beard.BEARDS; i++) {
            int beard = i;
            addRenderableWidget(new Ui.Btn(x + i % 4 * (w + 2), y + i / 4 * 18, w, BodyNames.beard(i), "", () -> {
                look.beard = beard;
                again();
            }).lit(look.beard == i));
        }
        y += 60;
        for (int i = 0; i < Beard.MOUSTACHES; i++) {
            int moustache = i;
            addRenderableWidget(new Ui.Btn(x + i % 4 * (w + 2), y + i / 4 * 18, w, BodyNames.moustache(i), "", () -> {
                look.moustache = moustache;
                again();
            }).lit(look.moustache == i));
        }
        y += 42;
        slider(x, y, half - 2, L.t("Length"), look.length, 15, share(15), v -> look.length = v);
        slider(x + half + 2, y, half - 2, L.t("Volume"), look.volume, 15, share(15), v -> look.volume = v);
        palette(x, y + 22, look.beardColor, v -> look.beardColor = v);
    }

    private void size(int x, int w) {
        IntFunction<String> text = v -> Ui.percent((v + BodyLook.SMALL) / 100.0);
        int most = BodyLook.LARGE - BodyLook.SMALL;
        slider(x, body() + 10, w, L.t("Height"), look.tall - BodyLook.SMALL, most, text, v -> look.tall = v + BodyLook.SMALL);
        slider(x, body() + 32, w, L.t("Width"), look.wide - BodyLook.SMALL, most, text, v -> look.wide = v + BodyLook.SMALL);
        slider(x, body() + 54, w, L.t("Shoulders"), look.shoulders - BodyLook.SMALL, most, text, v -> look.shoulders = v + BodyLook.SMALL);
        addRenderableWidget(new Ui.Btn(x, body() + 76, w, L.t("Usual size"), "", () -> {
            look.tall = look.wide = look.shoulders = 100;
            again();
        }));
    }

    /** First square: the color that comes by itself. */
    private void palette(int x, int y, int now, IntConsumer set) {
        chosenColor = now;
        swatches.add(new Swatch(x, y, BodyLook.AUTO, set));
        for (int i = 0; i < COLORS.length; i++) swatches.add(new Swatch(x + (i + 1) * (SWATCH + 1), y, COLORS[i], set));
    }

    // ------------------------------------------------------------------ mouse

    /** Turns the character towards this drawing, and comes closer for the head. */
    private void look(BodyLook.Layer layer) {
        Motif.Region region = layer.region();
        double front = region == Motif.Region.TORSO ? 85.3 : 96;
        turn = (float) -((layer.turn - front) * 360 / 256);
        if (region.limb()) turn = turn(region, turn);
        zoom = region == Motif.Region.HEAD ? 1 : 0;
    }

    private static float turn(Motif.Region region, float turn) {
        // A drawing on the inside of a limb is hidden by the body: seen from the front on its own side.
        float side = region == Motif.Region.RIGHT_ARM || region == Motif.Region.RIGHT_LEG ? 60 : -60;
        double off = Math.abs(((turn - side) % 360 + 540) % 360 - 180);
        return off > 100 ? side : turn;
    }

    private int cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - right()) / CELL), r = (int) Math.floor((my - gridY()) / CELL);
        if (tab != 0 || picked >= 0 || c < 0 || c >= COLUMNS || r < 0 || r >= LINES) return -1;
        int i = (r + scroll) * COLUMNS + c;
        return i < shown.size() ? shown.get(i) : -1;
    }

    private int gridY() {
        return body() + 30;
    }

    private int slotAt(double mx, double my) {
        int i = (int) Math.floor((mx - right()) / CELL);
        return tab == 0 && my >= body() && my < body() + CELL - 2 && i >= 0 && i < look.layers.size() ? i : -1;
    }

    private boolean onCharacter(double mx, double my) {
        return mx >= left + 10 && mx < left + 10 + SHOW && my >= top + 27 && my < top + H - 26;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;
        for (Swatch swatch : swatches) {
            if (mx < swatch.x || mx >= swatch.x + SWATCH || my < swatch.y || my >= swatch.y + SWATCH) continue;
            swatch.set.accept(chosenColor = swatch.color);
            Sfx.click();
            wear();
            return true;
        }
        int slot = slotAt(mx, my), cell = cellAt(mx, my);
        if (slot >= 0) picked = slot;
        else if (cell >= 0 && look.layers.size() < BodyLook.LAYERS) {
            look.hideOwn = false;
            look.layers.add(new BodyLook.Layer(Motif.of(cell)));
            picked = look.layers.size() - 1;
        } else {
            turning = onCharacter(mx, my);
            return turning;
        }
        Sfx.click();
        look(layer());
        again();
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!turning) return super.mouseDragged(mx, my, button, dx, dy);
        turn -= (float) dx * 2;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        turning = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (onCharacter(mx, my)) zoom = Math.max(0, Math.min(1, zoom + (float) Math.signum(dy) * 0.25f));
        else if (tab == 3) {
            first = Math.max(0, Math.min(places.size() - ROWS, first - (int) Math.signum(dy)));
            rebuildWidgets();
        }
        else scroll = Math.max(0, Math.min((shown.size() + COLUMNS - 1) / COLUMNS - LINES, scroll - (int) Math.signum(dy)));
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ drawing

    private static void motif(GuiGraphics g, int number, int x, int y, int color) {
        Motif motif = Motif.of(number);
        g.fill(x + 1, y + 1, x + CELL - 2, y + CELL - 2, SKIN);
        if (motif == null || motif == Motif.DRAWING) return;
        int ink = color >= 0 ? color : motif.kind == Motif.Kind.SCAR ? 0xB4574A : 0x1C1A20;
        g.setColor((ink >> 16 & 255) / 255f, (ink >> 8 & 255) / 255f, (ink & 255) / 255f, 1);
        RenderSystem.enableBlend();
        g.blit(BodyTextures.motif(motif), x + 2, y + 2, 0, 0, CELL - 5, CELL - 5, CELL - 5, CELL - 5);
        g.setColor(1, 1, 1, 1);
    }

    private static void cell(GuiGraphics g, int x, int y, boolean lit) {
        g.fill(x, y, x + CELL - 1, y + CELL - 1, lit ? Ui.ORANGE : 0xFF2A2732);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Tattoos and beard"));
        int x = left + 10, y = top + 27, floor = top + H - 26;
        g.fill(x, y, x + SHOW, floor, 0x90000000);
        g.enableScissor(x, y, x + SHOW, floor);
        // From the whole body to the head alone; the feet go down as it comes closer.
        int size = Math.round(78 + 132 * zoom), feet = Math.round(floor - 14 + (size * 1.62f - 88) * zoom);
        Mannequin.draw(g, x + SHOW / 2, feet, size, turn, null, partialTick);
        g.disableScissor();
        if (minecraft.player == null) return;
        Ui.center(g, place.label, x + SHOW / 2, y + 3, SHOW - 6, Ui.SECTION);
        if (tab == 0) tattoos(g, mouseX, mouseY);
        if (tab == 3) {
            for (int i = first; i < Math.min(places.size(), first + ROWS); i++) if (places.get(i).get == null)
                Ui.center(g, places.get(i).label, right() + (W - SHOW - 30) / 2, body() + (i - first) * 17 + 4, W - SHOW - 40, Ui.SECTION);
            Ui.scrollbar(g, right() + W - SHOW - 33, body(), ROWS * 17, first * 17, Math.max(0, (places.size() - ROWS) * 17));
        }
        for (Swatch swatch : swatches) {
            boolean on = swatch.color < 0 ? chosenColor < 0 : chosenColor >= 0 && BodyLook.pack(chosenColor) == BodyLook.pack(swatch.color);
            g.fill(swatch.x - 1, swatch.y - 1, swatch.x + SWATCH, swatch.y + SWATCH, on ? Ui.ORANGE : 0xFF000000);
            g.fill(swatch.x, swatch.y, swatch.x + SWATCH - 1, swatch.y + SWATCH - 1, 0xFF000000 | Math.max(0x3A3742, swatch.color < 0 ? 0 : swatch.color));
            if (swatch.color < 0) Ui.center(g, "A", swatch.x + SWATCH / 2, swatch.y + 2, Ui.TEXT);
            else g.fill(swatch.x, swatch.y, swatch.x + SWATCH - 1, swatch.y + SWATCH - 1, 0xFF000000 | swatch.color);
        }
        if (tab == 2) Ui.center(g, L.t("Only what is seen: reach, hits and speed stay the same."), right() + (W - SHOW - 30) / 2, body() + 102,
                W - SHOW - 34, Ui.SECTION);
        if (tab == 1) Ui.center(g, L.t("A: the color of your hair, even when you transform."), right() + (W - SHOW - 30) / 2, top + H - 36, W - SHOW - 34,
                Ui.SECTION);
    }

    private void tattoos(GuiGraphics g, int mouseX, int mouseY) {
        int x = right(), over = cellAt(mouseX, mouseY), slot = slotAt(mouseX, mouseY);
        for (int i = 0; i < BodyLook.LAYERS; i++) {
            boolean used = i < look.layers.size();
            cell(g, x + i * CELL, body(), used && (i == picked || i == slot));
            if (used) motif(g, look.layers.get(i).motif, x + i * CELL, body(), look.layers.get(i).color);
        }
        if (picked >= 0) return;
        for (int i = 0; i < COLUMNS * LINES && i + scroll * COLUMNS < shown.size(); i++) {
            int number = shown.get(i + scroll * COLUMNS), cx = x + i % COLUMNS * CELL, cy = gridY() + i / COLUMNS * CELL;
            cell(g, cx, cy, number == over);
            motif(g, number, cx, cy, BodyLook.AUTO);
        }
        int most = (shown.size() + COLUMNS - 1) / COLUMNS - LINES;
        Ui.scrollbar(g, x + COLUMNS * CELL + 2, gridY(), LINES * CELL, scroll * CELL, most * CELL);
        String text = over >= 0 ? BodyNames.motif(Motif.of(over)) : slot >= 0 ? BodyNames.motif(Motif.of(look.layers.get(slot).motif))
                : look.layers.size() == BodyLook.LAYERS ? L.t("Eight at most: remove one first.") : L.t("Click a drawing to wear it. Above: yours.");
        Ui.center(g, text, x + COLUMNS * CELL / 2, gridY() + LINES * CELL + 4, COLUMNS * CELL, over >= 0 || slot >= 0 ? Ui.TEXT : Ui.SECTION);
    }
}
