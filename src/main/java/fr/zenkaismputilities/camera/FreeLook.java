package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Free look: the mouse orbits the character without turning it. */
public final class FreeLook {
    private FreeLook() {}

    private static boolean active;
    private static float yaw, pitch;
    private static double distance;
    private static CameraType before;
    /** Head turned by the player, on top of where they look. Only visible on this PC. */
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
        if (!Settings.get().camera.cameraModule && !Settings.get().camera.gameFreeView || active || mc.player == null || mc.screen != null
                || mc.getCameraEntity() != mc.player) return;
        before = mc.options.getCameraType();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        distance = Math.min(Settings.get().camera.profile().distance, 6.0);
        headYaw = headPitch = 0;
        active = true;
        switchTo(CameraType.THIRD_PERSON_BACK);
    }

    public static void stop() {
        if (!active) return;
        active = false;
        switchTo(before);
    }

    /** Switches view immediately, like the game does with F5. */
    public static void switchTo(CameraType type) {
        Minecraft mc = Minecraft.getInstance();
        ViewLock.choose(type);
        mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
        mc.levelRenderer.needsUpdate();
    }

    /** F5: first person and our camera only. */
    public static void cycle() {
        Minecraft mc = Minecraft.getInstance();
        if (active) stop();
        switchTo(mc.options.getCameraType().isFirstPerson()
                ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    public static void zoom(double steps) {
        distance = Settings.get().camera.zoomed(distance, steps);
    }

    /** Mouse movement: true when free look keeps it for itself. */
    public static boolean capture(Entity entity, double dx, double dy) {
        if (!active || entity != Minecraft.getInstance().player) return false;
        if (ModKeys.held(ModKeys.ZOOM)) {
            turnHead((Player) entity, (float) dx * 0.15f, (float) dy * 0.15f);
            return true;
        }
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
        return true;
    }

    /** Angle to the body limited like in the game, so that the neck stays believable. */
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

    /** Right before the character is drawn. The real look direction, known to the server, does not change. */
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
