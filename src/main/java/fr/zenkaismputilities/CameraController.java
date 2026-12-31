package fr.zenkaismputilities;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class CameraController {
    private CameraController() {}

    /** Champ de vision réellement utilisé pour l'image en cours. */
    static double currentFov = 70;
    /** Champ de vision demandé par le mode de caméra, -1 si la caméra est inactive. */
    static double fovSetting = -1;

    private static double distance = -1, screenPos, side, eyeHeight;
    private static long lastTime;
    /** Passage première personne <-> caméra du mod : 0 dans les yeux, 1 au cadrage normal. */
    private static double blend = 1;
    private static boolean entering;
    /** Dernière distance de jeu, rendue à F5 après un zoom jusque dans les yeux. */
    private static double usual = -1;
    /** Distance du premier cran en sortant des yeux, et celle qui vaut une vraie vue de dos. */
    private static final double FIRST_STEP = 2.0, COMFORT = 2.5;
    /** Part de la distance laissée libre par les murs, et durée de l'image. */
    private static double room = 1, step;
    private static double freeDistance = -1;
    private static long freeTime;

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        return s.cameraModule && s.enabled && mc.player != null && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && !mc.player.isSleeping();
    }

    /** Caméra sans tremblement demandée, avec ou sans la caméra du mod. */
    public static boolean steady() {
        return Settings.get().steadyCamera;
    }

    /** Aucune secousse : coups, attaques, explosions. La marche garde son balancement, sauf avec steady. */
    public static boolean calm() {
        return Settings.get().smoothFights || Settings.get().steadyCamera;
    }

    /** Molette depuis la première personne : la caméra part des yeux et recule. Faux si elle n'a pas à le faire. */
    static boolean leaveFirstPerson() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        if (!s.cameraModule || !s.enabled || mc.player == null || mc.getCameraEntity() != mc.player
                || !mc.options.getCameraType().isFirstPerson() || mc.player.isSleeping() || mc.player.isScoping()) return false;
        Settings.Profile p = s.profile();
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

    /** Un cran de molette. Au plus près, un cran de plus entre dans les yeux du personnage. */
    static void zoom(double steps, boolean toFirst) {
        Settings s = Settings.get();
        Settings.Profile p = s.profile();
        if (entering && steps < 0) {
            entering = false;
            return;
        }
        if (steps > 0 && toFirst && p.distance <= Settings.MIN_DISTANCE + 0.01) {
            entering = true;
            return;
        }
        if (p.distance >= COMFORT) usual = p.distance;
        p.distance = s.zoomed(p.distance, steps);
    }

    /** Une fois par image, hors du calcul de la caméra : la vue change quand elle arrive aux yeux. */
    static void frame() {
        if (!entering) return;
        if (!active()) {
            entering = false;
        } else if (distance >= 0 && distance < 0.15) {
            entering = false;
            if (usual > 0) Settings.get().profile().distance = usual;
            FreeLook.switchTo(CameraType.FIRST_PERSON);
        }
    }

    /** Transitions douces entre zooms et modes, indépendantes des FPS. */
    private static void smooth(Entity entity) {
        Settings.Profile p = Settings.get().profile();
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastTime) / 1.0e9);
        step = dt;
        lastTime = now;
        if (distance < 0) {
            room = 1;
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

    /** Champ de vision choisi : celui de notre caméra quand elle sert, sinon celui du jeu. */
    public static double chosenFov(double game) {
        return active() && fovSetting > 0 ? fovSetting : game;
    }

    public static void reset() {
        distance = -1;
        fovSetting = -1;
        blend = 1;
    }

    /** Retourne la nouvelle position de la caméra, ou null pour laisser le jeu faire. */
    public static Vec3 position(Camera camera, Entity entity, float partialTick) {
        if (PhotoMode.active()) return PhotoMode.pos;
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
        Vec3 free = collide(entity, eye, wanted);
        double full = wanted.distanceTo(eye), ratio = full < 1.0e-4 ? 1 : free.distanceTo(eye) / full;
        // Un mur frôlé rapproche la caméra tout de suite, mais elle ne repart en arrière qu'en douceur.
        room = ratio < room || !calm() ? ratio : room + (ratio - room) * (1 - Math.exp(-6 * step));
        return eye.add(wanted.subtract(eye).scale(room));
    }

    /** Vue libre : personnage au centre, caméra braquée sur la tête pour pouvoir zoomer dessus. */
    private static Vec3 freePosition(Camera camera, Entity entity, float partialTick) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - freeTime) / 1.0e9);
        freeTime = now;
        if (freeDistance < 0) freeDistance = FreeLook.distance();
        freeDistance += (FreeLook.distance() - freeDistance) * (1.0 - Math.exp(-18 * dt));
        Vec3 eye = entity.getEyePosition(partialTick);
        Vector3f look = camera.getLookVector();
        return collide(entity, eye, eye.subtract(new Vec3(look.x(), look.y(), look.z()).scale(freeDistance)));
    }

    /** Empêche la caméra de traverser les murs (même principe que le jeu : 8 rayons). */
    static Vec3 collide(Entity entity, Vec3 eye, Vec3 wanted) {
        Vec3 path = wanted.subtract(eye);
        double length = path.length();
        if (length < 1.0e-4) return wanted;
        double ratio = 1.0;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = new Vec3(((i & 1) * 2 - 1) * 0.1, (((i >> 1) & 1) * 2 - 1) * 0.1,
                    (((i >> 2) & 1) * 2 - 1) * 0.1);
            Vec3 from = eye.add(corner);
            HitResult hit = entity.level().clip(new ClipContext(from, wanted.add(corner),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                ratio = Math.min(ratio, hit.getLocation().distanceTo(from) / length);
            }
        }
        return eye.add(path.scale(ratio));
    }
}
