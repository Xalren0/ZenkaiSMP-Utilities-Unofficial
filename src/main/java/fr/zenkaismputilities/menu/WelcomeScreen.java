package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Profiles;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Sketch;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * First launch, in four pages: the language, a profile, the two keys to know, and the end. From the menu, only the page of the profiles.
 * Everything else is found in the menu, or in SetupScreen, one slide per feature.
 */
public final class WelcomeScreen extends Screen {
    private static final int W = 320, H = 228, LANGUAGE = 0, PROFILE = 1, KEYS = 2, END = 3, PAGES = 4;
    private static final int CARD = 94, CARD_H = 134;

    private final Screen parent;
    /** Opened from the menu for the profiles alone. */
    private final boolean only;
    private int page, direction = 1;
    private long pageStart = System.currentTimeMillis();

    public WelcomeScreen(Screen parent, boolean only) {
        super(Ui.text(L.t("Setup")));
        this.parent = parent;
        this.only = only;
        if (only) page = PROFILE;
    }

    static String name(Profiles.Kind kind) {
        if (kind == null) return L.t("Yours");
        return switch (kind) {
            case SIMPLE -> L.t("Simple");
            case COMBAT -> L.t("Combat");
            case COMPLETE -> L.t("Complete");
        };
    }

    private static String idea(Profiles.Kind kind) {
        return switch (kind) {
            case SIMPLE -> L.t("The game as you know it");
            case COMBAT -> L.t("Made for fights");
            case COMPLETE -> L.t("Everything the mod can do");
        };
    }

    private static String[] parts(Profiles.Kind kind) {
        return switch (kind) {
            case SIMPLE -> new String[] {L.t("HD skins"), L.t("Wheels"), L.t("Normal camera")};
            case COMBAT -> new String[] {L.t("New camera"), L.t("Smart lock-on"), L.t("Fight alerts")};
            case COMPLETE -> new String[] {L.t("All of Combat"), L.t("Chat tabs"), L.t("Extra buttons")};
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(2, (height - H) / 2);
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        int x = left(), y = top(), nav = y + H - 24;
        if (page == KEYS) {
            addRenderableWidget(KeyBind.button(x + 20, y + 160, 136, L.t("Command wheels"), ModKeys.WHEEL, this::rebuildWidgets));
            addRenderableWidget(KeyBind.button(x + 164, y + 160, 136, L.t("Mod menu"), ModKeys.MENU, this::rebuildWidgets));
        } else if (page == END) {
            addRenderableWidget(new Ui.Btn(x + 20, y + 160, 136, L.t("Auto join"), ConfigScreen.onOff(s.general.autoJoin), () -> {
                s.general.autoJoin = !s.general.autoJoin;
                rebuildWidgets();
            }).lit(s.general.autoJoin).tip(L.t("The game opens on ZenkaiSMP")));
            addRenderableWidget(new Ui.Btn(x + 164, y + 160, 136, L.t("All the features"), "", () -> {
                finish();
                minecraft.setScreen(new SetupScreen(parent));
            }).tip(L.t("One animated page per feature, with its switch.")));
        }
        if (only) {
            if (Profiles.canUndo()) addRenderableWidget(new Ui.Btn(x + 12, nav, 90, L.t("Undo"), "", () -> {
                Profiles.undo(s);
                rebuildWidgets();
            }));
            addRenderableWidget(new Ui.Btn(x + W - 102, nav, 90, L.t("Done"), "", this::onClose));
            return;
        }
        if (page > 0) addRenderableWidget(new Ui.Btn(x + 12, nav, 90, L.t("Previous"), "", () -> turn(-1)));
        addRenderableWidget(new Ui.Btn(x + W - 102, nav, 90, page < END ? L.t("Next") : L.t("Let's go!"), "", () -> {
            if (page < END) turn(1);
            else onClose();
        }));
    }

    private void turn(int step) {
        KeyBind.cancel();
        page = Math.max(0, Math.min(END, page + step));
        direction = step;
        pageStart = System.currentTimeMillis();
        rebuildWidgets();
    }

    private void finish() {
        // A new player has just discovered everything: nothing to announce.
        if (!Settings.get().menu.setupDone) Features.markSeen();
        Settings.get().menu.setupDone = true;
        Settings.get().save();
    }

    @Override
    public void onClose() {
        if (!only) finish();
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        KeyBind.cancel();
        Settings.get().save();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!KeyBind.key(keyCode, scanCode)) return super.keyPressed(keyCode, scanCode, modifiers);
        rebuildWidgets();
        return true;
    }

    private int cardX(int i) {
        return left() + 13 + i * (CARD + 6);
    }

    private int card(double mouseX, double mouseY) {
        if (page != PROFILE || mouseY < top() + 44 || mouseY >= top() + 44 + CARD_H) return -1;
        for (int i = 0; i < 3; i++) if (mouseX >= cardX(i) && mouseX < cardX(i) + CARD) return i;
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (KeyBind.mouse(button)) {
            rebuildWidgets();
            return true;
        }
        if (button == 0) {
            int card = card(mouseX, mouseY);
            if (card >= 0) {
                Sfx.click();
                Profiles.apply(Settings.get(), Profiles.Kind.values()[card]);
                rebuildWidgets();
                return true;
            }
            for (int i = 0; page == LANGUAGE && i < 4; i++) {
                int cx = left() + 18 + (i % 2) * 146, cy = top() + 56 + (i / 2) * 58;
                if (mouseX < cx || mouseX >= cx + 138 || mouseY < cy || mouseY >= cy + 50) continue;
                Sfx.click();
                Settings.get().general.language = L.CODES[i];
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private String title() {
        return switch (page) {
            case LANGUAGE -> "Language - Langue - Idioma";
            case PROFILE -> L.t("Your profile");
            case KEYS -> L.t("Two keys to know");
            default -> L.t("All set!");
        };
    }

    private String caption() {
        return switch (page) {
            case LANGUAGE -> L.t("Choose your language");
            case PROFILE -> only ? L.t("Your keys, wheels, presets and lists stay") : L.t("Choose one, you can change it later");
            case KEYS -> L.t("Hold the key, right click: next wheel");
            default -> L.t("Change everything in the mod menu");
        };
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        HudEraser.inHud(false);
        long now = System.currentTimeMillis();
        double t = (now % 1_000_000_000L) / 1000.0, since = (now - pageStart) / 1000.0;
        int x = left(), y = top(), cx = x + W / 2;
        SetupScreen.background(g, width, height, minecraft.level == null, t);
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, cx, y + 7, 220, title());

        // The new page comes in from the side.
        double rest = Math.pow(1 - Math.min(1, since / 0.35), 3);
        g.enableScissor(x + 6, y + 26, x + W - 6, y + 182);
        g.pose().pushPose();
        g.pose().translate((float) (rest * direction * W), 0, 0);
        Ui.center(g, caption(), cx, y + 30, W - 24, Ui.VALUE);
        switch (page) {
            case LANGUAGE -> SetupPages.language(g, x + 12, y + 44, t, since);
            case PROFILE -> {
                Profiles.Kind chosen = Profiles.current(Settings.get());
                int over = card(mouseX, mouseY);
                for (int i = 0; i < 3; i++) {
                    Profiles.Kind kind = Profiles.Kind.values()[i];
                    card(g, cardX(i), y + 44, kind, kind == chosen, i == over, t, Math.max(0, since - i * 0.08));
                }
            }
            default -> {
                g.fill(x + 12, y + 44, x + W - 12, y + 154, 0xFF0E0D0C);
                g.renderOutline(x + 12, y + 44, W - 24, 110, Ui.ORANGE_DARK);
                if (page == KEYS) SetupPages.wheels(g, x + 12, y + 44, t, since);
                else SetupPages.end(g, x + 12, y + 44, t, since);
            }
        }
        g.pose().popPose();
        g.disableScissor();
        if (!only) SetupScreen.balls(g, cx, y, PAGES, page);
    }

    /** Card of a profile: its warrior with the aura of the profile, its name and three things it holds. */
    private static void card(GuiGraphics g, int x, int y, Profiles.Kind kind, boolean on, boolean over, double t, double since) {
        int lift = (int) Math.round((1 - Sketch.ease(Math.min(1, since / 0.3))) * 14) - (over ? 2 : 0), cx = x + CARD / 2;
        int aura = kind == Profiles.Kind.SIMPLE ? 0x60C0FF : kind == Profiles.Kind.COMBAT ? 0xFF5030 : 0xFFD040;
        y += lift;
        g.fill(x, y, x + CARD, y + CARD_H, over || on ? 0xFF2A2118 : 0xFF0E0D0C);
        g.fillGradient(x + 1, y + 1, x + CARD - 1, y + 66, 0, (over || on ? 0x60 : 0x30) << 24 | aura);
        // Rising ki, stronger on the card being looked at.
        for (int i = 0; i < 14; i++) {
            int px = cx + (int) (Math.sin(i * 2.4) * 30), rise = (int) ((t * (over || on ? 46 : 20) + i * 17) % 52);
            int alpha = (int) (200 * (1 - rise / 52.0));
            g.fill(px, y + 62 - rise, px + 2, y + 66 - rise, alpha << 24 | aura);
        }
        int hop = over || on ? (int) (Math.abs(Math.sin(t * 5)) * 4) : 0;
        Sketch.fighter(g, cx, y + 64 - hop, 3, Sketch.FRONT);
        if (kind == Profiles.Kind.COMBAT) Sketch.crosshair(g, cx, y + 40 - hop);
        if (kind == Profiles.Kind.COMPLETE) for (int i = 0; i < 7; i++) {
            double a = t * 1.2 + Math.PI * 2 * i / 7;
            Sketch.disc(g, cx + (int) (Math.cos(a) * 36), y + 40 + (int) (Math.sin(a) * 14), 3, Ui.ORANGE);
        }
        g.fill(x + 1, y + 66, x + CARD - 1, y + 67, Ui.ORANGE_DARK);
        Ui.center(g, name(kind), cx, y + 71, CARD - 6, on ? Ui.VALUE : Ui.TEXT);
        Ui.center(g, idea(kind), cx, y + 83, CARD - 6, Ui.MUTED);
        String[] parts = parts(kind);
        for (int i = 0; i < parts.length; i++) Ui.center(g, parts[i], cx, y + 97 + i * 11, CARD - 8, Ui.TEXT);
        g.renderOutline(x, y, CARD, CARD_H, on ? Ui.ORANGE : over ? Ui.ORANGE_LIGHT : 0xFF3A3632);
        if (on) g.renderOutline(x - 1, y - 1, CARD + 2, CARD_H + 2, Ui.ORANGE_LIGHT);
    }
}
