package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.Ambience.Effect;
import fr.zenkaismputilities.camera.PhotoScene.Weather;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.emote.Emote;
import fr.zenkaismputilities.emote.EmoteList;
import fr.zenkaismputilities.emote.EmotePlay;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Preview;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.ResourceLocation;

/** Settings of photo mode, one subject at a time: small tabs on the left edge, and the panel of the open one beside them. */
final class PhotoPanel {
    enum Tab {
        CAMERA("minecraft:spyglass", () -> L.t("Camera")),
        POSE("minecraft:armor_stand", () -> L.t("Pose")),
        CHARACTER("minecraft:leather_chestplate", () -> L.t("Character")),
        SKY("minecraft:clock", () -> L.t("Sky")),
        EFFECTS("minecraft:pink_petals", () -> L.t("Effects"));

        private final String icon;
        private final Supplier<String> title;

        Tab(String icon, Supplier<String> title) {
            this.icon = icon;
            this.title = title;
        }
    }

    /** What only the screen can do. */
    interface Actions {
        void rebuild();

        void emotes();

        void dress();
    }

    private static final int TAB = 24, X = TAB + 8, W = 142, H = 200, ROW = 18, GAP = 3, COLUMNS = 5, ROWS = 4;
    private static final ResourceLocation[] IMAGES = new ResourceLocation[Effect.values().length];
    /** Kept from one photo to the next. Null: closed, the picture is free. */
    private static Tab open = Tab.CAMERA;
    private static int scroll;

    static {
        for (Effect effect : Effect.values()) IMAGES[effect.ordinal()] =
                new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/particle/" + effect.file(0) + ".png");
    }

    private final Minecraft mc = Minecraft.getInstance();
    private final Consumer<AbstractWidget> add;
    private final Actions actions;
    private final int top, left = X + 6, w = W - 12;
    private final List<Emote> emotes = EmoteList.all().stream().filter(Emote::known).toList();
    private final boolean frozen = PhotoScene.frozen();
    private final String emote = EmotePlay.name();
    /** Height of the next row. */
    private int y;

    PhotoPanel(int height, Consumer<AbstractWidget> add, Actions actions) {
        this.add = add;
        this.actions = actions;
        top = Math.max(4, (height - 40 - H) / 2);
        int first = top + (H - Tab.values().length * (TAB + GAP)) / 2;
        for (Tab tab : Tab.values()) add.accept(new PhotoCell(4, first + tab.ordinal() * (TAB + GAP), TAB, TAB, tab.title.get(), () -> {
            open = open == tab ? null : tab;
            actions.rebuild();
        }).item(tab.icon).lit(open == tab));
        y = top + 24;
        if (open != null) switch (open) {
            case CAMERA -> camera();
            case POSE -> pose();
            case CHARACTER -> character();
            case SKY -> sky();
            case EFFECTS -> effects();
        }
    }

    // ------------------------------------------------------------------ the tabs

    private void camera() {
        pair(button(L.t("Front"), () -> PhotoMode.view(0, 3.6)), button(L.t("Portrait"), () -> PhotoMode.view(20, 1.7)));
        pair(button(L.t("Side"), () -> PhotoMode.view(80, 4)), button(L.t("Back view"), () -> PhotoMode.view(180, 4)));
        y += 4;
        row(new Ui.Slider(left, y, w, "FOV", PhotoMode.fov(), 10, 120, PhotoMode::fov, Ui::whole).follow(PhotoMode::fov)
                .tip(L.t("The mouse wheel changes it too.")));
        row(new Ui.Slider(left, y, w, L.t("Tilt"), PhotoMode.roll(), -45, 45, PhotoMode::roll, v -> Math.round(v) + "°")
                .follow(PhotoMode::roll));
        row(new Ui.Slider(left, y, w, L.t("Brightness"), mc.options.gamma().get(), 0, 1, v -> mc.options.gamma().set(v), Ui::percent));
        toggle(L.t("Guide lines"), PhotoMode.lines(), PhotoMode::lines).tip(L.t("Thirds of the picture, to place your character. Never on the photo."));
        y += 4;
        row(new Ui.Btn(left, y, w, L.t("Start over"), "", () -> {
            PhotoMode.again();
            actions.rebuild();
        }));
    }

    private void pose() {
        scroll = Math.max(0, Math.min(scroll, rows() - ROWS));
        for (int i = scroll * COLUMNS; i < Math.min(emotes.size(), (scroll + ROWS) * COLUMNS); i++) {
            Emote one = emotes.get(i);
            String name = one.name().get();
            add.accept(new PhotoCell(left + i % COLUMNS * (TAB + 1), y + (i / COLUMNS - scroll) * (TAB + 1), TAB, TAB, name, () -> {
                if (name.equals(EmotePlay.name())) EmotePlay.stop();
                else EmotePlay.launch(one);
                actions.rebuild();
            }).item(one.icon()).lit(name.equals(emote)));
        }
        y += ROWS * (TAB + 1) + 2;
        row(new Ui.Slider(left, y, w, L.t("Moment"), EmotePlay.moment(), 0, 1, EmotePlay::moment,
                v -> EmotePlay.playing() ? String.format("%.1f s", EmotePlay.seconds()) : "-").follow(EmotePlay::moment)
                .tip(L.t("Drag to choose the exact moment of the emote. Time stops by itself.")));
        time();
        row(new Ui.Btn(left, y, w, L.t("All the emotes, by name"), "", actions::emotes)
                .tip(L.t("Emotes and attacks of the server. The attacks are only images: nobody is hit.")));
    }

    private void character() {
        toggle(L.t("Visible"), PhotoMode.showPlayer(), PhotoMode::showPlayer);
        toggle(L.t("Aura stones"), !Settings.get().effects.hideAuraRocks, on -> {
            Settings.get().effects.hideAuraRocks = !on;
            Settings.get().save();
        }).tip(L.t("The small stones that your aura tears from the ground."));
        y += 4;
        toggle(L.t("Preview outfit"), Preview.inWorld(), on -> {
            // Nothing is being previewed: something must be chosen first.
            if (on && Preview.empty()) actions.dress();
            else Preview.inWorld(on);
        }).tip(L.t("Your character wears the outfit you tried on. Only you see it, until you leave this mode."));
        row(new Ui.Btn(left, y, w, L.t("Choose the outfit"), "", actions::dress));
    }

    private void sky() {
        pair(hour(L.t("Dawn"), 5.8), hour(L.t("Noon"), 12));
        pair(hour(L.t("Sunset"), 18.2), hour(L.t("Night"), 0));
        row(new Ui.Slider(left, y, w, L.t("Hour"), PhotoScene.hour(), -1, 24, v -> PhotoScene.hour(v < 0 ? -1 : v),
                v -> v < 0 ? L.t("Server") : clock(v)).follow(PhotoScene::hour).tip(L.t("All the way to the left: the hour of the server.")));
        y += 4;
        pair(weather(Weather.CLEAR), weather(Weather.RAIN));
        pair(weather(Weather.STORM), weather(Weather.SNOW));
        row(weather(Weather.SERVER).at(left, y, w));
        y += 4;
        time();
    }

    private void effects() {
        for (Effect effect : Effect.values()) {
            int i = effect.ordinal();
            add.accept(new PhotoCell(left, y + i * 15, w, 14, effect.title.get(), () -> {
                Ambience.choose(Ambience.effect() == effect ? null : effect);
                actions.rebuild();
            }).image(IMAGES[i]).lit(Ambience.effect() == effect));
        }
        y += Effect.values().length * 15 + 1;
        row(new Ui.Slider(left, y, w, L.t("Quantity"), Ambience.amount(), 0.1, 1, Ambience::amount, Ui::percent));
    }

    // ------------------------------------------------------------------ their rows

    /** A button whose place is not known yet. */
    private record Choice(String name, boolean lit, Runnable action) {
        Ui.Btn at(int x, int y, int w) {
            return new Ui.Btn(x, y, w, name, "", action).lit(lit);
        }
    }

    private static Choice button(String name, Runnable action) {
        return new Choice(name, false, action);
    }

    private Choice hour(String name, double hour) {
        return new Choice(name, PhotoScene.hour() == hour, () -> {
            PhotoScene.hour(hour);
            actions.rebuild();
        });
    }

    private Choice weather(Weather weather) {
        return new Choice(switch (weather) {
            case SERVER -> L.t("Weather of the server");
            case CLEAR -> L.t("Clear");
            case RAIN -> L.t("Rain");
            case STORM -> L.t("Storm");
            case SNOW -> L.t("Snow");
        }, PhotoScene.weather() == weather, () -> {
            PhotoScene.weather(weather);
            actions.rebuild();
        });
    }

    private void row(AbstractWidget widget) {
        add.accept(widget);
        y += ROW;
    }

    private void pair(Choice first, Choice second) {
        int half = (w - GAP) / 2;
        add.accept(first.at(left, y, half));
        row(second.at(left + w - half, y, half));
    }

    private Ui.Toggle toggle(String name, boolean on, Consumer<Boolean> change) {
        Ui.Toggle toggle = new Ui.Toggle(left, y, w, name, on, () -> {
            change.accept(!on);
            actions.rebuild();
        });
        row(toggle);
        return toggle;
    }

    private void time() {
        toggle(L.t("Stop time"), PhotoScene.frozen(), PhotoScene::freeze)
                .tip(L.t("Stops players, monsters, particles and emotes on your screen. The server goes on."));
    }

    private static String clock(double hour) {
        int minutes = (int) Math.round(hour * 60) % 1440;
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    private int rows() {
        return (emotes.size() + COLUMNS - 1) / COLUMNS;
    }

    // ------------------------------------------------------------------ on screen

    /** Time or the emote stopped by themselves: the buttons no longer tell the truth. */
    boolean stale() {
        return frozen != PhotoScene.frozen() || !emote.equals(EmotePlay.name());
    }

    /** On the panel: the camera must neither turn nor zoom. */
    boolean covers(double mx, double my) {
        return open != null && mx >= X && mx < X + W && my >= top && my < top + H;
    }

    /** True when the list of emotes moved. */
    boolean scrolled(double way) {
        int before = scroll;
        if (open == Tab.POSE) scroll = Math.max(0, Math.min(scroll - (int) Math.signum(way), rows() - ROWS));
        return scroll != before;
    }

    void draw(GuiGraphics g) {
        if (open == null) return;
        Ui.frame(g, X, top, W, H);
        Ui.banner(g, X + W / 2, top + 5, W - 8, open.title.get());
        if (open == Tab.POSE) Ui.scrollbar(g, left + w + 1, top + 24, ROWS * (TAB + 1) - 1, scroll, rows() - ROWS);
    }
}
