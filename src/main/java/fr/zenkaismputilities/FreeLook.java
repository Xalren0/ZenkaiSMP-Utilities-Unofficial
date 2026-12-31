package fr.zenkaismputilities;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Vue libre : la souris tourne autour du personnage sans le faire tourner. */
public final class FreeLook {
    private FreeLook() {}

    private static boolean active;
    private static float yaw, pitch;
    private static double distance;
    private static CameraType before;
    /** Tête tournée par le joueur, en plus de son regard. Visible seulement sur ce PC. */
    private static float headYaw, headPitch;
    private static int posing;
    private static float oldYaw, oldYawO, oldPitch, oldPitchO;

    public static boolean active() {
        return active;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    public static double distance() {
        return distance;
    }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.get().cameraModule && !Settings.get().gameFreeView || active || mc.player == null || mc.screen != null
                || mc.getCameraEntity() != mc.player) return;
        before = mc.options.getCameraType();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        distance = Math.min(Settings.get().profile().distance, 6.0);
        headYaw = headPitch = 0;
        active = true;
        switchTo(CameraType.THIRD_PERSON_BACK);
    }

    public static void stop() {
        if (!active) return;
        active = false;
        switchTo(before);
    }

    /** Change de vue tout de suite, comme le fait le jeu avec F5. */
    public static void switchTo(CameraType type) {
        Minecraft mc = Minecraft.getInstance();
        ViewLock.choose(type);
        mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
        mc.levelRenderer.needsUpdate();
    }

    /** F5 : uniquement première personne et notre caméra. */
    public static void cycle() {
        Minecraft mc = Minecraft.getInstance();
        if (active) stop();
        switchTo(mc.options.getCameraType().isFirstPerson()
                ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    public static void zoom(double steps) {
        distance = Settings.get().zoomed(distance, steps);
    }

    /** Mouvement de souris : vrai si la vue libre le garde pour elle. */
    public static boolean capture(Entity entity, double dx, double dy) {
        if (!active || entity != Minecraft.getInstance().player) return false;
        if (ClientEvents.held(ClientEvents.ZOOM)) {
            turnHead((Player) entity, (float) dx * 0.15f, (float) dy * 0.15f);
            return true;
        }
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
        return true;
    }

    /** Écart avec le corps limité comme dans le jeu, pour que le cou reste crédible. */
    private static float yawRoom(Player player, float wanted) {
        float base = Mth.wrapDegrees(player.yHeadRot - player.yBodyRot);
        return Mth.clamp(wanted, -75f - base, 75f - base);
    }

    private static float pitchRoom(Player player, float wanted) {
        return Mth.clamp(wanted, -90f - player.getXRot(), 90f - player.getXRot());
    }

    private static void turnHead(Player player, float dx, float dy) {
        headYaw = yawRoom(player, headYaw + dx);
        headPitch = pitchRoom(player, headPitch + dy);
    }

    /** Juste avant le dessin du personnage. Son vrai regard, connu du serveur, ne change pas. */
    public static void poseHead(Entity entity) {
        if (!active || entity != Minecraft.getInstance().player || posing++ > 0) return;
        Player player = (Player) entity;
        oldYaw = player.yHeadRot;
        oldYawO = player.yHeadRotO;
        oldPitch = player.getXRot();
        oldPitchO = player.xRotO;
        float turn = yawRoom(player, headYaw), tilt = pitchRoom(player, headPitch);
        player.yHeadRot += turn;
        player.yHeadRotO += turn;
        player.setXRot(oldPitch + tilt);
        player.xRotO += tilt;
    }

    public static void restoreHead(Entity entity) {
        if (posing == 0 || entity != Minecraft.getInstance().player || --posing > 0) return;
        Player player = (Player) entity;
        player.yHeadRot = oldYaw;
        player.yHeadRotO = oldYawO;
        player.setXRot(oldPitch);
        player.xRotO = oldPitchO;
    }
}
