package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Première configuration : la langue, puis une diapo animée par fonctionnalité.
 * Chaque dessin montre ce que fait le choix en cours, et change dès qu'on en change.
 */
public final class SetupScreen extends Screen {
    private static final int W = 320, H = 228;
    private static final int LANGUAGE = 0, CAMERA = 1, FREE = 2, WHEEL = 3, KI = 4, HUD = 5, RIFT = 6,
            JOIN = 7, PHOTO = 8, FIXED = 9;

    /** Diapos ajoutées par la liste Features, entre PHOTO et la dernière. */
    private List<Features.Feature> extras = Features.choices();

    /** Petit guerrier : K cheveux, S peau, E yeux, O tenue, B ceinture et bottes. */
    private static final String[] BACK = {
            "..K..KK..K..", "..KKKKKKKK..", ".KKKKKKKKKK.", "..KKKKKKKK..", "..KKKKKKKK..",
            "...KKKKKK...", ".OOOKKKKOOO.", "SOOOOOOOOOOS", "SSOOOOOOOOSS", "SS.OOOOOO.SS",
            "...BBBBBB...", "...OOOOOO...", "...OO..OO...", "...OO..OO...", "..BBB..BBB.."};
    private static final String[] FRONT = {
            "..K..KK..K..", "..KKKKKKKK..", ".KKKKKKKKKK.", "..KSSKSSSK..", "..SESSSSES..",
            "...SSSSSS...", ".OOOSSSSOOO.", "SOOOOBBOOOOS", "SSOOOOOOOOSS", "SS.OOOOOO.SS",
            "...BBBBBB...", "...OOOOOO...", "...OO..OO...", "...OO..OO...", "..BBB..BBB.."};

    /** Part de la roue mise en avant, sans tableau neuf à chaque image. */
    private static final float[] LIT = new float[Settings.MAX_SHORTCUTS];

    /** Écran à retrouver ensuite, ou null pour revenir au jeu. */
    private final Screen parent;
    private int page, direction = 1;
    private long pageStart = System.currentTimeMillis();
    private long barChanged;

    public SetupScreen(Screen parent) {
        super(Ui.text(L.t("Setup", "Configuration")));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int last() {
        return FIXED + extras.size();
    }

    /** Fonction de la diapo en cours, ou null pour une diapo fixe. */
    private Features.Feature extra() {
        return page >= FIXED && page < last() ? extras.get(page - FIXED) : null;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(2, (height - H) / 2);
    }

    private static String key(KeyMapping key) {
        return key.isUnbound() ? "?" : key.getTranslatedKeyMessage().getString();
    }

    // ------------------------------------------------------------------ boutons

    /** Bouton de choix : le choix actif est entouré d'un halo orange. */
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
        choice(x, L.t("Turn on", "Activer"), value, () -> set.accept(true));
        choice(x + 144, L.t("Turn off", "Désactiver"), () -> !value.getAsBoolean(), () -> set.accept(false));
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        // La langue a pu changer.
        extras = Features.choices();
        int x = left(), y = top();
        switch (page) {
            case CAMERA -> yesNo(() -> s.cameraModule, v -> {
                // Comme dans le menu : la vue libre ne doit pas rester ouverte sans la caméra du mod.
                FreeLook.stop();
                s.cameraModule = v;
            });
            case FREE -> {
                choice(x + 20, L.t("Press once", "Un appui"), () -> s.freeViewToggle, () -> s.freeViewToggle = true);
                choice(x + 164, L.t("Keep held", "Maintenir"), () -> !s.freeViewToggle,
                        () -> s.freeViewToggle = false);
            }
            case WHEEL -> {
                Features.Cycle style = Features.wheelStyle();
                addRenderableWidget(new Ui.Btn(x + 20, y + 160, 136, L.t("Wheel style", "Style de roue"), style.name().get(), () -> {
                    style.next().run();
                    rebuildWidgets();
                }));
                addRenderableWidget(KeyBind.button(x + 164, y + 160, 136, L.t("Key", "Touche"), ClientEvents.WHEEL, this::rebuildWidgets));
            }
            case PHOTO -> addRenderableWidget(KeyBind.button(x + 92, y + 160, 136, L.t("Key", "Touche"), ClientEvents.PHOTO, this::rebuildWidgets));
            case KI -> addRenderableWidget(new Ui.Slider(x + 60, y + 160, 200, L.t("Ki weapons", "Armes de ki"),
                    s.kiWeaponView, 0, 100, v -> s.kiWeaponView = (int) Math.round(v), v -> Math.round(v) + "%"));
            case HUD -> {
                choice(x + 20, L.t("Bar below", "Barre en bas"), () -> !s.hotbarVertical, () -> hotbar(false));
                choice(x + 164, L.t("Bar on the left", "Barre à gauche"), () -> s.hotbarVertical, () -> hotbar(true));
            }
            case RIFT -> yesNo(() -> s.riftReturn, v -> s.riftReturn = v);
            case JOIN -> yesNo(() -> s.autoJoin, v -> s.autoJoin = v);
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
            addRenderableWidget(new Ui.Btn(x + 12, nav, 90, L.t("Previous", "Précédent"), "", () -> turn(-1)));
        }
        if (page > 0 && page < last()) {
            addRenderableWidget(new Ui.Btn(x + 118, nav, 84, L.t("Skip all", "Tout passer"), "", this::onClose));
        }
        addRenderableWidget(new Ui.Btn(x + W - 102, nav, 90,
                page < last() ? L.t("Next", "Suivant") : L.t("Let's go!", "C'est parti !"), "", () -> {
            if (page < last()) turn(1);
            else onClose();
        }));
    }

    private void hotbar(boolean vertical) {
        Settings s = Settings.get();
        // Déjà le cas : la place choisie dans l'éditeur est gardée.
        if (s.hotbarVertical == vertical) return;
        s.hotbarVertical = vertical;
        barChanged = System.currentTimeMillis();
        s.layout.remove(HudLayout.HOTBAR);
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
        // Un nouveau joueur vient de tout découvrir : rien à lui annoncer.
        if (!Settings.get().setupDone) Settings.get().seenVersion = Features.current();
        Settings.get().setupDone = true;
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
                    Settings.get().language = L.CODES[i];
                    rebuildWidgets();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ------------------------------------------------------------------ dessin

    private String title() {
        return switch (page) {
            case LANGUAGE -> "Language - Langue - Idioma";
            case CAMERA -> L.t("New camera", "Nouvelle caméra");
            case FREE -> L.t("Free view", "Vue libre");
            case WHEEL -> L.t("Command wheels", "Roues de commandes");
            case KI -> L.t("Ki weapons", "Armes de ki");
            case HUD -> L.t("Item bar", "Barre d'objets");
            case RIFT -> L.t("Time rift return", "Retour timerift");
            case JOIN -> L.t("Auto join", "Connexion auto");
            case PHOTO -> L.t("Photo mode", "Mode photo");
            default -> extra() != null ? extra().title() : L.t("All set!", "Tout est prêt !");
        };
    }

    private String caption() {
        Settings s = Settings.get();
        return switch (page) {
            case LANGUAGE -> L.t("Choose your language", "Choisis ta langue");
            case CAMERA -> s.cameraModule ? L.t("Smooth view behind your fighter", "Vue fluide derrière ton guerrier")
                    : L.t("The game's normal F5", "Le F5 normal du jeu");
            case FREE -> L.t("Look around without turning", "Regarde autour sans te tourner");
            case WHEEL -> L.t("Hold the key, right click: next wheel", "Maintiens la touche, clic droit : roue suivante");
            case KI -> L.t("How much room your weapon takes", "La place que prend ton arme");
            case HUD -> L.t("Where do you want your items?", "Où veux-tu tes objets ?");
            case RIFT -> s.riftReturn ? L.t("After /exit, straight back to the rifts", "Après /exit, retour direct aux rifts")
                    : L.t("You stay at spawn", "Tu restes au spawn");
            case JOIN -> s.autoJoin ? L.t("The game opens on ZenkaiSMP", "Le jeu s'ouvre sur ZenkaiSMP")
                    : L.t("You click the server button", "Tu cliques sur le bouton du serveur");
            case PHOTO -> L.t("Free camera, no interface", "Caméra libre, sans interface");
            default -> {
                Features.Choice c = extra() == null ? null : extra().choice();
                yield c == null ? L.t("Change everything in the mod menu", "Tout se change dans le menu du mod")
                        : c.get().getAsBoolean() ? c.on() : c.off();
            }
        };
    }

    private void background(GuiGraphics g, double t) {
        if (minecraft.level == null) g.fillGradient(0, 0, width, height, 0xFF0C0A14, 0xFF26160A);
        else g.fill(0, 0, width, height, 0xB0000000);
        // Étincelles de ki qui montent.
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
        HudEraser.inHud = false;
        long now = System.currentTimeMillis();
        double t = (now % 1_000_000_000L) / 1000.0, since = (now - pageStart) / 1000.0;
        int x = left(), y = top(), cx = x + W / 2;
        background(g, t);
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, cx, y + 7, 220, title());

        // La nouvelle diapo glisse depuis le côté.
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

        // Progression : une boule de cristal par étape franchie.
        int count = last() + 1;
        for (int i = 0; i < count; i++) {
            int bx = cx - count * 6 + i * 12 + 6;
            boolean seen = i <= page;
            disc(g, bx, y + 188, i == page ? 4 : 3, seen ? Ui.ORANGE : 0xFF3A3632);
            if (seen) {
                g.fill(bx, y + 187, bx + 1, y + 190, 0xFFD02818);
                g.fill(bx - 1, y + 188, bx + 2, y + 189, 0xFFD02818);
                g.fill(bx - 2, y + 186, bx - 1, y + 187, 0xC0FFFFFF);
            }
        }
    }

    /** Zone du dessin : 296 x 110 à partir de (x, y). */
    private void picture(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        int cx = x + 148;
        switch (page) {
            case LANGUAGE -> {
                for (int i = 0; i < 4; i++) {
                    int bx = left() + 18 + (i % 2) * 146, by = top() + 56 + (i / 2) * 58;
                    boolean on = L.index() == i;
                    g.fill(bx, by, bx + 138, by + 50, on ? Theme.on() ? Ui.HOVER : 0xFF4A3414 : Ui.ROW);
                    g.renderOutline(bx, by, 138, 50, on ? Ui.ORANGE : 0xFF3A3632);
                    if (on) g.renderOutline(bx - 1, by - 1, 140, 52, Ui.ORANGE_LIGHT);
                    int wave = on ? (int) Math.round(Math.sin(t * 5) * 1.5) : 0;
                    flag(g, i, bx + 10, by + 13 + wave);
                    Ui.center(g, L.NAMES[i], bx + 93, by + 21, on ? Ui.VALUE : Ui.TEXT);
                }
            }
            case CAMERA -> {
                // F5 est pressé toutes les 1,8 s et la vue change.
                int step = (int) (since / 1.8);
                boolean pressed = since % 1.8 < 0.2 && step > 0;
                int view = s.cameraModule ? (step % 2 == 0 ? 0 : 1) : step % 3;
                // 0 : dos, 1 : première personne, 2 : face
                int sway = s.cameraModule ? (int) (Math.sin(t * 1.3) * 26) : 0;
                scene(g, x + 70, y + 8, 156, 94, sway);
                if (view == 1) {
                    g.fill(x + 190, y + 74, x + 214, y + 102, 0xFFE0A070);
                    g.fill(x + 188, y + 92, x + 216, y + 102, 0xFFE8741C);
                    crosshair(g, x + 148, y + 55);
                } else {
                    int size = s.cameraModule ? 4 : 5;
                    fighter(g, x + 148 + sway / 2, y + 100, size, view == 2 ? FRONT : BACK);
                }
                keycap(g, "F5", x + 36, y + 55, pressed);
                Ui.center(g, view == 1 ? "1" : view == 2 ? "3" : "2", x + 260, y + 45, Ui.ORANGE);
                Ui.center(g, "/ " + (s.cameraModule ? 2 : 3), x + 260, y + 57, Ui.MUTED);
            }
            case FREE -> {
                double cycle = since % 4.0;
                boolean orbit = cycle > 0.5 && cycle < 3.5;
                double a = orbit ? (cycle - 0.5) / 3.0 * Math.PI * 2 : 0;
                g.fill(cx - 60, y + 92, cx + 60, y + 94, 0xFF3A3632);
                for (int i = 0; i < 40; i++) {
                    double r = Math.PI * 2 * i / 40;
                    int px = cx + (int) (Math.sin(r) * 80), py = y + 58 + (int) (Math.cos(r) * 26);
                    g.fill(px, py, px + 2, py + 2, 0x80000000 | Ui.ORANGE & 0xFFFFFF);
                }
                int ex = cx + (int) (Math.sin(a) * 80), ey = y + 58 + (int) (Math.cos(a) * 26);
                boolean behind = Math.cos(a) < 0;
                if (behind) eye(g, ex, ey);
                // Le guerrier ne tourne pas : on voit son dos, puis son visage.
                fighter(g, cx, y + 92, 4, behind ? FRONT : BACK);
                if (!behind) eye(g, ex, ey);
                boolean down = s.freeViewToggle ? (cycle > 0.3 && cycle < 0.55) || cycle > 3.5 && cycle < 3.75 : orbit;
                keycap(g, key(ClientEvents.FREE), x + 44, y + 90, down);
            }
            case WHEEL -> {
                boolean two = s.wheels.size() > 1 && since % 3.6 > 1.8;
                var list = s.wheels.get(two ? 1 : 0);
                scene(g, cx - 62, y + 4, 124, 102, 0);
                int lit = (int) (t * 2.2) % Math.max(1, list.size());
                for (int i = 0; i < LIT.length; i++) LIT[i] = i == lit ? 1 : 0;
                // La vraie roue, dans le style choisi.
                g.pose().pushPose();
                g.pose().translate(cx, y + 55, 0);
                g.pose().scale(0.52f, 0.52f, 1f);
                WheelSkin.draw(g, s.wheelStyle, list, LIT, (float) (0.8 + 0.2 * Math.min(1, (since % 1.8) / 0.25)), s.wheelOpacity / 0.6, false);
                g.pose().popPose();
                Ui.center(g, two ? "2" : "1", cx, y + 51, Ui.VALUE);
                keycap(g, key(ClientEvents.WHEEL), x + 42, y + 56, true);
                Ui.center(g, "+", x + 222, y + 51, Ui.TEXT);
                mouse(g, x + 246, y + 36, two && since % 1.8 < 0.3);
            }
            case KI -> {
                scene(g, x + 60, y + 6, 176, 98, 0);
                crosshair(g, x + 148, y + 50);
                // Le bras, puis la faux qui rétrécit vers la main avec le réglage.
                int hx = x + 204, hy = y + 90;
                double k = s.kiWeaponView / 100.0;
                if (k > 0) {
                    int glow = (int) (Math.sin(t * 4) * 20);
                    int tipX = hx - (int) (62 * k), tipY = hy - (int) (58 * k);
                    line(g, hx, hy, tipX, tipY, Math.max(1, (int) (6 * k)), 0xFF9040C0);
                    for (int i = 0; i < (int) (44 * k); i++) {
                        double u = i / Math.max(1.0, 44 * k);
                        int px = tipX + i, py = tipY - (int) (Math.sin(u * Math.PI) * 16 * k);
                        int thick = Math.max(1, (int) ((1 - u) * 9 * k));
                        g.fill(px, py, px + 1, py + thick, (0xC0 + glow) << 24 | 0xE070FF);
                    }
                }
                g.fill(hx - 8, hy - 4, hx + 14, y + 104, 0xFFE0A070);
                Ui.center(g, s.kiWeaponView + "%", x + 30, y + 51, Ui.VALUE);
            }
            case HUD -> {
                scene(g, x + 50, y + 6, 196, 98, 0);
                // La barre glisse vers sa nouvelle place à chaque changement.
                double k = ease(Math.min(1, (System.currentTimeMillis() - Math.max(barChanged, pageStart)) / 600.0));
                double pulse = s.hotbarVertical ? k : 1 - k;
                for (int i = 0; i < 9; i++) {
                    int ax = x + 92 + i * 13, ay = y + 88;
                    int bx = x + 56, by = y + 12 + i * 10;
                    int px = (int) (ax + (bx - ax) * pulse), py = (int) (ay + (by - ay) * pulse);
                    int slot = (int) (t * 1.5) % 9;
                    g.fill(px, py, px + 12, py + 9 + (int) (3 * (1 - pulse)), i == slot ? Ui.ORANGE : 0xE0201C18);
                    g.fill(px + 4, py + 3, px + 8, py + 7, i % 3 == 0 ? 0xFFFFD040 : i % 3 == 1 ? 0xFF60C060 : 0xFF60A0FF);
                }
                g.fill(x + 122, y + 76, x + 210, y + 80, 0xFF20C060);
                crosshair(g, x + 148, y + 50);
            }
            case RIFT -> {
                int a = x + 48, b = cx, c = x + 248;
                g.fill(a, y + 54, c, y + 56, 0xFF3A3632);
                portal(g, a, y + 55, t);
                portal(g, c, y + 55, t + 1);
                g.fill(b - 22, y + 36, b + 22, y + 74, s.riftReturn ? 0xFFEF323D : 0xFF356030);
                g.renderOutline(b - 22, y + 36, 44, 38, Ui.MUTED);
                if (!s.riftReturn) g.renderItem(Ui.icon("minecraft:grass_block"), b - 8, y + 47);
                else {
                    g.renderOutline(b - 16, y + 60, 32, 6, 0xFFFFFFFF);
                    g.fill(b - 14, y + 62, b - 14 + (int) (28 * Math.min(1, since % 2.4 / 2.0)), y + 64, 0xFFFFFFFF);
                }
                double k = (since % 2.4) / 2.0;
                double reach = s.riftReturn ? Math.min(1, k) : Math.min(0.5, k);
                fighter(g, a + (int) ((c - a) * reach), y + 68, 2, FRONT);
                Ui.center(g, "Timerift", a, y + 82, Ui.TEXT);
                Ui.center(g, s.riftReturn ? "/exit" : "Spawn", b, y + 82, Ui.VALUE);
                Ui.center(g, s.riftReturn ? "Timerift" : "...", c, y + 82, Ui.TEXT);
            }
            case JOIN -> {
                double k = since % 3.0;
                if (s.autoJoin) {
                    g.renderItem(Ui.icon("minecraft:grass_block"), x + 34, y + 46);
                    g.fill(x + 76, y + 50, x + 210, y + 60, 0xFF2A2622);
                    g.fill(x + 78, y + 52, x + 78 + (int) (130 * Math.min(1, k / 1.6)), y + 58, Ui.ORANGE);
                    Ui.center(g, "ZenkaiSMP", x + 250, y + 70, k > 1.6 ? Ui.VALUE : Ui.MUTED);
                    disc(g, x + 250, y + 52, k > 1.6 ? 15 : 13, k > 1.6 ? Ui.ORANGE : 0xFF3A3632);
                    g.renderItem(Ui.icon("minecraft:nether_star"), x + 242, y + 44);
                } else {
                    boolean click = k > 1.6 && k < 1.9;
                    int press = click ? 2 : 0;
                    g.fill(cx - 62, y + 40 + press, cx + 62, y + 72, 0xFF801808);
                    g.fill(cx - 62, y + 36 + press, cx + 62, y + 66 + press, 0xFFD82818);
                    Ui.center(g, "ZenkaiSMP", cx, y + 47 + press, Ui.TEXT);
                    double m = Math.min(1, k / 1.5);
                    pointer(g, cx + 100 - (int) (80 * m), y + 96 - (int) (38 * m));
                }
            }
            case PHOTO -> {
                scene(g, x + 70, y + 8, 156, 94, (int) (Math.sin(t * 0.7) * 30));
                fighter(g, cx, y + 92 - (int) (Math.abs(Math.sin(t * 2)) * 12), 4, FRONT);
                // Cadre du viseur.
                for (int[] c : new int[][]{{x + 76, y + 14, 1, 1}, {x + 220, y + 14, -1, 1},
                        {x + 76, y + 96, 1, -1}, {x + 220, y + 96, -1, -1}}) {
                    g.fill(Math.min(c[0], c[0] + 14 * c[2]), c[1], Math.max(c[0], c[0] + 14 * c[2]), c[1] + 1, Ui.TEXT);
                    g.fill(c[0], Math.min(c[1], c[1] + 14 * c[3]), c[0] + 1, Math.max(c[1], c[1] + 14 * c[3]), Ui.TEXT);
                }
                double flash = since % 2.5;
                if (flash > 1.8 && flash < 2.05) {
                    int alpha = (int) (200 * (1 - (flash - 1.8) / 0.25));
                    g.fill(x + 70, y + 8, x + 226, y + 102, alpha << 24 | 0xFFFFFF);
                }
                keycap(g, key(ClientEvents.PHOTO), x + 36, y + 55, flash > 1.7 && flash < 1.95);
                keycap(g, "F2", x + 260, y + 55, false);
            }
            default -> {
                if (extra() != null) {
                    extra().choice().picture().draw(g, x, y, t, since);
                    return;
                }
                for (int i = 0; i < 7; i++) {
                    double a = t * 0.9 + Math.PI * 2 * i / 7;
                    double r = Math.min(1, since / 0.8);
                    int px = cx + (int) (Math.cos(a) * 92 * r), py = y + 55 + (int) (Math.sin(a) * 36 * r);
                    disc(g, px, py, 8, Ui.ORANGE);
                    g.fill(px - 1, py - 3, px + 1, py + 3, 0xFFD02818);
                    g.fill(px - 3, py - 1, px + 3, py + 1, 0xFFD02818);
                    g.fill(px - 5, py - 4, px - 3, py - 2, 0xC0FFFFFF);
                }
                fighter(g, cx, y + 92 + (int) (Math.sin(t * 2) * 2), 5, FRONT);
                keycap(g, key(ClientEvents.MENU), x + 36, y + 98, false);
            }
        }
    }

    /** Il marche, puis prend un coup : sans l'option, l'image saute à chaque pas et penche au coup. */
    static void steady(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().steadyCamera;
        double cycle = since % 4.0;
        boolean hit = cycle > 3.0 && cycle < 3.4;
        int jumpX = on ? 0 : hit ? (int) (Math.sin(since * 60) * 6) : (int) Math.round(Math.sin(since * 5) * 3);
        int jumpY = on ? 0 : hit ? 3 : (int) Math.round(Math.abs(Math.sin(since * 5)) * -5);
        int left = x + 60 + jumpX, top = y + 10 + jumpY;
        scene(g, left, top, 176, 92, (int) (since * 24));
        fighter(g, left + 88, top + 86 - (int) Math.round(Math.abs(Math.sin(since * 5)) * 2), 4, BACK);
        crosshair(g, left + 88, top + 30);
        if (hit) g.renderOutline(left, top, 176, 92, 0xFFE03020);
    }

    /** Le stack tenu se vide ; avec l'option, le total est affiché et le stack de réserve arrive en main. */
    static void refill(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().handRefill;
        double cycle = since % 5.0;
        int left = Math.max(0, 3 - (int) cycle), hx = x + 138, hy = y + 74, bx = x + 198, by = y + 20;
        double move = on ? ease(Math.max(0, Math.min(1, (cycle - 3) / 0.4))) : 0;
        for (int i = 0; i < 9; i++) slot(g, x + 58 + i * 20, hy - 2, i == 4);
        for (int i = 0; i < 9; i++) slot(g, x + 58 + i * 20, by - 2, false);
        if (left > 0) stack(g, hx, hy, on ? left + 64 : left);
        stack(g, bx + (int) ((hx - bx) * move), by + (int) ((hy - by) * move), 64);
    }

    private static void slot(GuiGraphics g, int x, int y, boolean held) {
        g.fill(x, y, x + 20, y + 20, held ? Ui.ORANGE : Ui.LINE);
        g.fill(x + 1, y + 1, x + 19, y + 19, 0xFF1C1914);
    }

    private static void stack(GuiGraphics g, int x, int y, int count) {
        Ui.drawIcon(g, "dragonminez:senzu_bean", x, y);
        String text = "" + count;
        // Par-dessus l'objet, comme dans un inventaire.
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        Ui.draw(g, text, x + 17 - Ui.width(text), y + 9, Ui.TEXT);
        g.pose().popPose();
    }

    /** Un écran : le jeu dans une fenêtre, ou sans bordure et l'autre fenêtre passe devant avec Alt+Tab. */
    static void borderless(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().borderless;
        int sx = x + 78, sy = y + 6, w = 140, h = 84;
        g.fill(sx - 4, sy - 4, sx + w + 4, sy + h + 4, 0xFF3A3632);
        g.fill(sx + w / 2 - 8, sy + h + 4, sx + w / 2 + 8, sy + h + 10, 0xFF3A3632);
        g.fill(sx + w / 2 - 22, sy + h + 10, sx + w / 2 + 22, sy + h + 13, 0xFF6A6460);
        g.fillGradient(sx, sy, sx + w, sy + h, 0xFF283C64, 0xFF141C30);
        if (on) {
            scene(g, sx, sy, w, h, (int) (Math.sin(t) * 16));
            fighter(g, sx + w / 2, sy + h - 6, 3, BACK);
        } else {
            g.fill(sx, sy + h - 7, sx + w, sy + h, 0xFF101418);
            g.fill(sx + 16, sy + 8, sx + w - 16, sy + 16, 0xFFD8D4D0);
            g.fill(sx + w - 23, sy + 10, sx + w - 19, sy + 14, 0xFFD02818);
            scene(g, sx + 16, sy + 16, w - 32, h - 30, (int) (Math.sin(t) * 12));
            fighter(g, sx + w / 2, sy + h - 18, 2, BACK);
        }
        double cycle = since % 3.2;
        boolean away = on && cycle > 1.2 && cycle < 2.4;
        if (away) {
            g.fill(sx + 30, sy + 14, sx + w - 30, sy + 62, 0xFFE8E4E0);
            g.fill(sx + 30, sy + 14, sx + w - 30, sy + 22, 0xFF5865F2);
            for (int i = 0; i < 4; i++) g.fill(sx + 36, sy + 28 + i * 8, sx + 70 + i * 13 % 30, sy + 31 + i * 8, 0xFF9C96B4);
        }
        boolean press = on && (cycle > 1.1 && cycle < 1.35 || cycle > 2.3 && cycle < 2.55);
        keycap(g, "Alt", x + 36, y + 38, press);
        keycap(g, "Tab", x + 36, y + 66, press);
    }

    /** Trois lignes de chat ; le gros mot est figuré par des symboles. */
    static void chat(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().chatFilter;
        g.fill(x + 40, y + 14, x + 256, y + 96, 0xA0000000);
        String[] names = {"Goku", "Vegeta", "Goku"};
        int[] colors = {0xFFFFA030, 0xFF60A0FF, 0xFFFFA030};
        for (int i = 0; i < names.length; i++) {
            if (since < 0.3 + i * 0.5) break;
            int ly = y + 24 + i * 23, lx = x + 50;
            Ui.draw(g, names[i] + ":", lx, ly, colors[i]);
            lx += Ui.width(names[i] + ":") + 5;
            if (i == 1) {
                String word = on ? "*****" : "@#$%!";
                int shake = on ? 0 : (int) Math.round(Math.sin(t * 24));
                Ui.draw(g, word, lx + shake, ly, on ? Ui.MUTED : 0xFFF04030);
            } else {
                Ui.draw(g, i == 0 ? "Kamehameha!!!" : "GG", lx, ly, Ui.TEXT);
            }
        }
    }

    /** Le temps arrive à zéro ; l'annonce descend si elle est active. */
    static void alert(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 5.0;
        int left = Math.max(0, 3 - (int) cycle);
        disc(g, x + 148, y + 86, 17, left == 0 ? Ui.ORANGE : 0xFF3A3632);
        disc(g, x + 148, y + 86, 14, 0xFF161412);
        Ui.center(g, "0:0" + left, x + 148, y + 82, left == 0 ? Ui.VALUE : Ui.TEXT);
        if (!Settings.get().fightAlert || cycle < 3) return;
        double k = ease(Math.min(1, (cycle - 3) / 0.3));
        FightAlert.banner(g, FightLogic.MONEY, x + 148, y + (int) (-64 + 68 * k), 1f, t);
    }

    /** Le coin de l'écran : le livre et sa touche, qui disparaissent si l'option est active. */
    static void book(GuiGraphics g, int x, int y, double t, double since) {
        scene(g, x + 58, y + 8, 180, 94, (int) (Math.sin(t) * 16));
        fighter(g, x + 128, y + 98, 4, BACK);
        int bx = x + 200, by = y + 26;
        if (!Settings.get().hideMissionsBook) {
            g.fill(bx, by, bx + 30, by + 60, 0xB0202430);
            g.fill(bx + 5, by + 5, bx + 25, by + 25, 0xFF000000);
            g.fill(bx + 6, by + 6, bx + 24, by + 24, 0xFFA8440C);
            g.fill(bx + 6, by + 6, bx + 9, by + 24, 0xFF7A2E08);
            disc(g, bx + 15, by + 15, 4, 0xFFFFC020);
            g.fill(bx + 21, by + 13, bx + 25, by + 17, 0xFFFFC020);
            keycap(g, "O", bx + 15, by + 43, false);
        } else {
            double k = Math.min(1, since / 0.6);
            if (k < 1) g.renderOutline(bx, by, 30, 60, (int) (200 * (1 - k)) << 24 | 0xFFC04D);
        }
    }

    /** Le guerrier au loin se rapproche tant que la touche est maintenue. */
    static void zoom(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 3.0;
        boolean held = cycle > 1.0 && cycle < 2.6;
        double k = cycle < 1.0 ? 0 : cycle < 1.2 ? ease((cycle - 1.0) / 0.2) : cycle < 2.6 ? 1 : 1 - ease(Math.min(1, (cycle - 2.6) / 0.2));
        g.enableScissor(x + 84, y + 6, x + 284, y + 104);
        g.pose().pushPose();
        g.pose().translate(x + 184, y + 55, 0);
        float zoom = (float) (1 + 2.5 * k);
        g.pose().scale(zoom, zoom, 1f);
        scene(g, -100, -49, 200, 98, 0);
        fighter(g, 0, 16, 2, FRONT);
        g.pose().popPose();
        g.disableScissor();
        crosshair(g, x + 184, y + 55);
        keycap(g, key(ClientEvents.LOOK), x + 42, y + 55, held);
    }

    /** Les thèmes défilent : une vignette mise en avant, et son portrait avec un guerrier. */
    static void themes(GuiGraphics g, int x, int y, double t, double since) {
        int count = Theme.ALL.size() - 1, lit = 1 + (int) (since / 1.2) % (count - 1), size = 34;
        Theme.portrait(g, lit, x + 12, y + 5, 60);
        fighter(g, x + 42, y + 92, 3, FRONT);
        for (int i = 1; i < count; i++) {
            int cx = x + 88 + (i - 1) % 5 * 40, cy = y + 16 + (i - 1) / 5 * 41;
            Theme.card(g, i, cx, cy, size);
            if (i == lit) g.renderOutline(cx - 2, cy - 2, size + 4, size + 4, Ui.ORANGE_LIGHT);
        }
    }

    /** Des planètes explosent l'une après l'autre ; avec le suivi, chacune s'ajoute à la liste avec son loot. */
    static void planets(GuiGraphics g, int x, int y, double t, double since) {
        String[] looks = {"lava", "gelo", "esmeralda"}, loots = {"minecraft:raw_iron", "minecraft:coal", "minecraft:diamond"};
        double cycle = since % 7.5;
        int now = (int) (cycle / 2);
        g.fill(x + 12, y + 6, x + 152, y + 104, 0xFF0A0814);
        for (int i = 0; i < 26; i++) g.fill(x + 14 + i * 53 % 135, y + 8 + i * 37 % 93, x + 15 + i * 53 % 135, y + 9 + i * 37 % 93, 0xFFB8B8D0);
        double part = cycle % 2;
        int cx = x + 92, cy = y + 52;
        if (now < 3 && part < 1.1) {
            g.pose().pushPose();
            g.pose().translate(cx - 24, cy - 24, 0);
            g.pose().scale(3f, 3f, 1f);
            Ui.drawIcon(g, "zenkaismp:textures/galaxy/gps_d_" + looks[now] + ".png", 0, 0);
            g.pose().popPose();
            if (part > 0.6) line(g, x + 14, y + 100, x + 14 + (int) ((cx - x - 20) * Math.min(1, (part - 0.6) / 0.4)), y + 100 - (int) ((y + 92 - cy) * Math.min(1, (part - 0.6) / 0.4)), 5, 0xFF60D0FF);
        } else if (now < 3 && part < 1.7) {
            double k = (part - 1.1) / 0.6;
            int alpha = (int) (255 * (1 - k)) << 24;
            if (k < 0.95) {
                disc(g, cx, cy, (int) (16 + 28 * k), alpha | 0xFF9030);
                disc(g, cx, cy, (int) (10 + 18 * k), alpha | 0xFFF0B0);
            }
        }
        boolean on = Settings.get().planetTracker;
        int done = on ? Math.min(3, cycle % 2 > 1.4 ? now + 1 : now) : 0;
        for (int i = 0; i < 3; i++) {
            int by = y + 14 + i * 28;
            g.fill(x + 164, by, x + 284, by + 24, i < done ? Ui.ORANGE : Ui.LINE);
            g.fill(x + 165, by + 1, x + 283, by + 23, 0xFF1C1914);
            if (i >= done) continue;
            Ui.drawIcon(g, "zenkaismp:textures/galaxy/gps_d_" + looks[i] + ".png", x + 170, by + 4);
            Ui.center(g, "x1", x + 204, by + 8, Ui.VALUE);
            Ui.drawIcon(g, loots[i], x + 226, by + 4);
            Ui.center(g, new String[]{"470", "728", "60"}[i], x + 262, by + 8, Ui.TEXT);
        }
    }

    /** Barre du bas de l'écran : expérience, ou mastery qui monte. */
    static void mastery(GuiGraphics g, int x, int y, double t, double since) {
        double part = since % 6.0 / 6;
        int bx = x + 57, by = y + 62;
        if (Settings.get().masteryBar) MasteryBar.bars(g, bx, by, List.of(new MasteryBar.Form("Super Saiyan", 62 + part * 30, 100)));
        else {
            g.fill(bx, by, bx + 182, by + 5, 0xFF12110F);
            g.fill(bx + 1, by + 1, bx + 1 + (int) (180 * part), by + 4, 0xFF80FF20);
            Ui.center(g, "42", bx + 91, by - 7, 0xFF80FF20);
        }
        for (int i = 0; i < 9; i++) {
            g.fill(bx + i * 20 + 1, by + 9, bx + i * 20 + 20, by + 28, Ui.LINE);
            g.fill(bx + i * 20 + 2, by + 10, bx + i * 20 + 19, by + 27, 0xFF1C1914);
        }
    }

    /** Un inventaire se remplit de lingots ; avec l'option, ils se rangent en blocs. */
    static void blocks(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 5.0;
        int full = (int) Math.min(18, cycle * 9);
        boolean packed = Settings.get().autoBlocks && cycle > 2.6;
        for (int i = 0; i < 18; i++) {
            int sx = x + 58 + i % 6 * 30, sy = y + 12 + i / 6 * 30;
            boolean kept = i < 3;
            g.fill(sx, sy, sx + 28, sy + 28, packed && kept ? Ui.ORANGE : Ui.LINE);
            g.fill(sx + 1, sy + 1, sx + 27, sy + 27, 0xFF1C1914);
            if (packed) {
                if (kept) Ui.drawIcon(g, new String[]{"minecraft:iron_block", "minecraft:gold_block", "minecraft:diamond_block"}[i], sx + 6, sy + 6);
            } else if (i < full) Ui.drawIcon(g, new String[]{"minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond"}[i % 3], sx + 6, sy + 6);
        }
    }

    /** Le Quest Tree : les quêtes se cochent l'une après l'autre, ou une seule sans l'option. */
    static void saga(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 7.0;
        int done = Settings.get().sagaChain ? (int) Math.min(5, cycle) : cycle < 1 ? 0 : 1;
        for (int i = 0; i < 5; i++) {
            int bx = x + 26 + i * 55, by = y + 38;
            if (i < 4) g.fill(bx + 24, by + 11, bx + 55, by + 13, i < done ? Ui.ORANGE : Ui.LINE);
            boolean now = i == done && (Settings.get().sagaChain || i == 0);
            g.fill(bx, by, bx + 24, by + 24, i <= done && (i < done || now) ? Ui.ORANGE : Ui.LINE);
            g.fill(bx + 1, by + 1, bx + 23, by + 23, now ? Ui.ORANGE_DARK : 0xFF1C1914);
            if (i < done) line(g, bx + 6, by + 12, bx + 10, by + 16, 2, 0xFFB0D78C);
            if (i < done) line(g, bx + 10, by + 16, bx + 18, by + 7, 2, 0xFFB0D78C);
            if (i >= done) Ui.center(g, now ? "" + (i + 1) : "?", bx + 12, by + 8, now ? Ui.TEXT : Ui.MUTED);
        }
        if (!Settings.get().sagaChain && done == 1) Ui.center(g, "Claim rewards > Next chapter > Start quest", x + 148, y + 82, Ui.MUTED);
    }

    /** Un combat, avec l'annonce à la taille et à l'opacité choisies. */
    static void announce(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        scene(g, x + 30, y + 4, 236, 102, (int) (Math.sin(t * 3) * 8));
        int hit = (int) (Math.abs(Math.sin(t * 6)) * 8);
        fighter(g, x + 118 + hit, y + 98, 4, BACK);
        fighter(g, x + 184 + hit, y + 98, 4, FRONT);
        if (s.announceAlpha < 0.02) return;
        HudAlpha.begin(g, s.announceAlpha);
        FightAlert.banner(g, FightLogic.MONEY, x + 148, y + 8, (float) s.announceScale, t);
        HudAlpha.end(g);
    }

    /** Le chat : les annonces disparaissent dès qu'un type est caché. */
    static void ads(GuiGraphics g, int x, int y, double t, double since) {
        g.fill(x + 20, y + 8, x + 276, y + 102, 0xA0000000);
        String[] lines = {"Goku: Kamehameha!!!", "[ZenkaiSMP] CLANS", "[ZenkaiSMP] GEM SHOP", "Vegeta: GG"};
        boolean clean = !Settings.get().hiddenAds.isEmpty();
        int row = 0;
        for (int i = 0; i < lines.length; i++) {
            boolean ad = i == 1 || i == 2;
            if (ad && clean) continue;
            Ui.draw(g, lines[i], x + 30, y + 18 + row++ * 21, ad ? Ui.ORANGE : Ui.TEXT);
        }
    }

    /** Le chat et ses onglets : le deuxième ne garde que le clan et les messages privés. */
    static void tabs(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().chatTabs, second = on && since % 4.0 > 2.0;
        g.fill(x + 20, y + 24, x + 276, y + 102, 0xA0000000);
        String[] lines = {"Goku: Kamehameha!!!", "[CC] Gohan: hi clan!", "[ZenkaiSMP] KITS", "Trunks > You: 1v1?"};
        int row = 0;
        for (int i = 0; i < lines.length; i++) {
            if (second && i % 2 == 0) continue;
            Ui.draw(g, lines[i], x + 30, y + 31 + row++ * 17, i % 2 == 0 ? Ui.TEXT : Ui.VALUE);
        }
        if (!on) return;
        String[] names = {L.t("All", "Tout"), L.t("Clan and DMs", "Clan et MP")};
        for (int i = 0, left = x + 20; i < 2; i++) {
            int wide = Ui.width(names[i]) + 16;
            boolean lit = second == (i == 1);
            g.fill(left, y + 7, left + wide, y + 22, lit ? Ui.ORANGE : Ui.LINE);
            g.fill(left + 1, y + 8, left + wide - 1, y + 20, lit ? Ui.HOVER : Ui.INNER);
            Ui.center(g, names[i], left + wide / 2, y + 10, lit ? Ui.VALUE : Ui.LABEL);
            if (lit) pointer(g, left + wide / 2 + 6, y + 14);
            left += wide + 3;
        }
    }

    /** La zone de saisie : l'émote cliquée arrive dans le message, sinon on tape son code. */
    static void emotes(GuiGraphics g, int x, int y, double t, double since) {
        List<Emotes.Emote> list = Emotes.top(12);
        g.fill(x + 20, y + 74, x + 276, y + 92, 0xA0000000);
        String word = "GG ";
        Ui.draw(g, word, x + 28, y + 79, Ui.TEXT);
        int end = x + 30 + Ui.width(word);
        if (!Settings.get().emoteBar || list.isEmpty()) {
            Ui.draw(g, ":wilted_flower:".substring(0, (int) Math.min(15, since % 4.0 * 6)), end, y + 79, Ui.VALUE);
            return;
        }
        int lit = (int) (since / 1.2) % list.size();
        g.fill(x + 20, y + 40, x + 26 + list.size() * 20, y + 64, Ui.LINE);
        g.fill(x + 21, y + 41, x + 25 + list.size() * 20, y + 63, Ui.INNER);
        for (int i = 0; i < list.size(); i++) {
            int left = x + 23 + i * 20;
            if (i == lit) g.fill(left, y + 42, left + 20, y + 62, Ui.ORANGE_DARK);
            Ui.emote(g, list.get(i).glyph(), left + 5, y + 48);
        }
        Ui.emote(g, list.get(lit).glyph(), end, y + 79);
        pointer(g, x + 35 + lit * 20, y + 54);
    }

    private static double ease(double k) {
        return k * k * (3 - 2 * k);
    }

    // ------------------------------------------------------------------ petits dessins

    private static void fighter(GuiGraphics g, int cx, int feet, int size, String[] sprite) {
        int x = cx - sprite[0].length() * size / 2, y = feet - sprite.length * size;
        for (int row = 0; row < sprite.length; row++) {
            for (int col = 0; col < sprite[row].length(); col++) {
                int color = switch (sprite[row].charAt(col)) {
                    case 'K' -> 0xFF231F2E;
                    case 'S' -> 0xFFE8AC7C;
                    case 'E' -> 0xFF101010;
                    case 'O' -> 0xFFF07A14;
                    case 'B' -> 0xFF2850A0;
                    default -> 0;
                };
                if (color != 0) g.fill(x + col * size, y + row * size, x + (col + 1) * size, y + (row + 1) * size, color);
            }
        }
    }

    /** Ciel, montagne et sol ; sway décale le décor pour montrer le mouvement de caméra. */
    private static void scene(GuiGraphics g, int x, int y, int w, int h, int sway) {
        g.fillGradient(x, y, x + w, y + h * 2 / 3, 0xFF3C78C8, 0xFF9CC8F0);
        for (int i = 0; i < 40; i++) {
            int left = Math.max(x, x + w / 2 - sway / 3 - i), right = Math.min(x + w, x + w / 2 - sway / 3 + i);
            g.fill(left, y + h * 2 / 3 - 40 + i, right, y + h * 2 / 3 - 39 + i, 0xFF6A6478);
        }
        g.fill(x, y + h * 2 / 3, x + w, y + h, 0xFF5A9048);
        for (int i = 0; i < 6; i++) {
            int gx = x + Math.floorMod(i * 41 - sway, w - 8);
            g.fill(gx, y + h * 2 / 3 + 6 + (i % 3) * 8, gx + 8, y + h * 2 / 3 + 8 + (i % 3) * 8, 0xFF3E6C34);
        }
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt((double) r * r - dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private static void line(GuiGraphics g, int x1, int y1, int x2, int y2, int thick, int color) {
        int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
        for (int i = 0; i <= steps; i++) {
            int px = x1 + (x2 - x1) * i / steps, py = y1 + (y2 - y1) * i / steps;
            g.fill(px, py, px + thick, py + thick, color);
        }
    }

    private static void crosshair(GuiGraphics g, int x, int y) {
        g.fill(x - 4, y, x + 5, y + 1, 0xFFFFFFFF);
        g.fill(x, y - 4, x + 1, y + 5, 0xFFFFFFFF);
    }

    /** Touche de clavier, enfoncée ou non. */
    private static void keycap(GuiGraphics g, String label, int cx, int cy, boolean pressed) {
        int half = Math.min(32, Math.max(10, Ui.width(label) / 2 + 5)), drop = pressed ? 2 : 0;
        g.fill(cx - half, cy - 7, cx + half, cy + 11, 0xFF6A6460);
        g.fill(cx - half, cy - 9 + drop, cx + half, cy + 7 + drop, pressed ? Ui.ORANGE : 0xFFD8D4D0);
        Ui.center(g, label, cx, cy - 5 + drop, half * 2 - 4, pressed ? Ui.TEXT : 0xFF303030);
    }

    private static void mouse(GuiGraphics g, int x, int y, boolean right) {
        g.fill(x, y + 2, x + 24, y + 36, 0xFFD8D4D0);
        g.fill(x + 2, y, x + 22, y + 38, 0xFFD8D4D0);
        g.fill(x + 13, y + 2, x + 22, y + 16, right ? Ui.ORANGE : 0xFFB0ACA8);
        g.fill(x + 11, y, x + 13, y + 17, 0xFF6A6460);
        g.fill(x, y + 16, x + 24, y + 17, 0xFF6A6460);
    }

    private static void eye(GuiGraphics g, int x, int y) {
        disc(g, x, y, 8, Ui.ORANGE);
        disc(g, x, y, 5, 0xFFFFFFFF);
        disc(g, x, y, 2, 0xFF101010);
    }

    private static void portal(GuiGraphics g, int cx, int cy, double t) {
        for (int i = 0; i < 4; i++) {
            int r = 20 - i * 5 + (int) (Math.sin(t * 4 + i) * 2);
            disc(g, cx, cy, Math.max(2, r), i % 2 == 0 ? 0xFF6828B0 : 0xFFB060F0);
        }
    }

    private static void pointer(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 12; i++) g.fill(x, y + i, x + 1 + i * 2 / 3, y + i + 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 10, x + 6, y + 16, 0xFFFFFFFF);
    }

    private static void flag(GuiGraphics g, int which, int x, int y) {
        int w = 36, h = 24;
        switch (which) {
            case 0 -> {
                for (int i = 0; i < 8; i++) g.fill(x, y + i * 3, x + w, y + i * 3 + 3, i % 2 == 0 ? 0xFFC02030 : 0xFFFFFFFF);
                g.fill(x, y, x + 18, y + 12, 0xFF203878);
                for (int i = 0; i < 12; i++) g.fill(x + 2 + (i % 4) * 4, y + 2 + (i / 4) * 4, x + 3 + (i % 4) * 4, y + 3 + (i / 4) * 4, 0xFFFFFFFF);
            }
            case 1 -> {
                g.fill(x, y, x + 12, y + h, 0xFF1E46A0);
                g.fill(x + 12, y, x + 24, y + h, 0xFFFFFFFF);
                g.fill(x + 24, y, x + w, y + h, 0xFFD02838);
            }
            case 2 -> {
                g.fill(x, y, x + w, y + h, 0xFFC0182C);
                g.fill(x, y + 6, x + w, y + 18, 0xFFF8C020);
                g.fill(x + 8, y + 9, x + 13, y + 15, 0xFFB04020);
            }
            default -> {
                g.fill(x, y, x + w, y + h, 0xFF108838);
                for (int i = -9; i <= 9; i++) {
                    int half = 15 - Math.abs(i) * 15 / 10;
                    g.fill(x + 18 - half, y + 12 + i, x + 18 + half, y + 13 + i, 0xFFF8D020);
                }
                disc(g, x + 18, y + 12, 5, 0xFF182870);
                g.fill(x + 14, y + 11, x + 23, y + 12, 0xFFFFFFFF);
            }
        }
    }
}
