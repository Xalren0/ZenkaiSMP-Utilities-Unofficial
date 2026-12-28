package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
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

import java.util.ArrayList;
import java.util.List;

/** Mode photo : caméra détachée, interface masquée, et tout est remis en place à la sortie. */
public final class PhotoMode {
    private PhotoMode() {}

    /** Éloignement maximal du joueur : un mode photo, pas un outil d'exploration. */
    public static final double RANGE = 16;

    private static boolean active;
    static Vec3 pos;
    static float yaw, pitch;
    static double fov, roll;
    static boolean showPlayer = true, panel = true;
    static long flashUntil;
    private static int captureIn;
    /** Vrai pendant notre propre capture, et état du panneau à remettre après elle. */
    private static boolean own, wasPanel;
    /** Liens des photos, affichés au retour dans le jeu, quand on peut cliquer dessus. */
    private static final List<Component> LINKS = new ArrayList<>();

    /** Le joueur contrôle son personnage : écran fermé, caméra et interface laissées comme en mode photo. */
    private static boolean playing;
    private static long hintUntil;
    private static Level level;

    private static boolean oldHideGui;
    private static CameraType oldView;
    private static double oldGamma;

    public static boolean active() {
        return active;
    }

    static boolean playing() {
        return playing;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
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
        mc.setScreen(new PhotoScreen());
    }

    /** Depuis la garde-robe : le personnage porte la tenue essayée, à ton écran seulement. */
    static void startDressed() {
        Minecraft mc = Minecraft.getInstance();
        if (!active) {
            mc.setScreen(null);
            start();
            if (active) face(mc);
        } else mc.setScreen(new PhotoScreen());
        if (!active) return;
        Preview.inWorld(true);
        // Le bouton du panneau, déjà dessiné, doit dire que la tenue est portée.
        if (mc.screen != null) mc.screen.resize(mc, mc.screen.width, mc.screen.height);
    }

    /** Caméra devant le personnage, qui la regarde : en première personne, elle partait de ses yeux. S'arrête aux murs. */
    private static void face(Minecraft mc) {
        Vec3 eyes = mc.player.getEyePosition(), wanted = eyes.add(Vec3.directionFromRotation(0, mc.player.getYRot()).scale(3.6)).add(0, 0.2, 0);
        BlockHitResult wall = mc.level.clip(new ClipContext(eyes, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        pos = wall.getType() == HitResult.Type.MISS ? wanted : wall.getLocation().lerp(eyes, 0.15);
        yaw = mc.player.getYRot() + 180;
        pitch = 10;
    }

    /** Remet tout comme avant ; sans effet si le mode est déjà fermé. */
    public static void stop() {
        if (!active) return;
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

    /** Rend les commandes normales du jeu : marche, sauts, coups, techniques, animations. */
    static void play() {
        if (!active) return;
        playing = true;
        showPlayer(true);
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        hintUntil = System.currentTimeMillis() + 6000;
    }

    /** Retour au panneau : la caméra se déplace à nouveau, le personnage garde sa place. */
    static void backToPanel() {
        if (!active || !playing) return;
        playing = false;
        panel = true;
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new PhotoScreen());
    }

    /** Mort ou changement de monde pendant qu'on joue : tout est remis en place. */
    static void tick(Minecraft mc) {
        if (playing && (mc.player == null || mc.player.isDeadOrDying() || mc.level != level)) stop();
    }

    /** Échap ramène au panneau au lieu d'ouvrir le menu pause. */
    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        if (!playing || !(event.getNewScreen() instanceof PauseScreen)) return;
        playing = false;
        panel = true;
        event.setNewScreen(new PhotoScreen());
    }

    /** La caméra ne bouge pas, sauf si le personnage s'éloigne trop : elle le suit alors de loin. */
    private static void follow(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition(mc.getFrameTime()), offset = pos.subtract(eye);
        if (offset.length() > RANGE) {
            pos = CameraController.collide(mc.player, eye, eye.add(offset.normalize().scale(RANGE)));
        }
    }

    /** Rappel des touches. L'interface est cachée, notifications comprises : il est dessiné après l'image du jeu. */
    private static void hint(Minecraft mc) {
        if (!playing || mc.screen != null || System.currentTimeMillis() > hintUntil) return;
        // Même repère que l'interface du jeu.
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        view.translate(0, 0, 1000 - ForgeHooksClient.getGuiFarPlane());
        RenderSystem.applyModelViewMatrix();
        HudEraser.drawingOwn = true;
        GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        int w = 150, x = (g.guiWidth() - w) / 2;
        Ui.frame(g, x, 8, w, 32);
        Ui.center(g, L.t("%s: back to the camera", "%s : retour à la caméra")
                .formatted(ClientEvents.PHOTO.getTranslatedKeyMessage().getString()), x + w / 2, 15, w - 12, Ui.VALUE);
        Ui.center(g, L.t("F2: photo", "F2 : photo"), x + w / 2, 26, w - 12, Ui.TEXT);
        g.flush();
        HudEraser.drawingOwn = false;
        view.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    static void showPlayer(boolean show) {
        showPlayer = show;
        FreeLook.switchTo(show ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    /** La caméra reste à portée et ne traverse pas les murs. */
    static void move(Vec3 step) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 offset = pos.add(step).subtract(eye);
        if (offset.length() > RANGE) offset = offset.normalize().scale(RANGE);
        pos = CameraController.collide(mc.player, eye, eye.add(offset));
    }

    /** Photo sans le panneau : on le cache, puis on capture deux images plus tard. */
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
        // Même message que le jeu : le nom du fichier est cliquable et ouvre la photo.
        own = true;
        Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), message -> mc.execute(() -> {
            if (active) LINKS.add(message);
            else mc.gui.getChat().addMessage(message);
        }));
        own = false;
        flashUntil = System.currentTimeMillis() + 250;
        panel = wasPanel;
    }

    /** F2 en mode photo : la capture est refaite par nous, sans le panneau et avec son lien. */
    @SubscribeEvent
    public static void onScreenshot(ScreenshotEvent event) {
        if (active && !own) {
            event.setCanceled(true);
            event.setResultMessage(Ui.text(L.t("Taking a clean photo...", "Photo sans interface...")));
            capture();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void noHud(RenderGuiEvent.Pre event) {
        if (active) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void noNames(RenderNameTagEvent event) {
        // ZenkaiExtra dessine le grade, le pseudo et le titre à la place de ce nom : le refuser cache les trois.
        if (active || Settings.get().hideOwnName && event.getEntity() == Minecraft.getInstance().player) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (active && event.usedConfiguredFov()) event.setFOV(fov);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        if (active) event.setRoll((float) roll);
    }
}
