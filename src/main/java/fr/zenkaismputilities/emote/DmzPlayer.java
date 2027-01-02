package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;

/** What DragonMineZ shows on a player right now. Without it, nothing is in progress. */
final class DmzPlayer {
    private DmzPlayer() {}

    private static boolean absent;

    private static Object ask(Player player, String question) {
        if (absent) return null;
        try {
            return Reflect.call(player, "dragonminez$" + question);
        } catch (ReflectiveOperationException | RuntimeException e) {
            absent = true;
            ZenkaiSMPUtilities.LOGGER.warn("Emotes: animations of DragonMineZ not readable", e);
            return null;
        }
    }

    static boolean flying(Player player) {
        // The flag of DragonMineZ is not always set: the animation being played tells the truth.
        return Boolean.TRUE.equals(ask(player, "isFlying")) || playing(player, name -> name.startsWith("base.fly"));
    }

    /** A punch, a technique, a dodge or a transformation: it is always shown instead of the emote. */
    static boolean acting(Player player) {
        if (player.swinging || Boolean.TRUE.equals(ask(player, "isShootingKi"))) return true;
        if (ask(player, "getCombatPlacementWeight") instanceof Float fist && fist > 0) return true;
        if (ask(player, "getCurrentKiAnimation") instanceof String ki && !ki.isEmpty()) return true;
        return ask(player, "getCurrentPlayingAnimation") instanceof String now
                && (now.startsWith("skp.") || now.startsWith("evs.") || now.startsWith("ki.") || now.startsWith("transf."));
    }

    /** Nothing but breathing: no step, guard, shield, charge, meal or stun, on any of the animations DragonMineZ plays at once. */
    static boolean idle(Player player) {
        return !absent && !playing(player, name -> !EmoteLogic.calm(name)) && !absent;
    }

    /** True when one of the animations of the body, in this frame, is such a one. */
    private static boolean playing(Player player, Predicate<String> such) {
        if (absent) return false;
        try {
            Object cache = Reflect.call(player, "getAnimatableInstanceCache");
            Object manager = Reflect.method(cache.getClass(), "getManagerForId", long.class).invoke(cache, (long) player.getId());
            for (Object control : ((Map<?, ?>) Reflect.call(manager, "getAnimationControllers")).values()) {
                Object queued = Reflect.call(control, "getCurrentAnimation");
                if (queued == null || Reflect.call(control, "getAnimationState").toString().equals("STOPPED")) continue;
                if (such.test((String) Reflect.call(Reflect.call(queued, "animation"), "name"))) return true;
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            absent = true;
            ZenkaiSMPUtilities.LOGGER.warn("Emotes: animations of DragonMineZ not readable", e);
            return false;
        }
    }
}
