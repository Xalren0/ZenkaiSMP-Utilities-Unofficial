package fr.zenkaismputilities.camera;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.emote.EmoteMenu;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Photo mode settings. The scene stays sharp: no veil is drawn behind. */
public final class PhotoScreen extends Screen {
    private static final int W = 130, H = 236;
    private boolean looking, dressing;
    private ScenePanel scene;
    private long last = System.nanoTime();

    public PhotoScreen() {
        super(Ui.text(L.t("Photo mode")));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (!PhotoMode.panel()) return;
        scene = new ScenePanel(height, this::addRenderableWidget, this::act, this::rebuildWidgets);
        int x = width - W - 2, y = (height - H) / 2 + 22, w = W - 8;
        addRenderableWidget(new Ui.Slider(x, y, w, "FOV", PhotoMode.fov(), 10, 120,
                v -> PhotoMode.fov(v), Ui::whole));
        addRenderableWidget(new Ui.Slider(x, y + 18, w, L.t("Tilt"), PhotoMode.roll(), -45, 45,
                v -> PhotoMode.roll(v), v -> Math.round(v) + "°"));
        addRenderableWidget(new Ui.Slider(x, y + 36, w, L.t("Brightness"),
                minecraft.options.gamma().get(), 0, 1,
                v -> minecraft.options.gamma().set(v), Ui::percent));
        addRenderableWidget(new Ui.Btn(x, y + 54, w, L.t("Character"),
                PhotoMode.showPlayer() ? L.t("Shown") : L.t("Hidden"), () -> {
            PhotoMode.showPlayer(!PhotoMode.showPlayer());
            rebuildWidgets();
        }));
        addRenderableWidget(new Ui.Btn(x, y + 72, w, L.t("Move it (C)"), "", PhotoMode::play)
                .tip(L.t("The camera stays still and you control your character: walk, jump, attack, animations.")));
        addRenderableWidget(new Ui.Btn(x, y + 90, w, L.t("Aura stones"),
                Settings.get().effects.hideAuraRocks ? L.t("Hidden") : L.t("Shown"), () -> {
            Settings.get().effects.hideAuraRocks = !Settings.get().effects.hideAuraRocks;
            Settings.get().save();
            rebuildWidgets();
        }).tip(L.t("The small stones that your aura tears from the ground.")));
        addRenderableWidget(new Ui.Btn(x, y + 108, w, L.t("Preview outfit"), Preview.inWorld() ? L.t("Worn") : L.t("Off"), () -> {
            // Nothing is being previewed: something must be chosen first.
            if (!Preview.inWorld() && Preview.empty()) dress();
            else {
                Preview.inWorld(!Preview.inWorld());
                rebuildWidgets();
            }
        }).tip(L.t("Your character wears the outfit you tried on. Only you see it, until you leave this mode.")));
        addRenderableWidget(new Ui.Btn(x, y + 126, w, L.t("Choose the outfit"), "", this::dress));
        addRenderableWidget(new Ui.Btn(x, y + 150, w, L.t("Take photo"), "", () -> {
            PhotoMode.capture();
            rebuildWidgets();
        }));
        addRenderableWidget(new Ui.Btn(x, y + 168, w, L.t("Hide panel (H)"), "", this::togglePanel));
        addRenderableWidget(new Ui.Btn(x, y + 186, w, L.t("Quit"), "", this::onClose));
    }

    /** The emotes menu too. */
    private void act() {
        dressing = true;
        minecraft.setScreen(new EmoteMenu());
    }

    /** The wardrobe opens on top: photo mode waits behind. */
    private void dress() {
        dressing = true;
        minecraft.setScreen(new WardrobeScreen(null));
    }

    private void togglePanel() {
        PhotoMode.panel(!PhotoMode.panel());
        rebuildWidgets();
    }

    private boolean down(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= 0
                && InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key.getValue());
    }

    /** Movement with the player's own walking keys (WASD or ZQSD), jump and sneak. */
    private void fly() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1.0e9);
        last = now;
        double forward = (down(minecraft.options.keyUp) ? 1 : 0) - (down(minecraft.options.keyDown) ? 1 : 0);
        double right = (down(minecraft.options.keyRight) ? 1 : 0) - (down(minecraft.options.keyLeft) ? 1 : 0);
        double up = (down(minecraft.options.keyJump) ? 1 : 0) - (down(minecraft.options.keyShift) ? 1 : 0);
        if (forward == 0 && right == 0 && up == 0) return;
        double speed = (down(minecraft.options.keySprint) ? 10 : 3) * dt;
        double a = Math.toRadians(PhotoMode.yaw()), sin = Math.sin(a), cos = Math.cos(a);
        PhotoMode.move(new Vec3(-sin * forward - cos * right, up, cos * forward - sin * right).scale(speed));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (PhotoMode.panel()) super.render(g, mouseX, mouseY, partialTick);
        else renderBackground(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        HudEraser.inHud(false);
        fly();
        if (System.currentTimeMillis() < PhotoMode.flashUntil()) g.fill(0, 0, width, height, 0x60FFFFFF);
        if (!PhotoMode.panel()) return;
        // The "Photo" button rebuilds the panel after the capture.
        if (children().isEmpty()) rebuildWidgets();
        int x = width - W - 6, y = (height - H) / 2;
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, x + W / 2, y + 4, W - 8, L.t("Photo"));
        if (scene != null) scene.draw(g, mouseX, mouseY);
        Ui.center(g, L.t("Drag to look, move keys to fly"),
                width / 2, height - 22, Ui.TEXT);
        Ui.center(g, L.t("Wheel: FOV   F2: photo"), width / 2, height - 11, Ui.VALUE);
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.hurtTime > 0 || minecraft.player.isDeadOrDying()) {
            // Under attack: control is given back at once.
            onClose();
        } else if (scene != null && !isDragging() && scene.stale() && PhotoMode.panel()) rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (PhotoMode.panel() && scene != null && scene.clicked(mouseX, mouseY)) return true;
        looking = true;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        looking = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!looking) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        PhotoMode.turn(dx, dy);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        PhotoMode.fov(Math.max(10, Math.min(120, PhotoMode.fov() - scrollY * 3)));
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_H) {
            togglePanel();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_C) {
            PhotoMode.play();
            return true;
        }
        if (ModKeys.PHOTO.getKey().getValue() == keyCode) {
            onClose();
            return true;
        }
        // Space moves up: it must not press the selected button.
        if (keyCode == GLFW.GLFW_KEY_SPACE) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        // Closed to control the character: photo mode goes on without a panel.
        if (!PhotoMode.playing() && !dressing) PhotoMode.stop();
    }
}
