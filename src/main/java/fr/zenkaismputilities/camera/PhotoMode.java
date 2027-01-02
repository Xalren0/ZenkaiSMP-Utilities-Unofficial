package fr.zenkaismputilities.camera;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Preview;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ScreenshotEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Photo mode: detached camera, hidden interface, everything restored on exit. */
public final class PhotoMode {
    private PhotoMode() {}

    /** Maximum distance from the player: this is a photo mode, not an exploration tool. */
    public static final double RANGE = 16;

    private static boolean active;
    private static Vec3 pos;
    private static float yaw, pitch;
    private static double fov, roll;
    private static boolean showPlayer = true, panel = true;
    /** Thirds of the picture drawn over it, kept from one photo to the next. */
    private static boolean lines;
    private static long flashUntil;
    private static int captureIn;
    /** True during our own capture, and state of the panel to restore after it. */
    private static boolean own, wasPanel;
    /** Links to the photos, shown on returning to the game, once they can be clicked. */
    private static final List<Component> LINKS = new ArrayList<>();

    /** The player controls the character: screen closed, camera and interface left as in photo mode. */
    private static boolean playing;
    private static long hintUntil;
    private static Level level;

    private static boolean oldHideGui;
    private static CameraType oldView;
    private static double oldGamma;

    public static boolean active() {
        return active;
    }

    public static boolean playing() {
        return playing;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    static Vec3 pos() {
        return pos;
    }

    /** Mouse move, in pixels of the interface. */
    static void turn(double dx, double dy) {
        yaw += (float) (dx * 0.35);
        pitch = Math.max(-90f, Math.min(90f, pitch + (float) (dy * 0.35)));
    }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (active || mc.player == null || mc.screen != null) return;
        FreeLook.stop();
        Camera camera = mc.gameRenderer.getMainCamera();
        pos = camera.getPosition();
        yaw = camera.getYRot();
        pitch = camera.getXRot();
        oldHideGui = mc.options.hideGui;
        oldView = mc.options.getCameraType();
        oldGamma = mc.options.gamma().get();
        fov = mc.options.fov().get();
        roll = 0;
        showPlayer = true;
        panel = true;
        captureIn = 0;
        active = true;
        Preview.inWorld(false);
        playing = false;
        level = mc.level;
        mc.options.hideGui = true;
        mc.getToasts().clear();
        FreeLook.switchTo(CameraType.THIRD_PERSON_BACK);
        // From the eyes, the picture would be a nose: the camera goes in front.
        if (oldView.isFirstPerson()) face(mc, 0, 3.6);
        mc.setScreen(new PhotoScreen());
    }

    /** From the wardrobe: the character wears the previewed outfit, on your screen only. */
    public static void startDressed() {
        Minecraft mc = Minecraft.getInstance();
        if (!active) {
            mc.setScreen(null);
            start();
            if (active) face(mc, 0, 3.6);
        } else mc.setScreen(new PhotoScreen());
        if (!active) return;
        Preview.inWorld(true);
        // The panel button, already drawn, must say that the outfit is worn.
        if (mc.screen != null) mc.screen.resize(mc, mc.screen.width, mc.screen.height);
    }

    /** For an attack launched from the game: seen from the side, far enough for its ki. */
    public static void startAside() {
        start();
        if (active) face(Minecraft.getInstance(), 65, 7);
    }

    /** The camera goes around the character; 0 is in front of it. */
    static void view(double aside, double far) {
        if (Minecraft.getInstance().player != null) face(Minecraft.getInstance(), (float) aside, far);
    }

    /** Camera of the start, without a zoom or a tilt. */
    static void again() {
        fov = Minecraft.getInstance().options.fov().get();
        roll = 0;
        Minecraft.getInstance().options.gamma().set(oldGamma);
        view(0, 3.6);
    }

    /** Camera in front of the character, facing it: from first person it used to start in the eyes. Stops at walls. */
    private static void face(Minecraft mc, float aside, double far) {
        Vec3 eyes = mc.player.getEyePosition(), wanted = eyes.add(Vec3.directionFromRotation(0,
                mc.player.getYRot() + aside).scale(far)).add(0, 0.2, 0);
        BlockHitResult wall = mc.level.clip(new ClipContext(eyes, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        pos = wall.getType() == HitResult.Type.MISS ? wanted : wall.getLocation().lerp(eyes, 0.15);
        yaw = mc.player.getYRot() + aside + 180;
        pitch = 10;
    }

    /** Restores everything; does nothing when the mode is already closed. */
    public static void stop() {
        if (!active) return;
        PhotoScene.reset();
        active = false;
        Preview.inWorld(false);
        playing = false;
        level = null;
        captureIn = 0;
        Minecraft mc = Minecraft.getInstance();
        mc.options.hideGui = oldHideGui;
        mc.options.gamma().set(oldGamma);
        FreeLook.switchTo(oldView);
        LINKS.forEach(mc.gui.getChat()::addMessage);
        LINKS.clear();
    }

    /** Gives back the normal game controls: walking, jumping, hits, techniques, animations. */
    public static void play() {
        if (!active) return;
        playing = true;
        // The character moves again: so does the rest.
        PhotoScene.freeze(false);
        showPlayer(true);
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        hintUntil = System.currentTimeMillis() + 6000;
    }

    /** Back to the panel: the camera moves again, the character stays where it is. */
    public static void backToPanel() {
        if (!active || !playing) return;
        playing = false;
        panel = true;
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new PhotoScreen());
    }

    /** Death or world change while playing: everything is restored. */
    public static void tick(Minecraft mc) {
        if (playing && (mc.player == null || mc.player.isDeadOrDying() || mc.level != level)) stop();
        if (active) PhotoScene.tick();
    }

    /** Escape goes back to the panel instead of opening the pause menu. */
    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        if (!playing || !(event.getNewScreen() instanceof PauseScreen)) return;
        playing = false;
        panel = true;
        event.setNewScreen(new PhotoScreen());
    }

    /** The camera stays still unless the character gets too far: it then follows from a distance. */
    private static void follow(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition(mc.getFrameTime()), offset = pos.subtract(eye);
        if (offset.length() > RANGE) {
            pos = CameraController.collide(mc.player, eye, eye.add(offset.normalize().scale(RANGE)));
        }
    }

    /** Key reminder. The interface is hidden, notifications included, so it is drawn after the game frame. */
    private static void hint(Minecraft mc) {
        if (!playing || mc.screen != null || System.currentTimeMillis() > hintUntil) return;
        // Same coordinate space as the game interface.
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        view.translate(0, 0, 1000 - ForgeHooksClient.getGuiFarPlane());
        RenderSystem.applyModelViewMatrix();
        boolean ours = HudEraser.beginOwn();
        GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        int w = 150, x = (g.guiWidth() - w) / 2;
        Ui.frame(g, x, 8, w, 32);
        Ui.center(g, L.t("%s: back to the camera")
                .formatted(ModKeys.PHOTO.getTranslatedKeyMessage().getString()), x + w / 2, 15, w - 12, Ui.VALUE);
        Ui.center(g, L.t("F2: photo"), x + w / 2, 26, w - 12, Ui.TEXT);
        g.flush();
        HudEraser.endOwn(ours);
        view.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    static void showPlayer(boolean show) {
        showPlayer = show;
        FreeLook.switchTo(show ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    /** The camera stays in range and does not go through walls. */
    static void move(Vec3 step) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 offset = pos.add(step).subtract(eye);
        if (offset.length() > RANGE) offset = offset.normalize().scale(RANGE);
        pos = CameraController.collide(mc.player, eye, eye.add(offset));
    }

    /** Photo without the panel: hide it, then capture two frames later. */
    static void capture() {
        if (captureIn > 0) return;
        wasPanel = panel;
        Minecraft.getInstance().getToasts().clear();
        panel = false;
        captureIn = 2;
    }

    @SubscribeEvent
    public static void onFrameEnd(TickEvent.RenderTickEvent event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (playing && mc.player != null) follow(mc);
            return;
        }
        if (captureIn == 0) hint(mc);
        if (captureIn == 0 || --captureIn > 0) return;
        // Same message as the game: the file name is clickable and opens the photo.
        own = true;
        Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), message -> mc.execute(() -> {
            if (active) LINKS.add(message);
            else mc.gui.getChat().addMessage(message);
        }));
        own = false;
        flashUntil = System.currentTimeMillis() + 250;
        panel = wasPanel;
    }

    /** F2 in photo mode: we redo the capture ourselves, without the panel and with its link. */
    @SubscribeEvent
    public static void onScreenshot(ScreenshotEvent event) {
        if (active && !own) {
            event.setCanceled(true);
            event.setResultMessage(Ui.text(L.t("Taking a clean photo...")));
            capture();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void noHud(RenderGuiEvent.Pre event) {
        if (active || ConfigScreen.covers()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void noNames(RenderNameTagEvent event) {
        // ZenkaiExtra draws the rank, name and title in place of this name: denying it hides all three.
        if (active || Settings.get().hud.hideOwnName && event.getEntity() == Minecraft.getInstance().player)
            event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (active && event.usedConfiguredFov()) event.setFOV(fov);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        if (active) event.setRoll((float) roll);
    }

    static double fov() {
        return fov;
    }

    static void fov(double value) {
        fov = value;
    }

    static double roll() {
        return roll;
    }

    static void roll(double value) {
        roll = value;
    }

    static boolean showPlayer() {
        return showPlayer;
    }

    static boolean panel() {
        return panel;
    }

    static void panel(boolean value) {
        panel = value;
    }

    static boolean lines() {
        return lines;
    }

    static void lines(boolean shown) {
        lines = shown;
    }

    /** The next frame is the photo. */
    static boolean capturing() {
        return captureIn > 0;
    }

    static long flashUntil() {
        return flashUntil;
    }
}
