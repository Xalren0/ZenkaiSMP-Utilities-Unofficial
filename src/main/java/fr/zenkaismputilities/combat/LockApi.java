package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The lock-on of DragonMineZ, read by its names: the only class to look at when it changes. When something is missing, the
 * constructor throws.
 */
final class LockApi {
    private static final String DMZ = "com.dragonminez.";

    final KeyMapping key;
    final SoundEvent sound;
    private final Method toggle, unlock, resume, locked, canTarget, status, created, stunned, restricted, blind, quests, party;
    private final Field suspended, current;
    /** Null: transformations and cameras are not followed exactly, the lock-on still resumes. */
    private final Method filming, transforming;

    LockApi() throws ReflectiveOperationException {
        Class<?> lock = Class.forName(DMZ + "client.events.LockOnEvent"), stats = Class.forName(DMZ + "common.stats.StatsData");
        key = (KeyMapping) Class.forName(DMZ + "client.util.KeyBinds").getField("LOCK_ON").get(null);
        sound = (SoundEvent) ((Supplier<?>) Class.forName(DMZ + "common.init.MainSounds").getField("LOCKON").get(null)).get();
        toggle = lock.getMethod("toggleLock");
        unlock = lock.getMethod("unlock");
        resume = lock.getMethod("resume");
        locked = lock.getMethod("getLockedTarget");
        canTarget = lock.getMethod("canTarget", LivingEntity.class, stats);
        suspended = Reflect.field(lock, "suspendedTarget");
        current = Reflect.field(lock, "lockedTarget");
        status = stats.getMethod("getStatus");
        created = status.getReturnType().getMethod("isHasCreatedCharacter");
        stunned = status.getReturnType().getMethod("isStunned");
        blind = Class.forName(DMZ + "client.systems.taiyoken.TaiyokenBlindState").getMethod("isActive");
        quests = stats.getMethod("getPlayerQuestData");
        party = quests.getReturnType().getMethod("getPartyMemberIds");
        restricted = restricted();
        filming = optional("client.render.camera.StrikeCinematicCamera", "isFilming");
        transforming = optional("common.init.entities.sagas.DBSagasEntity", "isTransforming");
    }

    private static Method restricted() throws ReflectiveOperationException {
        for (Method m : Class.forName(DMZ + "common.stats.techniques.TechniqueDispatcher").getMethods()) {
            if (m.getName().equals("isMovementRestrictedKiAttack") && m.getParameterCount() == 2) return m;
        }
        throw new NoSuchMethodException("isMovementRestrictedKiAttack");
    }

    private static Method optional(String type, String name) {
        try {
            return Class.forName(DMZ + type).getMethod(name);
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Lock-on: {} not found, transformations not followed exactly", name);
            return null;
        }
    }

    /** Locked target, or null. */
    LivingEntity target() throws ReflectiveOperationException {
        return (LivingEntity) locked.invoke(null);
    }

    /** Changes the target of a lock-on already in place. */
    void target(LivingEntity target) throws ReflectiveOperationException {
        current.set(null, target);
    }

    void toggle() throws ReflectiveOperationException {
        toggle.invoke(null);
    }

    void unlock() throws ReflectiveOperationException {
        unlock.invoke(null);
    }

    /** Takes a target back with the checks of DragonMineZ: range, clear view, visible target. */
    void resume(LivingEntity target) throws ReflectiveOperationException {
        suspended.set(null, target);
        resume.invoke(null);
    }

    /** The same refusals as DragonMineZ: stunned, or in the middle of a ki attack. */
    boolean able(LocalPlayer player) throws ReflectiveOperationException {
        Object stats = Reflect.stats(player);
        if (stats == null) return false;
        Object mine = status.invoke(stats);
        return (boolean) created.invoke(mine) && !(boolean) stunned.invoke(mine) && !(boolean) restricted.invoke(null, player, stats);
    }

    boolean allowed(LivingEntity target, Object stats) throws ReflectiveOperationException {
        return (boolean) canTarget.invoke(null, target, stats);
    }

    List<?> allies(Object stats) throws ReflectiveOperationException {
        return party.invoke(quests.invoke(stats)) instanceof List<?> ids ? ids : List.of();
    }

    /** Blinded by a Taiyoken. */
    boolean blind() throws ReflectiveOperationException {
        return (boolean) blind.invoke(null);
    }

    /** The camera of an attack suspends the lock-on, then restores it by itself. */
    boolean filming() throws ReflectiveOperationException {
        return filming != null && (boolean) filming.invoke(null);
    }

    /** In the middle of a transformation: DragonMineZ flags it on the enemy. */
    boolean changing(LivingEntity target) throws ReflectiveOperationException {
        return transforming != null && transforming.getDeclaringClass().isInstance(target) && (boolean) transforming.invoke(target);
    }

    /** Someone the player could lock at this distance, before the checks that cost more. */
    static boolean near(Player player, LivingEntity target, double range) {
        return target != player && target.isAlive() && target.isPickable() && !target.isInvisible() && player.distanceTo(target) <= range;
    }
}
