package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Maintenir la touche, viser une part, puis relâcher ou cliquer, au choix (Settings.wheelClick). Au centre : annuler.
 * La molette passe d'une roue à l'autre, roue des techniques comprise si elle a une touche. Dessin au choix : voir WheelSkin.
 * Sur le raccourci /home, pousser le curseur hors de la roue ouvre la liste des homes du joueur.
 */
public final class WheelScreen extends ZScreen {
    /** Roue fermée alors que sa touche est encore tenue : elle ne se rouvre qu'après un nouvel appui. */
    static boolean spent;

    /** Touche tenue : celle de la roue, ou celle des techniques si le joueur vient de là avec la molette. */
    private final KeyMapping key;
    private long opened = System.nanoTime();
    /** Roue affichée, à partir de 0. */
    private int page;
    /** Dernier appui sur "-" en attente de confirmation. */
    private long removeAsked;
    private String message = "";
    private static final int SLOTS = Settings.MAX_SHORTCUTS;
    private final int style = Settings.get().wheelStyle;

    /** Part visée, vide ou non ; -1 au centre. */
    private int hovered = -1;
    /** Avancée du survol de chaque part, de 0 à 1. */
    private final float[] lit = new float[SLOTS];
    private long lastFrame = System.nanoTime();
    private boolean started;
    private boolean done;

    /** Hauteur d'un home dans la liste. */
    private static final int ROW = 15;
    /** Liste des homes ouverte, home visé (-1 : aucun), premier affiché, et sa zone à l'écran. */
    private boolean homesOpen;
    private int home = -1, homeScroll, homeX, homeY, homeW, homeRows, homeColumns = 1;
    private long homesAt;

    public WheelScreen(KeyMapping key, int page) {
        super(L.t("Wheel", "Roue"));
        this.key = key;
        this.page = page;
    }

    private List<Settings.Shortcut> list() {
        List<List<Settings.Shortcut>> wheels = Settings.get().wheels;
        page = Math.max(0, Math.min(page, wheels.size() - 1));
        return wheels.get(page);
    }

    private boolean isWheelKey(int button) {
        InputConstants.Key held = key.getKey();
        return held.getType() == InputConstants.Type.MOUSE && held.getValue() == button;
    }

    @Override
    protected void init() {
        // Aussi appelé quand la fenêtre change de taille.
        if (started) return;
        started = true;
        WheelLook.sound();
        WheelLook.blur();
        if (Settings.get().wheelHomes && Homes.list().isEmpty()) Homes.refresh();
    }

    @Override
    public void removed() {
        WheelLook.sharp();
        spent = ClientEvents.held(ClientEvents.WHEEL);
        super.removed();
    }

    private void show(int wheel) {
        page = wheel;
        hovered = -1;
        homesOpen = false;
        home = -1;
        removeAsked = 0;
        message = "";
        opened = System.nanoTime();
        WheelLook.sound();
    }

    private void add() {
        Settings s = Settings.get();
        if (s.addWheel()) {
            show(s.wheels.size() - 1);
            s.save();
        } else {
            message = L.t("%s wheels maximum", "%s roues maximum").formatted(Settings.MAX_WHEELS);
        }
    }

    /** Une roue qui contient des raccourcis demande un second appui. */
    private void remove() {
        Settings s = Settings.get();
        if (s.wheels.size() <= 1) {
            message = L.t("Last wheel: it stays", "Dernière roue : elle reste");
        } else if (!list().isEmpty() && System.nanoTime() - removeAsked > 3_000_000_000L) {
            removeAsked = System.nanoTime();
            message = L.t("Press again to delete this wheel", "Appuie encore pour supprimer cette roue");
        } else if (s.removeWheel(page)) {
            show(Math.min(page, s.wheels.size() - 1));
            s.save();
        }
    }

    /** Tant que la touche n'a pas été changée, "+" et "-" du clavier marchent aussi, quel qu'il soit. */
    private static boolean pressed(KeyMapping mapping, int keyCode, int scanCode, String... characters) {
        if (mapping.matches(keyCode, scanCode)) return true;
        if (!mapping.isDefault()) return false;
        String name = GLFW.glfwGetKeyName(keyCode, scanCode);
        for (String c : characters) if (c.equals(name)) return true;
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (pressed(ClientEvents.WHEEL_ADD, keyCode, scanCode, "+", "=")) {
            add();
            return true;
        }
        if (pressed(ClientEvents.WHEEL_REMOVE, keyCode, scanCode, "-")) {
            remove();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Taille d'une unité à l'écran : celle du serveur, sans sortir de l'écran avec ses textes. */
    private double unit() {
        double server = Math.max(1, Math.min(width / 320.0, height / 240.0)) * 2 / 3;
        // La classique a toujours eu une taille fixe, celle du réglage.
        if (style == WheelSkin.CLASSIC) server = 1;
        return Math.min(server * Settings.get().wheelRadius / 90, (height / 2.0 - 54) / (WheelSkin.outer(style) + 4));
    }

    private void update(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0, far = Math.sqrt(dx * dx + dy * dy) / unit();
        if (homesOpen) {
            boolean inside = mouseX >= homeX - 6 && mouseX < homeX + homeW + 6;
            if (inside || far > WheelSkin.outer(style)) {
                int row = (int) Math.floor((mouseY - homeY) / ROW), column = Math.max(0, Math.min(homeColumns - 1, (int) (mouseX - homeX) * homeColumns / homeW));
                int aimed = homeScroll + column * homeRows + row;
                home = inside && row >= 0 && row < homeRows && aimed < Homes.list().size() ? aimed : -1;
                return;
            }
            homesOpen = false;
            home = -1;
        }
        int slots = WheelSkin.slots(style, list().size());
        hovered = far < WheelSkin.inner(style) ? -1
                : Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(dy, dx)) + 90) * slots / 360), slots);
        if (hasHomes(hovered) && far > WheelSkin.outer(style) + 3) openHomes(dx >= 0, mouseY);
    }

    private boolean hasHomes(int slot) {
        return Settings.get().wheelHomes && slot >= 0 && slot < list().size()
                && HomeLogic.isHome(list().get(slot).command) && !Homes.list().isEmpty();
    }

    /** À côté de la roue, du côté du curseur, avec un home déjà en face de lui. */
    private void openHomes(boolean right, double mouseY) {
        List<String> names = Homes.list();
        homeRows = Math.min(names.size(), Math.max(1, (height - 40) / ROW));
        homeW = 76;
        for (String name : names) homeW = Math.max(homeW, Math.min(150, Ui.width(name) + 22));
        // Trop de homes pour la hauteur : une colonne de plus tant que la place le permet, puis la molette.
        int room = width - width / 2 - (int) ((WheelSkin.outer(style) + 12) * unit()) - 6;
        homeColumns = Math.max(1, Math.min((names.size() + homeRows - 1) / homeRows, room / homeW));
        homeW *= homeColumns;
        int edge = (int) ((WheelSkin.outer(style) + 12) * unit());
        homeX = right ? Math.min(width - homeW - 6, width / 2 + edge) : Math.max(6, width / 2 - edge - homeW);
        homeY = Math.max(22, Math.min(height - 12 - homeRows * ROW, (int) mouseY - homeRows * ROW / 2));
        homeScroll = 0;
        homesOpen = true;
        homesAt = System.nanoTime();
        WheelLook.sound();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = -(int) Math.signum(scrollY), hidden = homesOpen ? Homes.list().size() - homeRows * homeColumns : 0;
        // Une liste de homes trop longue défile d'abord.
        if (hidden > 0) homeScroll = Math.max(0, Math.min(homeScroll + step, hidden));
        else if (step != 0 && !done) scroll(step);
        return true;
    }

    /** Roues de raccourcis, puis celle des techniques, puis de nouveau la première. */
    private void scroll(int step) {
        int count = Settings.get().wheels.size(), next = page + step;
        if (next >= 0 && next < count) show(next);
        else if (SpellWheel.available()) {
            done = true;
            onClose();
            SpellWheel.take(key);
        } else if (count > 1) show(Math.floorMod(next, count));
    }

    private void choose() {
        if (done) return;
        done = true;
        List<Settings.Shortcut> list = list();
        String command = hovered >= 0 && hovered < list.size() ? list.get(hovered).command.trim() : "";
        List<String> homes = Homes.list();
        if (homesOpen && home >= 0 && home < homes.size()) command = "/home " + homes.get(home);
        if (!command.isEmpty()) WheelLook.click();
        onClose();
        if (command.startsWith("/")) command = command.substring(1);
        if (!command.isEmpty() && minecraft.player != null) minecraft.player.connection.sendCommand(command);
    }

    @Override
    public void tick() {
        // Alt+Tab avec la roue sur Alt : on la ferme sans rien envoyer, le joueur est parti sur une autre fenêtre.
        if (!minecraft.isWindowActive()) {
            done = true;
            onClose();
            FarmFocus.left(minecraft);
            return;
        }
        // Le personnage continue d'avancer pendant que la roue est ouverte.
        long window = minecraft.getWindow().getWindow();
        KeyMapping[] moves = {minecraft.options.keyUp, minecraft.options.keyDown, minecraft.options.keyLeft,
                minecraft.options.keyRight, minecraft.options.keyJump, minecraft.options.keyShift,
                minecraft.options.keySprint};
        for (KeyMapping move : moves) {
            InputConstants.Key key = move.getKey();
            if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= 0) {
                move.setDown(InputConstants.isKeyDown(window, key.getValue()));
            }
        }
        if (done || ClientEvents.held(key)) return;
        if (Settings.get().wheelClick) {
            done = true;
            onClose();
        } else choose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ClientEvents.WHEEL_ADD.matchesMouse(button)) add();
        else if (ClientEvents.WHEEL_REMOVE.matchesMouse(button)) remove();
        else if (isWheelKey(button)) return true;
        else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (KiShot.fromWheel(key, opened)) {
                done = true;
                open(null);
            } else turn(1);
        }
        else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            boolean click = Settings.get().wheelClick, back = Settings.get().wheelLeftBack && !click;
            SpellWheel.muteClick();
            update(mouseX, mouseY);
            // Sur une roue vide, cliquer une part la remplit ; au centre, on revient.
            if (list().isEmpty() && (!back || hovered >= 0)) {
                done = true;
                WheelEditor.page = page;
                open(new WheelEditor());
            } else if (back) turn(-1);
            // Une part sans raccourci ne ferme pas la roue, le centre oui.
            else if (click && (homesOpen ? home >= 0 : hovered < list().size())) choose();
        }
        return true;
    }

    private void turn(int step) {
        int count = Settings.get().wheels.size();
        if (count > 1) show(Math.floorMod(page + step, count));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Settings s = Settings.get();
        List<Settings.Shortcut> list = list();
        update(mouseX, mouseY);
        long now = System.nanoTime();
        double t = s.wheelAnimation ? Math.min(1, (now - opened) / 1.4e8) : 1;
        float open = (float) (1 - (1 - t) * (1 - t) * (1 - t));
        float step = s.wheelAnimation ? (float) Math.min(1, (now - lastFrame) / 1.0e9 * 14) : 1;
        lastFrame = now;
        for (int i = 0; i < SLOTS; i++) lit[i] += ((i < list.size() && i == hovered ? 1 : 0) - lit[i]) * step;

        double unit = unit();
        int outer = WheelSkin.outer(style);
        HudAlpha.begin(g, s.wheelAllOpacity);
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale((float) unit, (float) unit, 1f);
        WheelSkin.draw(g, style, list, lit, open, s.wheelOpacity / 0.6, true);
        for (int i = 0; i < list.size() && i < SLOTS; i++) if (hasHomes(i)) arrow(g, i, outer + 5 + 3 * lit[i]);
        g.pose().popPose();
        if (homesOpen) homes(g);

        int cx = width / 2, below = (int) (height / 2.0 + (outer + 4) * unit) + 6;
        List<String> homes = Homes.list();
        String aimed = homesOpen && home >= 0 && home < homes.size() ? "/home " + homes.get(home)
                : hovered >= 0 && hovered < list.size() ? list.get(hovered).command : L.t("Cancel", "Annuler");
        if (style == WheelSkin.CLASSIC) {
            // Comme à l'origine : la commande s'écrit au centre.
            Ui.center(g, aimed, cx, height / 2 - 4, (int) (46 * unit), Ui.VALUE);
            below -= 11;
        } else Ui.center(g, aimed, cx, below, Ui.VALUE);
        Ui.center(g, L.t("Wheel %s", "Roue %s").formatted(page + 1) + " / " + s.wheels.size(), cx, below + 11, Ui.VALUE);
        String hint = !message.isEmpty() ? message : list.isEmpty()
                ? L.t("Empty: left click a slot to fill it", "Vide : clic gauche sur une part pour la remplir")
                : !homesOpen && hasHomes(hovered) ? L.t("Push the cursor further out: your homes", "Pousse le curseur vers l'extérieur : tes homes")
                : s.wheelClick ? L.t("Left click: use. Scroll: change wheel.", "Clic gauche : utiliser. Molette : changer de roue.")
                : L.t("Release: use. Scroll: change wheel.", "Relâche : utiliser. Molette : changer de roue.");
        Ui.center(g, hint, cx, below + 22, Ui.TEXT);
        Ui.center(g, L.t("%s: add", "%s : ajouter").formatted(ClientEvents.WHEEL_ADD.getTranslatedKeyMessage().getString())
                + "   " + L.t("%s: delete", "%s : supprimer")
                .formatted(ClientEvents.WHEEL_REMOVE.getTranslatedKeyMessage().getString()), cx, below + 33, Ui.LABEL);
        HudAlpha.end(g);
    }

    /** Petite flèche au bord de la part /home : il y a une liste plus loin. */
    private void arrow(GuiGraphics g, int slot, float far) {
        double angle = slot * 2 * Math.PI / WheelSkin.slots(style, list().size());
        g.pose().pushPose();
        g.pose().rotateAround(new Quaternionf().rotationZ((float) angle), 0, 0, 0);
        g.pose().translate(0, -far, 0);
        for (int i = 0; i < 4; i++) g.fill(-i - 1, i - 4, i + 1, i - 3, 0xFFFFFFFF);
        g.pose().popPose();
    }

    private void homes(GuiGraphics g) {
        List<String> names = Homes.list();
        double t = Settings.get().wheelAnimation ? Math.min(1, (System.nanoTime() - homesAt) / 1.2e8) : 1;
        int bright = WheelSkin.bright(Math.PI / 2), h = homeRows * ROW, shown = (int) Math.ceil(h * t);
        g.pose().pushPose();
        // Devant le personnage et les icônes si la fenêtre est étroite.
        g.pose().translate(0, 0, 400);
        g.fill(homeX - 1, homeY - 16, homeX + homeW + 1, homeY + shown + 1, 0xE0101014);
        g.fill(homeX - 1, homeY - 2, homeX + homeW + 1, homeY - 1, 0xFF000000 | bright);
        Ui.center(g, L.t("My homes", "Mes homes"), homeX + homeW / 2, homeY - 13, Ui.VALUE);
        int cell = homeW / homeColumns;
        for (int i = 0; i < homeRows * homeColumns && i + homeScroll < names.size(); i++) {
            if ((i % homeRows + 1) * ROW > shown) continue;
            int x = homeX + i / homeRows * cell, y = homeY + i % homeRows * ROW;
            boolean aimed = i + homeScroll == home;
            if (aimed) g.fill(x, y, x + cell, y + ROW - 1, 0xE0000000 | bright);
            else g.fill(x, y, x + 2, y + ROW - 1, 0xFF000000 | bright);
            Ui.center(g, names.get(i + homeScroll), x + cell / 2, y + 3, cell - 14, aimed ? Ui.TEXT : Ui.LABEL);
        }
        Ui.scrollbar(g, homeX + homeW - 3, homeY, h, homeScroll * ROW, (names.size() - homeRows * homeColumns) * ROW);
        g.pose().popPose();
    }
}
