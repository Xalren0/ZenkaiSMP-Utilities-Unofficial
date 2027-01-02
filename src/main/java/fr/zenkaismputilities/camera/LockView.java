package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.combat.LockLogic;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;

/**
 * View turned towards the lock-on target, in place of DragonMineZ. Its own version jumps whenever the target moves, more so at high frame
 * rates, and it keeps turning while the game puts the view back: the look direction then swings back and forth very fast.
 */
public final class LockView {
    private LockView() {}

    private static final String DMZ = "com.dragonminez.", ZENKAI = "com.nonopichy.yggdrasilremake.client.zenkai.";
    private static final LockLogic.Turn YAW = new LockLogic.Turn(), PITCH = new LockLogic.Turn();
    private static boolean searched, ready, held;
    private static Field target, pinned, turning;
    private static Method clash, restricted, firing, steerable, flight;
    private static LivingEntity last;
    private static long lastTime;
    private static int lastTick;

    private static void search() {
        searched = true;
        try {
            Class<?> techniques = Class.forName(DMZ + "common.stats.techniques.TechniqueDispatcher");
            for (Method m : techniques.getMethods()) {
                if (m.getName().equals("isMovementRestrictedKiAttack") && m.getParameterCount() == 2) restricted = m;
                if (m.getName().equals("isFiringKiAttack") && m.getParameterCount() == 1) firing = m;
                if (m.getName().equals("isFiringSteerableKiAttack") && m.getParameterCount() == 1) steerable = m;
            }
            target = Reflect.field(Class.forName(DMZ + "client.events.LockOnEvent"), "lockedTarget");
            clash = Class.forName(DMZ + "client.events.FlySkillEvent").getMethod("isStrikeClashHeld");
            flight = Class.forName(DMZ + "client.flight.FlightOrientationHandler").getMethod("reset");
            ready = restricted != null && firing != null && steerable != null;
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
        try {
            Class<?> counters = Class.forName(ZENKAI + "reacoes.ContraClient");
            pinned = Reflect.field(counters, "pino");
            turning = Reflect.field(counters, "viraDesde");
        } catch (ReflectiveOperationException | LinkageError e) {
            pinned = turning = null;
        }
    }

    private static void fail(Throwable why) {
        ready = false;
        ZenkaiSMPUtilities.LOGGER.warn("Lock-on view of DragonMineZ changed, it turns as before", why);
    }

    /** True when this frame is ours: DragonMineZ does not turn the view a second time. */
    public static boolean steers(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !Settings.get().camera.smoothFights) return false;
        if (!searched) search();
        if (!ready) return false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        try {
            LivingEntity now = (LivingEntity) target.get(null);
            if (player == null || now == null) {
                last = null;
                return false;
            }
            long time = Util.getNanos();
            double dt = Math.min(0.05, (time - lastTime) / 1.0e9);
            lastTime = time;
            if (now != last) {
                last = now;
                YAW.stop();
                PITCH.stop();
                lastTick = -1;
            }
            if (player.tickCount != lastTick) {
                lastTick = player.tickCount;
                held = held(player);
            }
            if (held || mc.isPaused()) {
                YAW.stop();
                PITCH.stop();
                return true;
            }
            turn(player, now, event.renderTickTime, dt);
            // In fast flight the mouse would start again from the old look direction and the view would jump back.
            flight.invoke(null);
            return true;
        } catch (ReflectiveOperationException e) {
            fail(e);
            return false;
        }
    }

    /** The game holds the view itself: an attack that freezes it, a clash, a ZenkaiExtra counter. */
    private static boolean held(LocalPlayer player) throws ReflectiveOperationException {
        if ((boolean) clash.invoke(null)) return true;
        if (pinned != null && (pinned.get(null) != null || turning.getLong(null) >= 0)) return true;
        Object stats = Reflect.stats(player);
        return stats != null && (boolean) restricted.invoke(null, player, stats) && (boolean) firing.invoke(null, player)
                && !(boolean) steerable.invoke(null, player);
    }

    private static void turn(LocalPlayer player, LivingEntity target, float partialTick, double dt) {
        double x = Mth.lerp(partialTick, target.xo, target.getX()) - Mth.lerp(partialTick, player.xo, player.getX());
        double y = Mth.lerp(partialTick, target.yo, target.getY()) + target.getBbHeight() * 0.5
                - Mth.lerp(partialTick, player.yo, player.getY()) - player.getEyeHeight();
        double z = Mth.lerp(partialTick, target.zo, target.getZ()) - Mth.lerp(partialTick, player.zo, player.getZ());
        double flat = Math.sqrt(x * x + z * z), time = LockLogic.ease(flat);
        double yaw = Math.toDegrees(Math.atan2(z, x)) - 90, pitch = -Math.toDegrees(Math.atan2(y, Math.max(flat, 1.5)));
        player.setYRot(player.getYRot() + (float) YAW.step(Mth.wrapDegrees(yaw - player.getYRot()), dt, time));
        player.setXRot(Mth.clamp(player.getXRot() + (float) PITCH.step(Mth.wrapDegrees(pitch - player.getXRot()), dt, time), -90, 90));
    }
}
