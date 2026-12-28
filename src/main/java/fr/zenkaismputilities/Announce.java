package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Grandes annonces à l'écran (serveur et mod) : plus petites ou transparentes, en combat ou tout le temps. */
public final class Announce {
    private Announce() {}

    /** Durée après le dernier coup donné ou reçu pendant laquelle on est encore en combat. */
    private static final long FIGHT_MS = 10_000;
    private static final double REACH = 32;
    private static long lastHit = Long.MIN_VALUE / 2;
    private static int ticks;
    private static boolean open;

    static void tick(Minecraft mc) {
        // Un coup reste visible dix ticks : inutile de regarder à chacun.
        if (++ticks % 4 != 0 || mc.player == null || mc.level == null) return;
        if (untouched() && !MoneyTrip.watching() && !RiftCall.watching()) return;
        if (mc.player.hurtTime > 0 || hitting(mc)) lastHit = System.currentTimeMillis();
    }

    /** Un adversaire touché devant soi, au poing ou au ki. */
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

    static long sinceHit() {
        return System.currentTimeMillis() - lastHit;
    }

    private static boolean untouched() {
        Settings s = Settings.get();
        return s.announceScale == 1 && s.announceAlpha == 1;
    }

    private static boolean applies() {
        return !untouched() && (!Settings.get().announceCombat || System.currentTimeMillis() - lastHit < FIGHT_MS);
    }

    static double scale() {
        return applies() ? Settings.get().announceScale : 1;
    }

    static double alpha() {
        return applies() ? Settings.get().announceAlpha : 1;
    }

    /** À 0 %, rien n'est dessiné. */
    static boolean invisible() {
        return alpha() < 0.02;
    }

    /** Point autour duquel l'annonce rétrécit, en fraction d'écran ; null si ce n'est pas une annonce. */
    static double[] anchor(String id) {
        return switch (id) {
            case "minecraft:title_text" -> CENTER;
            case "zenkaiextra:zenkai_saga_card" -> SAGA;
            case "zenkaiextra:zenkai_trophy_toast" -> TROPHY;
            default -> null;
        };
    }

    private static final double[] CENTER = {0.5, 0.5}, SAGA = {0.5, 0.25}, TROPHY = {1, 0.75};

    /** Annonces dessinées hors des éléments d'interface de Forge (voir compat). Faux : ne pas la dessiner. */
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
