package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.camera.CameraController;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.SenzuBreak;
import fr.zenkaismputilities.remind.Reminders;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.travel.RiftCall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Large on-screen banners (server and mod): smaller or transparent, in combat or all the time. */
public final class Announce {
    private Announce() {}

    /** Time after the last hit given or received during which the player is still in combat. */
    private static final long FIGHT_MS = 10_000;
    private static final double REACH = 32;
    private static long lastHit = Long.MIN_VALUE / 2;
    private static int ticks;
    private static boolean open;

    public static void tick(Minecraft mc) {
        // A hit stays visible for ten ticks: no need to look on every one.
        if (++ticks % 4 != 0 || mc.player == null || mc.level == null) return;
        if (untouched() && !CameraController.calm() && !MoneyTrip.watching() && !RiftCall.watching()
                && !SenzuBreak.watching() && !Reminders.watching()) return;
        if (mc.player.hurtTime > 0 || hitting(mc)) lastHit = System.currentTimeMillis();
    }

    /** An opponent hit in front of the player, with fists or ki. */
    private static boolean hitting(Minecraft mc) {
        Vec3 look = mc.player.getLookAngle(), eye = mc.player.getEyePosition();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || living == mc.player || living.hurtTime <= 0) continue;
            Vec3 to = living.getBoundingBox().getCenter().subtract(eye);
            double distance = to.length();
            if (distance < 4 || distance < REACH && to.dot(look) > 0.6 * distance) return true;
        }
        return false;
    }

    public static long sinceHit() {
        return System.currentTimeMillis() - lastHit;
    }

    private static boolean untouched() {
        Settings s = Settings.get();
        return s.hud.announceScale == 1 && s.hud.announceAlpha == 1;
    }

    private static boolean applies() {
        return !untouched() && (!Settings.get().hud.announceCombat || System.currentTimeMillis() - lastHit < FIGHT_MS);
    }

    public static double scale() {
        return applies() ? Settings.get().hud.announceScale : 1;
    }

    public static double alpha() {
        return applies() ? Settings.get().hud.announceAlpha : 1;
    }

    /** At 0 %, nothing is drawn. */
    public static boolean invisible() {
        return alpha() < 0.02;
    }

    /** Point around which the banner shrinks, as a fraction of the screen; null when it is not a banner. */
    static double[] anchor(String id) {
        return switch (id) {
            case "minecraft:title_text" -> CENTER;
            case "zenkaiextra:zenkai_saga_card" -> SAGA;
            case "zenkaiextra:zenkai_trophy_toast" -> TROPHY;
            default -> null;
        };
    }

    private static final double[] CENTER = {0.5, 0.5}, SAGA = {0.5, 0.25}, TROPHY = {1, 0.75};

    /** Banners drawn outside of the Forge interface elements (see compat). False: do not draw it. */
    public static boolean begin(GuiGraphics g, double y) {
        if (invisible()) return false;
        if (!applies() || open) return true;
        open = true;
        float scale = (float) scale(), cx = g.guiWidth() / 2f, cy = (float) (g.guiHeight() * y);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(-cx, -cy, 0);
        HudAlpha.begin(g, alpha());
        return true;
    }

    public static void end(GuiGraphics g) {
        if (!open) return;
        open = false;
        HudAlpha.end(g);
        g.pose().popPose();
    }
}
