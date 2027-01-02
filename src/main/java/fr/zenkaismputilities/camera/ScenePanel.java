package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.Ambience.Effect;
import fr.zenkaismputilities.camera.PhotoScene.Weather;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.emote.EmotePlay;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.ResourceLocation;

/** Left panel of photo mode: the emote and its moment, the time, the hour, the weather and the effects. */
final class ScenePanel {
    private static final int W = 130, H = 236, CELL = 22, COLUMNS = 5;
    private static final ResourceLocation[] IMAGES = new ResourceLocation[Effect.values().length];

    static {
        for (Effect effect : Effect.values()) IMAGES[effect.ordinal()] =
                new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/particle/" + effect.file(0) + ".png");
    }

    private final int y;
    private final boolean frozen = PhotoScene.frozen();
    private final String emote = EmotePlay.name();

    /**
     * @param emotes opens the emotes menu
     * @param again  builds the buttons again after a click that changes one
     */
    ScenePanel(int height, Consumer<AbstractWidget> add, Runnable emotes, Runnable again) {
        y = (height - H) / 2;
        int x = 6, w = W - 8, top = y + 22;
        add.accept(new Ui.Btn(x, top, w, L.t("Emotes"), EmotePlay.name(), emotes)
                .tip(L.t("Emotes and attacks of the server. The attacks are only images: nobody is hit.")));
        add.accept(new Ui.Slider(x, top + 18, w, L.t("Moment"), EmotePlay.moment(), 0, 1, EmotePlay::moment,
                v -> EmotePlay.playing() ? String.format("%.1f s", EmotePlay.seconds()) : "-").follow(EmotePlay::moment)
                .tip(L.t("Drag to choose the exact moment of the emote. Time stops by itself.")));
        add.accept(new Ui.Btn(x, top + 36, w, L.t("Stop the emote"), "", EmotePlay::stop));
        add.accept(new Ui.Btn(x, top + 54, w, L.t("Time"), PhotoScene.frozen() ? L.t("Stopped") : L.t("Running"), () -> {
            PhotoScene.freeze(!PhotoScene.frozen());
            again.run();
        }).lit(PhotoScene.frozen()).tip(L.t("Stops players, monsters, particles and emotes on your screen. The server goes on.")));
        add.accept(new Ui.Slider(x, top + 72, w, L.t("Hour"), PhotoScene.hour(), -1, 24, v -> PhotoScene.hour(v < 0 ? -1 : v),
                v -> v < 0 ? L.t("Server") : clock(v)).tip(L.t("All the way to the left: the hour of the server.")));
        add.accept(new Ui.Btn(x, top + 90, w, L.t("Weather"), name(PhotoScene.weather()), () -> {
            Weather[] all = Weather.values();
            PhotoScene.weather(all[(PhotoScene.weather().ordinal() + 1) % all.length]);
            again.run();
        }));
        add.accept(new Ui.Slider(x, top + 190, w, L.t("Quantity"), Ambience.amount(), 0.1, 1, Ambience::amount, Ui::percent));
    }

    /** Time or the emote stopped by themselves: the buttons no longer tell the truth. */
    boolean stale() {
        return frozen != PhotoScene.frozen() || !emote.equals(EmotePlay.name());
    }

    private static String clock(double hour) {
        int minutes = (int) Math.round(hour * 60) % 1440;
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    private static String name(Weather weather) {
        return switch (weather) {
            case SERVER -> L.t("Server");
            case CLEAR -> L.t("Clear");
            case RAIN -> L.t("Rain");
            case STORM -> L.t("Storm");
            case SNOW -> L.t("Snow");
        };
    }

    private int cellX(int i) {
        return 2 + (W - COLUMNS * (CELL + 2) + 2) / 2 + i % COLUMNS * (CELL + 2);
    }

    private int cellY(int i) {
        return y + 148 + i / COLUMNS * (CELL + 2);
    }

    private int at(double mx, double my) {
        for (int i = 0; i < IMAGES.length; i++)
            if (mx >= cellX(i) && mx < cellX(i) + CELL && my >= cellY(i) && my < cellY(i) + CELL) return i;
        return -1;
    }

    /** True when the click was on the panel: the camera must not turn. */
    boolean clicked(double mx, double my) {
        int i = at(mx, my);
        if (i >= 0) {
            Effect wanted = Effect.values()[i];
            Sfx.click();
            Ambience.choose(Ambience.effect() == wanted ? null : wanted);
        }
        return mx >= 2 && mx < 2 + W && my >= y && my < y + H;
    }

    void draw(GuiGraphics g, int mouseX, int mouseY) {
        Ui.frame(g, 2, y, W, H);
        Ui.banner(g, 2 + W / 2, y + 4, W - 8, L.t("Scene"));
        int over = at(mouseX, mouseY);
        Effect shown = over >= 0 ? Effect.values()[over] : Ambience.effect();
        Ui.center(g, shown == null ? L.t("Effects") : shown.title.get(), 2 + W / 2, y + 134, W - 12, over >= 0 ? Ui.TEXT : Ui.SECTION);
        for (int i = 0; i < IMAGES.length; i++) {
            int x = cellX(i), top = cellY(i);
            boolean on = Ambience.effect() != null && Ambience.effect().ordinal() == i;
            Ui.card(g, x, top, CELL, CELL, on || i == over);
            g.blit(IMAGES[i], x + 3, top + 3, 16, 16, 0f, 0f, 32, 32, 32, 32);
        }
    }
}
