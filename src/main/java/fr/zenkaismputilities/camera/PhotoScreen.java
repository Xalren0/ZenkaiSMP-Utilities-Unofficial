package fr.zenkaismputilities.camera;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.emote.EmoteMenu;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Photo mode settings. The scene stays sharp: no veil is drawn behind. */
public final class PhotoScreen extends Screen {
    private boolean looking, waiting;
    private PhotoPanel settings;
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
        settings = new PhotoPanel(height, this::addRenderableWidget, new PhotoPanel.Actions() {
            @Override
            public void rebuild() {
                rebuildWidgets();
            }

            @Override
            public void emotes() {
                cover(new EmoteMenu());
            }

            @Override
            public void dress() {
                cover(new WardrobeScreen(null));
            }
        });
        int y = height - PhotoCell.Shutter.SIZE - 6, side = Math.min(96, width / 2 - 30);
        addRenderableWidget(new PhotoCell.Shutter(width / 2, y, L.t("Take photo"), () -> {
            PhotoMode.capture();
            rebuildWidgets();
        }));
        addRenderableWidget(new Ui.Btn(width / 2 - 22 - side, y + 8, side, L.t("Move it (C)"), "", PhotoMode::play)
                .tip(L.t("The camera stays still and you control your character: walk, jump, attack, animations.")));
        addRenderableWidget(new Ui.Btn(width / 2 + 22, y + 8, side, L.t("Hide panel (H)"), "", this::togglePanel));
        addRenderableWidget(new Ui.Btn(width - 64, 4, 60, L.t("Quit"), "", this::onClose));
    }

    /** Another menu opens on top: photo mode waits behind. */
    private void cover(Screen menu) {
        waiting = true;
        minecraft.setScreen(menu);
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
        if (PhotoMode.lines() && !PhotoMode.capturing()) lines(g);
        if (!PhotoMode.panel()) return;
        // The "Photo" button rebuilds the panel after the capture.
        if (children().isEmpty()) rebuildWidgets();
        if (settings != null) settings.draw(g);
        Ui.center(g, L.t("Drag to look, move keys to fly"), width / 2, 6, width - 140, Ui.TEXT);
        Ui.center(g, L.t("Wheel: FOV   F2: photo"), width / 2, 17, width - 140, Ui.VALUE);
    }

    private void lines(GuiGraphics g) {
        for (int i = 1; i < 3; i++) {
            g.fill(width * i / 3, 0, width * i / 3 + 1, height, 0x60FFFFFF);
            g.fill(0, height * i / 3, width, height * i / 3 + 1, 0x60FFFFFF);
        }
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.hurtTime > 0 || minecraft.player.isDeadOrDying()) {
            // Under attack: control is given back at once.
            onClose();
        } else if (settings != null && !isDragging() && settings.stale() && PhotoMode.panel()) rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (PhotoMode.panel() && settings != null && settings.covers(mouseX, mouseY)) return true;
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
        if (PhotoMode.panel() && settings != null && settings.covers(mouseX, mouseY)) {
            if (settings.scrolled(scrollY)) rebuildWidgets();
            return true;
        }
        PhotoMode.fov(Math.max(10, Math.min(120, PhotoMode.fov() - scrollY * 3)));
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
        if (!PhotoMode.playing() && !waiting) PhotoMode.stop();
    }
}
