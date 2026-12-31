package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Touche du lock-on de DragonMineZ. Il change d'état à chaque appui, et la répétition du clavier compte comme un appui : une
 * touche tenue verrouille puis déverrouille sans arrêt. Les appuis faits en étant étourdi s'accumulent aussi, et partent plus
 * tard un par un. Ici, un appui verrouille, un autre passe à la cible suivante et un appui plus long déverrouille ; la cible et sa portée restent les siennes.
 */
public final class LockKey {
    private LockKey() {}

    private static final String DMZ = "com.dragonminez.";
    private static final LockLogic LOGIC = new LockLogic();
    private static boolean searched, ready, hooked, ours, checking, held;
    private static KeyMapping key;
    private static Method toggle, unlock, resume, locked, canTarget, status, created, stunned, restricted, blind, quests, party, filming, transforming;
    private static Field suspended, current;
    private static SoundEvent sound;
    /** Cibles déjà vues depuis le verrouillage : chaque appui en montre une nouvelle, puis le tour recommence. */
    private static final Set<Integer> seen = new HashSet<>();
    private static LivingEntity lost;
    private static long backUntil, seenAt;
    /** Adversaire du dernier lock-on, tant que le joueur ne l'a pas lâché lui-même : null, rien à reprendre. */
    private static LivingEntity keep;
    private static Vec3 keepAt = Vec3.ZERO;
    private static boolean changing;
    private static long keepLost;
    /** Portée du lock-on, relevée à chaque recherche de cible. */
    private static double reach;

    private static void search() {
        searched = true;
        try {
            Class<?> lock = Class.forName(DMZ + "client.events.LockOnEvent"), stats = Class.forName(DMZ + "common.stats.StatsData");
            key = (KeyMapping) Class.forName(DMZ + "client.util.KeyBinds").getField("LOCK_ON").get(null);
            toggle = lock.getMethod("toggleLock");
            unlock = lock.getMethod("unlock");
            resume = lock.getMethod("resume");
            locked = lock.getMethod("getLockedTarget");
            canTarget = lock.getMethod("canTarget", LivingEntity.class, stats);
            suspended = Reflect.field(lock, "suspendedTarget");
            current = Reflect.field(lock, "lockedTarget");
            sound = (SoundEvent) ((java.util.function.Supplier<?>) Class.forName(DMZ + "common.init.MainSounds").getField("LOCKON").get(null)).get();
            status = stats.getMethod("getStatus");
            created = status.getReturnType().getMethod("isHasCreatedCharacter");
            stunned = status.getReturnType().getMethod("isStunned");
            blind = Class.forName(DMZ + "client.systems.taiyoken.TaiyokenBlindState").getMethod("isActive");
            quests = stats.getMethod("getPlayerQuestData");
            party = quests.getReturnType().getMethod("getPartyMemberIds");
            for (Method m : Class.forName(DMZ + "common.stats.techniques.TechniqueDispatcher").getMethods()) {
                if (m.getName().equals("isMovementRestrictedKiAttack") && m.getParameterCount() == 2) restricted = m;
            }
            ready = restricted != null;
            // Facultatif : sans eux, le lock-on se reprend quand même.
            try {
                filming = Class.forName(DMZ + "client.render.camera.StrikeCinematicCamera").getMethod("isFilming");
                transforming = Class.forName(DMZ + "common.init.entities.sagas.DBSagasEntity").getMethod("isTransforming");
            } catch (ReflectiveOperationException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Lock-on: transformations not followed exactly", e);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
    }

    /** DragonMineZ a changé : sa touche reprend son fonctionnement d'origine. */
    private static void fail(Throwable why) {
        ready = false;
        lost = null;
        keep = null;
        ZenkaiSMPUtilities.LOGGER.warn("Lock-on of DragonMineZ changed, its key is left as it is", why);
    }

    private static boolean on() {
        // Sans LockOnMixin, DragonMineZ lirait la touche en même temps que nous.
        return Settings.get().lockKey && ready && hooked;
    }

    /** Vrai si le changement d'état demandé par DragonMineZ est à ignorer : c'est nous qui décidons. */
    public static boolean replaces() {
        return on() && !ours;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (on() && key.matches(event.getKey(), event.getScanCode())) act(event.getAction());
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        if (on() && key.matchesMouse(event.getButton())) act(event.getAction());
    }

    /** Suivi ici et non par le jeu : pour lui, une touche tenue avec Ctrl ou partagée avec une autre action peut sembler relâchée. */
    private static void act(int action) {
        if (action == GLFW.GLFW_RELEASE) held = false;
        else if (action == GLFW.GLFW_PRESS) press();
    }

    private static void press() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;
        held = true;
        Settings s = Settings.get();
        try {
            LOGIC.press(System.currentTimeMillis(), locked.invoke(null) != null, s.lockHold ? s.lockHoldMs : s.lockNext ? 300 : 0, s.lockNext);
        } catch (ReflectiveOperationException e) {
            fail(e);
        }
    }

    static void tick(Minecraft mc) {
        if (!searched && mc.player != null) search();
        if (!on() || mc.player == null || mc.level == null) {
            LOGIC.reset();
            lost = null;
            keep = null;
            return;
        }
        // Un menu ouvert garde pour lui le relâchement de la touche.
        if (mc.screen != null) held = false;
        try {
            long now = System.currentTimeMillis();
            LivingEntity target = (LivingEntity) locked.invoke(null);
            boolean on = target != null;
            if (on && visible(mc.player, target)) seenAt = now;
            LockLogic.Act act = LOGIC.tick(now, on, held);
            if (act == LockLogic.Act.NEXT) {
                LivingEntity other = next(mc.player, target);
                if (other != null) {
                    current.set(null, other);
                    mc.player.playSound(sound);
                    seenAt = now;
                } else if (!Settings.get().lockHold) {
                    act = LockLogic.Act.UNLOCK;
                }
            }
            if (!on) seen.clear();
            if (act == LockLogic.Act.UNLOCK) {
                unlock.invoke(null);
                lost = null;
                keep = null;
            } else if (act == LockLogic.Act.LOCK && able(mc.player)) {
                ours = true;
                try {
                    toggle.invoke(null);
                } finally {
                    ours = false;
                }
                on = locked.invoke(null) != null;
            }
            if (on || now > backUntil) lost = null;
            if (lost != null && lost.level() == mc.level) {
                // Ses propres vérifications : portée, vue dégagée, cible visible.
                suspended.set(null, lost);
                resume.invoke(null);
            }
            keep(mc, now);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Les mêmes refus que DragonMineZ : étourdi, ou en pleine attaque de ki. */
    private static boolean able(LocalPlayer player) throws ReflectiveOperationException {
        Object stats = Reflect.stats(player);
        if (stats == null) return false;
        Object mine = status.invoke(stats);
        return (boolean) created.invoke(mine) && !(boolean) stunned.invoke(mine) && !(boolean) restricted.invoke(null, player, stats);
    }

    /** Pendant sa vérification régulière : distingue une cible cachée un instant d'une esquive qui casse le lock-on exprès. */
    public static void checking(boolean now) {
        hooked = true;
        checking = now;
    }

    /** Vrai pour garder la cible : DragonMineZ la lâche dès que ses yeux sont cachés, même si on voit le reste du corps. */
    public static boolean unlocking() {
        // Demandé par le joueur, ou cassé exprès par une esquive : rien à reprendre.
        if (!checking) keep = null;
        if (!checking || !on()) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        try {
            LivingEntity target = (LivingEntity) locked.invoke(null);
            Object stats = player == null ? null : Reflect.stats(player);
            if (target == null || stats == null) return false;
            long now = System.currentTimeMillis();
            if (target.isAlive() && target.level() == player.level() && player.distanceTo(target) <= reach && !(boolean) blind.invoke(null)
                    && (boolean) canTarget.invoke(null, target, stats) && !player.hasLineOfSight(target) && now - seenAt < LockLogic.BACK) return true;
            lost = target;
            backUntil = now + LockLogic.BACK;
            if ((boolean) blind.invoke(null)) keep = null;
        } catch (ReflectiveOperationException e) {
            fail(e);
        }
        return false;
    }

    /**
     * Lock-on repris tout seul : un ennemi qui se transforme est remplacé par un autre, que DragonMineZ ne connaît pas, et le lock-on
     * tombe à chaque fois. Il passe sur sa nouvelle forme, ou sur l'ennemi suivant quand la cible est vaincue. Jamais sur un joueur.
     */
    private static void keep(Minecraft mc, long now) throws ReflectiveOperationException {
        LivingEntity target = (LivingEntity) locked.invoke(null);
        if (target != null) {
            keep = Settings.get().lockKeep && foe(target) ? target : null;
            keepAt = target.position();
            keepLost = now;
            changing = changing(target);
            return;
        }
        if (keep == null) return;
        if (keep.level() != mc.level || !mc.player.isAlive() || !Settings.get().lockKeep) {
            keep = null;
            return;
        }
        // La caméra d'une attaque suspend le lock-on, puis le remet elle-même.
        if (filming != null && (boolean) filming.invoke(null)) {
            keepLost = now;
            return;
        }
        boolean gone = !keep.isAlive() || keep.isRemoved();
        switch (LockLogic.seek(gone, changing, now - keepLost)) {
            case SAME -> {
                suspended.set(null, keep);
                resume.invoke(null);
            }
            case FORM -> take(mc.player, heir(mc.player, true), now);
            case NEXT -> take(mc.player, heir(mc.player, false), now);
            case STOP -> keep = null;
        }
    }

    private static void take(LocalPlayer player, LivingEntity target, long now) throws ReflectiveOperationException {
        if (target == null) return;
        current.set(null, target);
        player.playSound(sound);
        seenAt = now;
    }

    private static boolean foe(LivingEntity target) {
        return target instanceof Enemy && !(target instanceof Player);
    }

    /** En pleine transformation : DragonMineZ l'annonce sur l'ennemi. */
    private static boolean changing(LivingEntity target) {
        if (transforming == null || !transforming.getDeclaringClass().isInstance(target)) return false;
        try {
            return (boolean) transforming.invoke(target);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** form : seulement un ennemi qui vient d'apparaître là où était l'ancien. Sinon le plus proche en face. */
    private static LivingEntity heir(Player player, boolean form) throws ReflectiveOperationException {
        Object stats = Reflect.stats(player);
        if (stats == null) return null;
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1f);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach))) {
            if (target == keep || !foe(target) || !target.isAlive() || !target.isPickable() || target.isInvisible() || player.distanceTo(target) > reach) continue;
            if (form && (target.tickCount > 100 || target.position().distanceTo(keepAt) > 8)) continue;
            double rank = form ? target.position().distanceTo(keepAt) : LockLogic.rank(gap(target, eye, look), player.distanceTo(target));
            if (rank >= least || !player.hasLineOfSight(target) || !(boolean) canTarget.invoke(null, target, stats)) continue;
            best = target;
            least = rank;
        }
        return best;
    }

    /** Au moins une partie du corps en vue : la tête, le milieu ou les pieds. */
    private static boolean visible(Player player, LivingEntity target) {
        if (player.hasLineOfSight(target)) return true;
        var box = target.getBoundingBox();
        Vec3 middle = box.getCenter(), eye = player.getEyePosition();
        return clear(player, eye, middle) || clear(player, eye, new Vec3(middle.x, box.maxY - 0.1, middle.z))
                || clear(player, eye, new Vec3(middle.x, box.minY + 0.2, middle.z));
    }

    private static boolean clear(Player player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /** exact : ce que DragonMineZ a trouvé pile sous le viseur, ou null. Un membre de la party ne passe pas devant un ennemi. */
    public static LivingEntity choose(Player player, double range, Object stats, LivingEntity exact) {
        reach = range;
        if (!ours) return exact;
        List<?> allies = List.of();
        try {
            if (party.invoke(quests.invoke(stats)) instanceof List<?> ids) allies = ids;
        } catch (ReflectiveOperationException e) {
            fail(e);
            return exact;
        }
        if (exact != null && !allies.contains(exact.getUUID())) return exact;
        LivingEntity near = near(player, range, stats, allies);
        return near != null ? near : exact;
    }

    /** Rien pile sous le viseur : la cible visible la plus proche de lui, dans un petit angle. Null s'il n'y en a pas. */
    private static LivingEntity near(Player player, double range, Object stats, List<?> allies) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        // Caméra décalée : ce que le viseur montre n'est pas exactement devant les yeux du personnage.
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1f), from = camera.getPosition(), to = new Vec3(camera.getLookVector());
        LivingEntity best = null;
        double least = LockLogic.CONE;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range))) {
            if (target == player || target instanceof ArmorStand || !target.isAlive() || !target.isPickable() || target.isInvisible()
                    || player.distanceTo(target) > range || allies.contains(target.getUUID())) continue;
            double gap = Math.min(gap(target, eye, look), gap(target, from, to));
            if (gap >= least || !visible(player, target)) continue;
            try {
                if (!(boolean) canTarget.invoke(null, target, stats)) continue;
            } catch (ReflectiveOperationException e) {
                fail(e);
                return null;
            }
            least = gap;
            best = target;
        }
        return best;
    }

    /** Cible suivante : la plus proche en face parmi celles pas encore vues. Null si le joueur n'a personne d'autre autour de lui. */
    private static LivingEntity next(Player player, LivingEntity now) throws ReflectiveOperationException {
        Object stats = Reflect.stats(player);
        if (stats == null) return null;
        List<?> allies = party.invoke(quests.invoke(stats)) instanceof List<?> ids ? ids : List.of();
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1f);
        LivingEntity best = null, again = null;
        double least = Double.MAX_VALUE, leastAgain = Double.MAX_VALUE;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach))) {
            if (target == now || target == player || target instanceof ArmorStand || !target.isAlive() || !target.isPickable() || target.isInvisible()
                    || player.distanceTo(target) > reach || allies.contains(target.getUUID())) continue;
            boolean known = seen.contains(target.getId());
            double rank = LockLogic.rank(gap(target, eye, look), player.distanceTo(target));
            // Le jeu lâche au bout d'un instant une cible dont il ne voit pas les yeux : inutile de la proposer.
            if (rank >= (known ? leastAgain : least) || !player.hasLineOfSight(target) || !(boolean) canTarget.invoke(null, target, stats)) continue;
            if (known) {
                again = target;
                leastAgain = rank;
            } else {
                best = target;
                least = rank;
            }
        }
        if (best == null) seen.clear();
        seen.add(now.getId());
        return best != null ? best : again;
    }

    private static double gap(LivingEntity target, Vec3 from, Vec3 look) {
        Vec3 way = target.getBoundingBox().getCenter().subtract(from);
        double distance = way.length();
        return distance < 0.01 ? 0 : LockLogic.gap(way.dot(look) / distance / look.length(), distance, Math.max(target.getBbWidth(), target.getBbHeight()) / 2);
    }
}
