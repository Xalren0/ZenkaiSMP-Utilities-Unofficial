package fr.zenkaismputilities.quality;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Fluid or Pretty (/zmpuquality): two big buttons, what the PC can do, and the way back. */
public final class QualityScreen extends ZScreen {
    private static final int W = 300, H = 196;

    private final Screen parent;
    private int x, y;
    private boolean loading;

    public QualityScreen(Screen parent) {
        super(L.t("Fluid or Pretty"));
        this.parent = parent;
    }

    /** Value of its row in the menu. */
    public static String state() {
        String mode = Settings.get().quality.qualityMode;
        return mode.isEmpty() ? "" : QualityLogic.PRETTY.equals(mode) ? L.t("Pretty") : L.t("Fluid");
    }

    @Override
    protected void init() {
        QualitySettings s = Settings.get().quality;
        boolean chosen = !s.qualityMode.isEmpty();
        int half = (W - 26) / 2, left = x = (width - W) / 2;
        y = Math.max(4, (height - H) / 2);
        addRenderableWidget(new Big(left + 10, y + 44, half, QualityLogic.FLUID, L.t("Fluid"), L.t("FPS first. No shader, light effects."),
                "minecraft:feather"));
        addRenderableWidget(new Big(left + 16 + half, y + 44, half, QualityLogic.PRETTY, L.t("Pretty"), L.t("The view first, as far as your PC allows."),
                "minecraft:spyglass"));
        int row = y + 104;
        if (chosen) {
            addRenderableWidget(new Ui.Slider(left + 10, row, half, L.t("View distance"), minecraft.options.renderDistance().get(), 4, 24, v -> {
                int chunks = (int) Math.round(v);
                if (chunks != minecraft.options.renderDistance().get()) minecraft.options.renderDistance().set(chunks);
            }, v -> Math.round(v) + " chunks"));
            if (Shaders.pack() != null) addRenderableWidget(new Ui.Toggle(left + 16 + half, row, half, "Shader", Shaders.on(), () -> later(
                    () -> Quality.show(minecraft, Shaders.set(!Shaders.on()))))
                    .tip(L.t("The one you chose in Oculus. The image freezes for a few seconds while it loads.")));
        }
        row += 22;
        if (chosen) addRenderableWidget(new Ui.Btn(left + 10, row, W - 20, Quality.searching() ? L.t("STOP") : L.t("Find the best for my PC"), "", () -> {
            if (Quality.searching()) Quality.halt(minecraft);
            else {
                minecraft.setScreen(null);
                Quality.search(minecraft);
            }
        }).tip(L.t("Tries several view distances where you stand, for about a minute, and keeps the farthest one that stays smooth.")));
        row += 22;
        if (s.qualityBefore != null) addRenderableWidget(new Ui.Btn(left + 10, row, half, L.t("My settings from before"), "",
                () -> later(() -> Quality.restore(minecraft))).tip(L.t("Everything back to what you had before your first choice here, shader included.")));
        addRenderableWidget(new Ui.Btn(s.qualityBefore != null ? left + 16 + half : left + (W - half) / 2, row, half, L.t("Done"), "", this::onClose));
    }

    private void later(Runnable work) {
        if (loading || Quality.searching()) return;
        loading = true;
        Quality.soon(() -> {
            work.run();
            loading = false;
            if (minecraft.screen == this) rebuildWidgets();
        });
    }

    private final class Big extends Ui.Btn {
        private final String mode, name, text, icon;

        Big(int x, int y, int w, String mode, String name, String text, String icon) {
            super(x, y, w, name, "", () -> later(() -> Quality.mode(minecraft, mode)));
            height = 52;
            this.mode = mode;
            this.name = name;
            this.text = text;
            this.icon = icon;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean on = mode.equals(Settings.get().quality.qualityMode);
            Ui.card(g, getX(), getY(), width, height, isHoveredOrFocused() || on);
            if (on) g.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, Ui.ORANGE_LIGHT);
            Ui.drawIcon(g, icon, getX() + 7, getY() + 6);
            Ui.fit(g, name, getX() + 28, getY() + 10, width - 34, on ? Ui.VALUE : Ui.TEXT);
            var lines = Ui.split(text, width - 14);
            for (int i = 0; i < lines.size() && i < 2; i++) Ui.draw(g, lines.get(i), getX() + 7, getY() + 27 + i * 11, Ui.SOFT);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, width / 2, y + 5, 180, getTitle().getString());
        int power = Quality.power();
        Ui.center(g, L.t("Your PC: %s").formatted(Quality.card()) + " - " + (power == QualityLogic.STRONG ? L.t("strong") : power == QualityLogic.GOOD
                ? L.t("good") : L.t("modest")), width / 2, y + 30, W - 20, Ui.SOFT);
        Ui.center(g, loading ? L.t("Loading: the image may freeze for a few seconds") : minecraft.getFps() + " FPS", width / 2, y + H - 15, W - 20,
                loading ? Ui.VALUE : Ui.SOFT);
    }

    @Override
    public void onClose() {
        minecraft.options.save();
        minecraft.setScreen(parent);
    }
}
