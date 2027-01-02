package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

public final class CameraController {
    private CameraController() {}

    /** Field of view actually used for the current frame. */
    private static double currentFov = 70;
    /** Field of view requested by the camera mode, -1 when the camera is inactive. */
    private static double fovSetting = -1;

    private static double distance = -1, screenPos, side, eyeHeight;
    private static long lastTime;
    /** First person <-> mod camera transition: 0 in the eyes, 1 at the normal framing. */
    private static double blend = 1;
    private static boolean entering;
    /** Last distance used in play, given back to F5 after a zoom all the way into the eyes. */
    private static double usual = -1;
    /** Distance of the first notch when leaving the eyes, and the one that counts as a real back view. */
    private static final double FIRST_STEP = 2.0, COMFORT = 2.5;
    /** Share of the distance left free by blocks, for this camera and for free look, and frame duration. */
    private static final CameraRoom ROOM = new CameraRoom(), FREE_ROOM = new CameraRoom();
    private static double step;
    /** Time after a hit, given or received, during which the camera avoids going back and forth. */
    private static final long FIGHT_MS = 10_000;
    /** Effects of the game on the field of view (sprint, speed), calmed down; 0 before the first one. */
    private static float effect;
    private static double freeDistance = -1;
    private static long freeTime;

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        return s.camera.cameraModule && s.camera.enabled && mc.player != null && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && !mc.player.isSleeping();
    }

    /** Shake-free camera requested, with or without the mod camera. */
    public static boolean steady() {
        return Settings.get().camera.steadyCamera;
    }

    /** No shaking at all: hits, attacks, explosions. Walking keeps its bobbing, unless steady is on. */
    public static boolean calm() {
        return Settings.get().camera.smoothFights || Settings.get().camera.steadyCamera;
    }

    /** Wheel from first person: the camera leaves the eyes and backs away. False when it has nothing to do. */
    public static boolean leaveFirstPerson() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        if (!s.camera.cameraModule || !s.camera.enabled || mc.player == null || mc.getCameraEntity() != mc.player
                || !mc.options.getCameraType().isFirstPerson() || mc.player.isSleeping() || mc.player.isScoping()) return false;
        CameraSettings.Profile p = s.camera.profile();
        if (p.distance >= COMFORT) usual = p.distance;
        p.distance = FIRST_STEP;
        FreeLook.switchTo(CameraType.THIRD_PERSON_BACK);
        distance = screenPos = side = blend = 0;
        fovSetting = mc.options.fov().get();
        eyeHeight = mc.player.getEyeHeight();
        lastTime = System.nanoTime();
        entering = false;
        return true;
    }

    /** One wheel notch. At the closest distance, one more notch enters the character's eyes. */
    public static void zoom(double steps, boolean toFirst) {
        Settings s = Settings.get();
        CameraSettings.Profile p = s.camera.profile();
        if (entering && steps < 0) {
            entering = false;
            return;
        }
        if (steps > 0 && toFirst && p.distance <= CameraSettings.MIN_DISTANCE + 0.01) {
            entering = true;
            return;
        }
        if (p.distance >= COMFORT) usual = p.distance;
        p.distance = s.camera.zoomed(p.distance, steps);
    }

    /** Once per frame, outside the camera computation: the view changes when it reaches the eyes. */
    public static void frame() {
        if (!entering) return;
        if (!active()) {
            entering = false;
        } else if (distance >= 0 && distance < 0.15) {
            entering = false;
            if (usual > 0) Settings.get().camera.profile().distance = usual;
            FreeLook.switchTo(CameraType.FIRST_PERSON);
        }
    }

    /** Smooth transitions between zooms and modes, independent of the frame rate. */
    private static void smooth(Entity entity) {
        CameraSettings.Profile p = Settings.get().camera.profile();
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastTime) / 1.0e9);
        step = dt;
        lastTime = now;
        if (distance < 0) {
            ROOM.reset();
            distance = p.distance;
            screenPos = p.screenPos;
            side = p.side;
            fovSetting = p.fov;
            eyeHeight = entity.getEyeHeight();
        }
        double k = 1.0 - Math.exp(-p.smoothing * dt);
        distance += ((entering ? 0 : p.distance) - distance) * k;
        blend += ((entering ? 0 : 1) - blend) * k;
        if (blend > 0.999) blend = 1;
        screenPos += (p.screenPos - screenPos) * k;
        side += (p.side - side) * k;
        fovSetting += (p.fov - fovSetting) * k;
        eyeHeight += (entity.getEyeHeight() - eyeHeight) * (1.0 - Math.exp(-14 * dt));
    }

    /** Chosen field of view: our camera's when it is in use, the game's otherwise. */
    public static double chosenFov(double game) {
        return active() && fovSetting > 0 ? fovSetting : game;
    }

    /** Field of view of this frame. As a ratio, the effects of the game are kept (sprint, underwater...). */
    public static double frameFov(double game) {
        currentFov = active() && fovSetting > 0 ? game * fovSetting / Minecraft.getInstance().options.fov().get() : game;
        return currentFov;
    }

    public static void reset() {
        distance = -1;
        fovSetting = -1;
        blend = 1;
    }

    /** Returns the new camera position, or null to let the game handle it. */
    public static Vec3 position(Camera camera, Entity entity, float partialTick) {
        if (PhotoMode.active()) return PhotoMode.pos();
        if (FreeLook.active()) return freePosition(camera, entity, partialTick);
        freeDistance = -1;
        if (!active()) {
            reset();
            return null;
        }
        smooth(entity);
        Vec3 eye = new Vec3(
                Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()) + eyeHeight,
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vec3 forward = new Vec3(look.x(), look.y(), look.z());
        Vec3 upward = new Vec3(up.x(), up.y(), up.z());
        Vec3 body = new Vec3(0, entity.getBbHeight() / 2.0 - eyeHeight, 0);

        double offset = CameraMath.verticalOffset(screenPos, distance, currentFov,
                body.dot(upward), body.dot(forward));
        Vec3 left = upward.cross(forward);
        Minecraft mc = Minecraft.getInstance();
        double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        double lateral = CameraMath.sideOffset(side, distance, currentFov, aspect, body.dot(forward));
        Vec3 wanted = eye.subtract(forward.scale(distance)).add(upward.scale(offset * blend))
                .add(left.scale(lateral * blend));
        return held(entity, eye, wanted, ROOM, step);
    }

    /** Free look: character centred, camera aimed at the head so that zooming lands on it. */
    private static Vec3 freePosition(Camera camera, Entity entity, float partialTick) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - freeTime) / 1.0e9);
        freeTime = now;
        if (freeDistance < 0) {
            freeDistance = FreeLook.distance();
            FREE_ROOM.reset();
        }
        freeDistance += (FreeLook.distance() - freeDistance) * (1.0 - Math.exp(-18 * dt));
        Vec3 eye = entity.getEyePosition(partialTick);
        Vector3f look = camera.getLookVector();
        return held(entity, eye, eye.subtract(new Vec3(look.x(), look.y(), look.z()).scale(freeDistance)), FREE_ROOM, dt);
    }

    /** Place of the camera once the blocks are taken into account, without zooming in and out when it grazes one. */
    private static Vec3 held(Entity entity, Vec3 eye, Vec3 wanted, CameraRoom room, double dt) {
        boolean fight = calm() && Announce.sinceHit() < FIGHT_MS;
        double free = free(entity, eye, wanted, fight), length = wanted.distanceTo(eye);
        return eye.add(wanted.subtract(eye).scale(!calm() ? room.at(free) : fight ? room.next(free, length, dt) : room.quick(free, dt)));
    }

    /**
     * Sprinting stops at each hit and starts again: the field of view went back and forth with it. In third person it now follows slowly.
     * Once per tick, with the value of the game.
     */
    public static float effect(float game) {
        if (!calm() || Minecraft.getInstance().options.getCameraType().isFirstPerson() || effect == 0) return effect = game;
        return effect += (game - effect) * (game > effect ? 0.05f : 0.02f);
    }

    /** Keeps the camera out of walls. */
    static Vec3 collide(Entity entity, Vec3 eye, Vec3 wanted) {
        return eye.add(wanted.subtract(eye).scale(free(entity, eye, wanted, false)));
    }

    /** In a fight, blocks that stop the camera: those that can be seen. An invisible ground hides nothing. */
    private static final class Sight extends ClipContext {
        Sight(Vec3 from, Vec3 to, Entity entity) {
            super(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity);
        }

        @Override
        public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return state.getRenderShape() == RenderShape.INVISIBLE ? Shapes.empty() : super.getBlockShape(state, level, pos);
        }
    }

    /** Share of the way that is free of blocks (same principle as the game: 8 rays). */
    private static double free(Entity entity, Vec3 eye, Vec3 wanted, boolean fight) {
        double length = wanted.distanceTo(eye);
        if (length < 1.0e-4) return 1;
        double ratio = 1.0;
        int buried = 0;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = new Vec3(((i & 1) * 2 - 1) * 0.1, (((i >> 1) & 1) * 2 - 1) * 0.1,
                    (((i >> 2) & 1) * 2 - 1) * 0.1);
            Vec3 from = eye.add(corner);
            BlockHitResult hit = entity.level().clip(fight ? new Sight(from, wanted.add(corner), entity)
                    : new ClipContext(from, wanted.add(corner), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                // Eyes against the ground (knocked down, swimming): this corner starts in the block and says nothing about the way.
                if (hit.isInside() && ++buried < 8) continue;
                ratio = Math.min(ratio, hit.getLocation().distanceTo(from) / length);
            }
        }
        return ratio;
    }
}
