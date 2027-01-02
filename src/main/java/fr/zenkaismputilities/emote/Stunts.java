package fr.zenkaismputilities.emote;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoScene;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.emote.Stunt.Shape;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The ki of an attack emote. It is drawn by DragonMineZ itself, from an entity that is never put in the world and never lives: no tick,
 * no damage, no broken block, nothing sent. Its state is written from the moment of the emote, which can go forward or back.
 */
public final class Stunts {
    private Stunts() {}

    private static final double BEAM = 30, FLIGHT = 18;
    private static final float BLAST_LIFE = 25;
    /** DragonMineZ makes the dome at least this many times larger than the ball that comes before it. */
    private static final double GROWTH = 5;
    private static boolean broken;
    private static int ids = -3_000_000;
    /** Part of a tick of the picture being drawn, negative outside of our drawings. */
    private static float moment = -1;

    /** The pictures of one emote in progress. */
    static final class Scene {
        private Entity ki, blast;
        /** How the blast is set up: its colours, then its size. */
        private Object[] look;
        private float size;
        /** Where the ball or the beam stops: a wall, or its range. */
        private double reach = -1;
    }

    /** The models of GeckoLib read the clock of the game: ours has its own, or it trembles, even with the time stopped. */
    public static float partial(float real) {
        return moment < 0 ? real : moment;
    }

    /** The attack shakes at random on every frame: a stopped picture must not. */
    public static float shake(float random) {
        return moment >= 0 && PhotoScene.frozen() ? 0.5f : random;
    }

    /** Height gained by the body, in blocks: a Final Explosion is charged above the ground. */
    static double lift(Emote emote, double time) {
        if (emote.stunt() == null || emote.stunt().shape() != Shape.BURST) return 0;
        double ticks = time * 20, rise = Mth.clamp(ticks / (emote.stunt().castTicks() / 2), 0, 1);
        double fall = Mth.clamp((emote.length() * 20 - ticks) / 8, 0, 1);
        return 1.5 * rise * fall;
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || broken || EmotePlay.all().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        try {
            for (Map.Entry<UUID, EmotePlay.Act> one : EmotePlay.all().entrySet()) {
                EmotePlay.Act act = one.getValue();
                Player player = act.emote.attack() && !act.ending ? mc.level.getPlayerByUUID(one.getKey()) : null;
                if (player != null) show(mc, player, act, event.getPoseStack(), event.getPartialTick());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Emotes: the ki of DragonMineZ changed, the attacks are shown without it", e);
        }
    }

    private static void show(Minecraft mc, Player player, EmotePlay.Act act, PoseStack pose, float partial) throws ReflectiveOperationException {
        Stunt stunt = act.emote.stunt();
        double ticks = act.time * 20;
        if (act.scene == null) act.scene = new Scene();
        Scene scene = act.scene;
        Vec3 feet = player.getPosition(partial);
        // The attack leaves straight ahead of the body, which is where the arms of the animation go.
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), x = player.getXRot(), y = player.getYRot(), head = player.yHeadRot;
        Vec3 place = player.position();
        player.setXRot(0);
        player.setYRot(yaw);
        player.yHeadRot = yaw;
        player.setPosRaw(feet.x, feet.y, feet.z);
        try {
            if (stunt.entity() != null) {
                if (scene.ki == null) {
                    scene.ki = create(mc, stunt.entity());
                    ((Projectile) scene.ki).setOwner(player);
                    Object[] values = new Object[stunt.values().length + 2];
                    values[0] = player;
                    values[1] = 0f;
                    System.arraycopy(stunt.values(), 0, values, 2, stunt.values().length);
                    Reflect.any(scene.ki.getClass(), stunt.setup(), values.length).invoke(scene.ki, values);
                    charge(scene.ki, stunt);
                }
                if (ki(mc, player, stunt, scene, ticks, yaw)) draw(mc, scene.ki, ticks - begin(stunt), pose);
            }
            blast(mc, player, stunt, scene, ticks, yaw, pose);
        } finally {
            player.setXRot(x);
            player.setYRot(y);
            player.yHeadRot = head;
            player.setPosRaw(place.x, place.y, place.z);
        }
    }

    private static Entity create(Minecraft mc, String name) {
        Entity made = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("dragonminez", name)).create(mc.level);
        made.setId(--ids);
        return made;
    }

    /** The ki grows during our charge, not during the one of the real attack. */
    private static void charge(Entity ki, Stunt stunt) throws ReflectiveOperationException {
        String name = switch (stunt.shape()) {
            case WAVE -> "setCastWave";
            case LASER, BALL, DISC -> "setCastTime";
            default -> null;
        };
        if (name != null) set(ki, name, int.class, (int) stunt.castTicks());
    }

    /** Tick of the emote at which the life of its ki starts. */
    private static double begin(Stunt stunt) {
        return stunt.shape() == Shape.DRAGON ? stunt.castTicks() : 0;
    }

    /** State of the ki at this moment. False: nothing to draw. */
    private static boolean ki(Minecraft mc, Player player, Stunt stunt, Scene scene, double ticks, float yaw) throws ReflectiveOperationException {
        Entity ki = scene.ki;
        double fired = ticks - stunt.castTicks();
        boolean fire = fired >= 0;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        ki.setYRot(yaw);
        ki.setXRot(0);
        if (stunt.shape() == Shape.DRAGON) {
            if (!fire || fired >= 40) return false;
            turn(ki, "LOCKED_YAW", yaw);
            Vec3 front = player.position().add(ahead.scale(1.5));
            ki.setPos(front.x, player.getY(), front.z);
            return true;
        }
        set(ki, "setFiring", boolean.class, fire && stunt.shape() != Shape.BALL);
        set(ki, "setFireTick", int.class, fire ? (int) stunt.castTicks() : -1);
        set(ki, "setMaxLife", int.class, fire ? (int) (stunt.castTicks() + stunt.fireTicks()) : 99999);
        switch (stunt.shape()) {
            case WAVE -> {
                offsets(ki, (int) ticks);
                Reflect.method(ki.getClass(), "updatePositionRelativeToOwner", LivingEntity.class, boolean.class)
                        .invoke(ki, player, !fire);
                beam(mc, player, scene, ki, ahead, fired);
            }
            case LASER -> {
                follow(ki, player);
                turn(ki, "FIXED_YAW", yaw);
                turn(ki, "FIXED_PITCH", 0);
                beam(mc, player, scene, ki, ahead, fired);
            }
            case BURST -> {
                double end = Mth.clamp((stunt.castTicks() + stunt.fireTicks() - ticks) / 8, 0, 1);
                double lift = 1.5 * Mth.clamp(ticks / (stunt.castTicks() / 2), 0, 1) * end;
                // The camera stays outside of the dome, or the whole screen would be white.
                double dome = mc.gameRenderer.getMainCamera().getPosition().distanceTo(player.position().add(0, player.getBbHeight() / 2 + lift, 0)) * 0.7;
                set(ki, "setSize", float.class, (float) (Math.min(2, dome / GROWTH) * Mth.clamp(ticks / 10, 0, 1) * end));
                set(ki, "setMaxRadius", float.class, (float) (Math.min(((Number) stunt.values()[0]).floatValue(), dome) * end));
                ki.setPos(player.getX(), player.getY() + player.getBbHeight() / 2 + lift, player.getZ());
                return end > 0;
            }
            case BALL, DISC -> {
                follow(ki, player);
                if (stunt.shape() == Shape.DISC) ki.setXRot(-90);
                if (!fire) return true;
                Vec3 from = stunt.shape() == Shape.DISC ? player.getEyePosition().add(ahead.scale(0.5)).add(0, -0.2, 0) : ki.position();
                Vec3 to = player.getEyePosition().add(ahead.scale(FLIGHT));
                if (scene.reach < 0) scene.reach = reach(mc, player, from, to, FLIGHT);
                double speed = ((Number) Reflect.call(ki, "getKiSpeed")).doubleValue(), gone = fired * speed;
                Vec3 way = to.subtract(from).normalize(), now = from.add(way.scale(Math.min(gone, scene.reach)));
                ki.setPos(now.x, now.y, now.z);
                if (stunt.shape() == Shape.DISC) {
                    ki.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) + 90);
                    ki.setXRot((float) (Mth.atan2(way.horizontalDistance(), way.y) * Mth.RAD_TO_DEG) - 90);
                }
                return gone < scene.reach;
            }
            default -> { }
        }
        return true;
    }

    /** The places given by the life of the real wave, which never happens here. */
    private static void offsets(Entity ki, int age) throws ReflectiveOperationException {
        int type = (Integer) Reflect.call(ki, "getKiRenderType");
        float[] at = type <= 1 ? age <= 5 ? new float[]{0, 0.1f, 0.5f} : age < 15 ? new float[]{0, 0.3f, 0.5f} : new float[]{0.4f, 0.1f, 0}
                : type == 2 ? age <= 5 ? new float[]{0, 0.3f, 0.5f} : new float[]{0.2f, 0.4f, -0.3f} : null;
        if (at != null) Reflect.method(ki.getClass(), "setCastOffsets", float.class, float.class, float.class).invoke(ki, at[0], at[1], at[2]);
    }

    private static void beam(Minecraft mc, Player player, Scene scene, Entity ki, Vec3 ahead, double fired) throws ReflectiveOperationException {
        if (fired < 0) {
            set(ki, "setBeamLength", float.class, 0f);
            return;
        }
        if (scene.reach < 0) scene.reach = reach(mc, player, ki.position(), ki.position().add(ahead.scale(BEAM)), BEAM);
        double speed = ((Number) Reflect.call(ki, "getKiSpeed")).doubleValue();
        set(ki, "setBeamLength", float.class, (float) Math.min(scene.reach, fired * speed));
    }

    private static double reach(Minecraft mc, Player player, Vec3 from, Vec3 to, double most) {
        HitResult wall = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return wall.getType() == HitResult.Type.MISS ? most : wall.getLocation().distanceTo(from);
    }

    private static void follow(Entity ki, Player player) throws ReflectiveOperationException {
        Reflect.method(ki.getClass(), "updatePositionRelativeToOwner", LivingEntity.class).invoke(ki, player);
    }

    /** A value that only the entity itself changes. */
    @SuppressWarnings("unchecked")
    private static void turn(Entity ki, String name, float value) throws ReflectiveOperationException {
        ki.getEntityData().set((EntityDataAccessor<Float>) Reflect.field(ki.getClass(), name).get(null), value);
    }

    private static void set(Entity ki, String name, Class<?> type, Object value) throws ReflectiveOperationException {
        Method setter = Reflect.method(ki.getClass(), name, type);
        setter.invoke(ki, value);
    }

    /** The blast at the end: on what the ball touched, or in front of the fist. */
    private static void blast(Minecraft mc, Player player, Stunt stunt, Scene scene, double ticks, float yaw, PoseStack pose)
            throws ReflectiveOperationException {
        double from = stunt.blastAt();
        Vec3 at;
        if (stunt.blast() != null) {
            at = player.position().add(0, player.getBbHeight() * 0.6, 0).add(Vec3.directionFromRotation(0, yaw)
                    .scale(stunt.shape() == Shape.DRAGON ? 6 : 1.6));
        } else if (stunt.shape() == Shape.BALL && scene.reach >= 0) {
            from = stunt.castTicks() + scene.reach / ((Number) Reflect.call(scene.ki, "getKiSpeed")).doubleValue();
            at = scene.ki.position().add(0, scene.ki.getBbHeight() / 2, 0);
        } else return;
        double age = ticks - from;
        if (age < 0 || age >= BLAST_LIFE) return;
        if (scene.blast == null) {
            scene.blast = create(mc, "ki_explosion_visual");
            int[] c = stunt.blast();
            scene.look = c != null ? new Object[]{c[0], c[1], c[2], (float) c[3]} : new Object[]{Reflect.call(scene.ki, "getColor"),
                    Reflect.call(scene.ki, "getColorBorder"), Reflect.call(scene.ki, "getColorOutline"),
                    Math.max(2, ((Number) Reflect.call(scene.ki, "getSize")).floatValue())};
            scene.size = (Float) scene.look[3];
        }
        // Too close, or seen from inside, the blast would be a flash over the whole screen.
        double away = mc.gameRenderer.getMainCamera().getPosition().distanceTo(at);
        scene.look[3] = (float) Math.min(scene.size, away * 0.45);
        Reflect.any(scene.blast.getClass(), "setupExplosion", 4).invoke(scene.blast, scene.look);
        scene.blast.setPos(at.x, at.y, at.z);
        draw(mc, scene.blast, age, pose);
    }

    private static void draw(Minecraft mc, Entity entity, double age, PoseStack pose) {
        entity.tickCount = (int) age;
        entity.setOldPosAndRot();
        EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) return;
        Vec3 at = entity.position().subtract(mc.gameRenderer.getMainCamera().getPosition());
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        moment = (float) (age - (int) age);
        try {
            renderer.render(entity, entity.getYRot(), moment, pose, mc.renderBuffers().bufferSource(), LightTexture.FULL_BRIGHT);
        } finally {
            moment = -1;
            pose.popPose();
        }
    }
}
