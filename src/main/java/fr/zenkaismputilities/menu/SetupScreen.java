package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.hud.HudLayout;
import fr.zenkaismputilities.ui.Sketch;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * First setup: the language, then one animated slide per feature. Each drawing shows what the current choice does, and changes as soon as
 * the choice does.
 */
public final class SetupScreen extends Screen {
    private static final int W = 320, H = 228;
    private static final int LANGUAGE = 0, CAMERA = 1, FREE = 2, WHEEL = 3, KI = 4, HUD = 5, RIFT = 6,
            JOIN = 7, PHOTO = 8, FIXED = 9;

    /** Slides added by the Features list, between PHOTO and the last one. */
    private List<Features.Feature> extras = Features.choices();

    /** Screen to go back to afterwards, or null to return to the game. */
    private final Screen parent;
    private int page, direction = 1;
    private long pageStart = System.currentTimeMillis();
    private long barChanged;

    /** Every feature, one slide each. The first launch itself is WelcomeScreen. */
    public SetupScreen(Screen parent) {
        super(Ui.text(L.t("Setup")));
        this.parent = parent;
        page = CAMERA;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int last() {
        return FIXED + extras.size();
    }

    /** Feature of the current slide, or null for a fixed slide. */
    private Features.Feature extra() {
        return page >= FIXED && page < last() ? extras.get(page - FIXED) : null;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(2, (height - H) / 2);
    }

    /** Choice button: the active choice is surrounded by an orange halo. */
    private void choice(int x, String label, BooleanSupplier selected, Runnable pick) {
        int y = top() + 160;
        addRenderableWidget(new Ui.Btn(x, y, 136, label, "", () -> {
            pick.run();
            rebuildWidgets();
        }) {
            @Override
            public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                if (!selected.getAsBoolean()) return;
                g.renderOutline(getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, Ui.ORANGE_LIGHT);
                g.renderOutline(getX() - 2, getY() - 2, getWidth() + 4, getHeight() + 4, Ui.ORANGE);
            }
        });
    }

    private void yesNo(BooleanSupplier value, Consumer<Boolean> set) {
        int x = left() + 20;
        choice(x, L.t("Turn on"), value, () -> set.accept(true));
        choice(x + 144, L.t("Turn off"), () -> !value.getAsBoolean(), () -> set.accept(false));
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        // The language may have changed.
        extras = Features.choices();
        int x = left(), y = top();
        switch (page) {
            case CAMERA -> yesNo(() -> s.camera.cameraModule, v -> {
                // As in the menu: free look must not stay open without the mod camera.
                FreeLook.stop();
                s.camera.cameraModule = v;
            });
            case FREE -> {
                choice(x + 20, L.t("Press once"), () -> s.camera.freeViewToggle, () -> s.camera.freeViewToggle = true);
                choice(x + 164, L.t("Keep held"), () -> !s.camera.freeViewToggle,
                        () -> s.camera.freeViewToggle = false);
            }
            case WHEEL -> {
                Features.Cycle style = Features.wheelStyle();
                addRenderableWidget(new Ui.Btn(x + 20, y + 160, 136, L.t("Wheel style"), style.name().get(), () -> {
                    style.next().run();
                    rebuildWidgets();
                }));
                addRenderableWidget(KeyBind.button(x + 164, y + 160, 136, L.t("Key"), ModKeys.WHEEL, this::rebuildWidgets));
            }
            case PHOTO -> addRenderableWidget(KeyBind.button(x + 92, y + 160, 136, L.t("Key"), ModKeys.PHOTO, this::rebuildWidgets));
            case KI -> addRenderableWidget(new Ui.Slider(x + 60, y + 160, 200, L.t("Ki weapons"),
                    s.effects.kiWeaponView, 0, 100, v -> s.effects.kiWeaponView = (int) Math.round(v), v -> Math.round(v) + "%"));
            case HUD -> {
                choice(x + 20, L.t("Bar below"), () -> !s.hud.hotbarVertical, () -> hotbar(false));
                choice(x + 164, L.t("Bar on the left"), () -> s.hud.hotbarVertical, () -> hotbar(true));
            }
            case RIFT -> yesNo(() -> s.travel.riftReturn, v -> s.travel.riftReturn = v);
            case JOIN -> yesNo(() -> s.general.autoJoin, v -> s.general.autoJoin = v);
            default -> {
                if (extra() != null) {
                    Features.Choice choice = extra().choice();
                    AbstractWidget button = Features.button(choice, x + 92, y + 160, 136, this, this::rebuildWidgets);
                    if (button != null) addRenderableWidget(button);
                    else yesNo(choice.get(), choice.set());
                }
            }
        }
        int nav = y + H - 24;
        if (page > 0) {
            addRenderableWidget(new Ui.Btn(x + 12, nav, 90, L.t("Previous"), "", () -> turn(-1)));
        }
        if (page > 0 && page < last()) {
            addRenderableWidget(new Ui.Btn(x + 118, nav, 84, L.t("Skip all"), "", this::onClose));
        }
        addRenderableWidget(new Ui.Btn(x + W - 102, nav, 90,
                page < last() ? L.t("Next") : L.t("Let's go!"), "", () -> {
            if (page < last()) turn(1);
            else onClose();
        }));
    }

    private void hotbar(boolean vertical) {
        Settings s = Settings.get();
        // Already the case: the place chosen in the editor is kept.
        if (s.hud.hotbarVertical == vertical) return;
        s.hud.hotbarVertical = vertical;
        barChanged = System.currentTimeMillis();
        s.hud.layout.remove(HudLayout.HOTBAR);
    }

    private void turn(int step) {
        KeyBind.cancel();
        page = Math.max(0, Math.min(last(), page + step));
        direction = step;
        pageStart = System.currentTimeMillis();
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!KeyBind.key(keyCode, scanCode)) return super.keyPressed(keyCode, scanCode, modifiers);
        rebuildWidgets();
        return true;
    }

    @Override
    public void removed() {
        KeyBind.cancel();
    }

    @Override
    public void onClose() {
        // A new player has just discovered everything: nothing to announce.
        if (!Settings.get().menu.setupDone) Features.markSeen();
        Settings.get().menu.setupDone = true;
        Settings.get().save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (KeyBind.mouse(button)) {
            rebuildWidgets();
            return true;
        }
        if (page == LANGUAGE && button == 0) {
            for (int i = 0; i < 4; i++) {
                int cx = left() + 18 + (i % 2) * 146, cy = top() + 56 + (i / 2) * 58;
                if (mouseX >= cx && mouseX < cx + 138 && mouseY >= cy && mouseY < cy + 50) {
                    Settings.get().general.language = L.CODES[i];
                    rebuildWidgets();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private String title() {
        return switch (page) {
            case LANGUAGE -> "Language - Langue - Idioma";
            case CAMERA -> L.t("New camera");
            case FREE -> L.t("Free view");
            case WHEEL -> L.t("Command wheels");
            case KI -> L.t("Ki weapons");
            case HUD -> L.t("Item bar");
            case RIFT -> L.t("Time rift return");
            case JOIN -> L.t("Auto join");
            case PHOTO -> L.t("Photo mode");
            default -> extra() != null ? extra().title() : L.t("All set!");
        };
    }

    private String caption() {
        Settings s = Settings.get();
        return switch (page) {
            case LANGUAGE -> L.t("Choose your language");
            case CAMERA -> s.camera.cameraModule ? L.t("Smooth view behind your fighter")
                    : L.t("The game's normal F5");
            case FREE -> L.t("Look around without turning");
            case WHEEL -> L.t("Hold the key, right click: next wheel");
            case KI -> L.t("How much room your weapon takes");
            case HUD -> L.t("Where do you want your items?");
            case RIFT -> s.travel.riftReturn ? L.t("After /exit, straight back to the rifts")
                    : L.t("You stay at spawn");
            case JOIN -> s.general.autoJoin ? L.t("The game opens on ZenkaiSMP")
                    : L.t("You click the server button");
            case PHOTO -> L.t("Free camera, no interface");
            default -> {
                Features.Choice c = extra() == null ? null : extra().choice();
                yield c == null ? L.t("Change everything in the mod menu")
                        : c.get().getAsBoolean() ? c.on() : c.off();
            }
        };
    }

    static void background(GuiGraphics g, int width, int height, boolean menu, double t) {
        if (menu) g.fillGradient(0, 0, width, height, 0xFF0C0A14, 0xFF26160A);
        else g.fill(0, 0, width, height, Theme.veil(0xB0000000));
        // Rising ki sparks.
        int sparkle = Theme.on() ? Ui.GLOW : 0xFFE070;
        for (int i = 0; i < 40; i++) {
            double speed = 18 + (i * 7) % 23;
            int px = (i * 97 + (int) (Math.sin(t + i) * 6)) % Math.max(1, width);
            int py = height - (int) ((t * speed + i * 53) % (height + 20));
            g.fill(px, py, px + 1, py + 3 + i % 3, i % 3 == 0 ? 0x90000000 | sparkle : 0x60000000 | Ui.ORANGE & 0xFFFFFF);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        HudEraser.inHud(false);
        long now = System.currentTimeMillis();
        double t = (now % 1_000_000_000L) / 1000.0, since = (now - pageStart) / 1000.0;
        int x = left(), y = top(), cx = x + W / 2;
        background(g, width, height, minecraft.level == null, t);
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, cx, y + 7, 220, title());

        // The new slide comes in from the side.
        double p = Math.min(1, since / 0.35), rest = (1 - p) * (1 - p) * (1 - p);
        g.enableScissor(x + 6, y + 26, x + W - 6, y + 158);
        g.pose().pushPose();
        g.pose().translate((float) (rest * direction * W), 0, 0);
        Ui.center(g, caption(), cx, y + 30, W - 24, Ui.VALUE);
        if (page != LANGUAGE) {
            g.fill(x + 12, y + 44, x + W - 12, y + 154, 0xFF0E0D0C);
            g.renderOutline(x + 12, y + 44, W - 24, 110, Ui.ORANGE_DARK);
        }
        picture(g, x + 12, y + 44, t, since);
        g.pose().popPose();
        g.disableScissor();

        if (page == LANGUAGE) Ui.center(g, ZenkaiSMPUtilities.NAME, cx, y + 169, W - 24, Ui.MUTED);

        balls(g, cx, y, last() + 1, page);
    }

    /** Progress: one Dragon Ball per step done. */
    static void balls(GuiGraphics g, int cx, int y, int count, int page) {
        int gap = Math.min(12, (W - 24) / count);
        for (int i = 0; i < count; i++) {
            int bx = cx - count * gap / 2 + i * gap + gap / 2;
            boolean seen = i <= page;
            Sketch.disc(g, bx, y + 188, i == page ? 4 : 3, seen ? Ui.ORANGE : 0xFF3A3632);
            if (seen) {
                g.fill(bx, y + 187, bx + 1, y + 190, 0xFFD02818);
                g.fill(bx - 1, y + 188, bx + 2, y + 189, 0xFFD02818);
                g.fill(bx - 2, y + 186, bx - 1, y + 187, 0xC0FFFFFF);
            }
        }
    }

    /** Drawing area: 296 x 110 from (x, y). */
    private void picture(GuiGraphics g, int x, int y, double t, double since) {
        switch (page) {
            case LANGUAGE -> SetupPages.language(g, x, y, t, since);
            case CAMERA -> SetupPages.camera(g, x, y, t, since);
            case FREE -> SetupPages.freeView(g, x, y, t, since);
            case WHEEL -> SetupPages.wheels(g, x, y, t, since);
            case KI -> SetupPages.kiWeapon(g, x, y, t, since);
            case HUD -> SetupPages.itemBar(g, x, y, t, since, Math.max(barChanged, pageStart));
            case RIFT -> SetupPages.rift(g, x, y, t, since);
            case JOIN -> SetupPages.join(g, x, y, t, since);
            case PHOTO -> SetupPages.photo(g, x, y, t, since);
            default -> {
                if (extra() != null) extra().choice().picture().draw(g, x, y, t, since);
                else SetupPages.end(g, x, y, t, since);
            }
        }
    }
}
