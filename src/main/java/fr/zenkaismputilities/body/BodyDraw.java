package fr.zenkaismputilities.body;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.render.fast.BeardWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Tattoos and beards on the characters of DragonMineZ. The tattoos go through its own layer, which the body, the first person arm and the
 * menus already use; the beard is drawn just before the hair, at the same place on the head and with the same image, read from the
 * installed DragonMineZ.
 */
public final class BodyDraw {
    private BodyDraw() {}

    private static final float[] WHITE = {1, 1, 1};
    private static final ResourceLocation HAIR = new ResourceLocation("dragonminez", "textures/entity/races/hair.png");
    /** Bodies with thin arms for their female characters, as DragonMineZ chooses them. */
    private static final Set<String> THIN = Set.of("majin_evil", "majin_kid", "majin_super", "majin_ultra", "majin", "saiyan", "human", "ssj4gt",
            "ssj4d");
    /** Blocks beyond which a beard loses its details, then is no longer drawn. */
    private static final double FAR = 9, GONE = 24, STILL = 7;
    private static boolean broken;

    private static void failed(Throwable why) {
        if (!broken) ZenkaiSMPUtilities.LOGGER.warn("Tattoos and beards stopped, DragonMineZ changed", why);
        broken = true;
    }

    /** In the character creation of DragonMineZ, its own tattoos are being chosen. */
    private static boolean choosing() {
        var screen = Minecraft.getInstance().screen;
        return screen != null && screen.getClass().getSimpleName().equals("CharacterCustomizationScreen");
    }

    private static boolean ape(Object sheet) throws ReflectiveOperationException {
        return (boolean) Reflect.call(sheet, "isOozaruCached");
    }

    // ------------------------------------------------------------------ tattoos

    /** True when the tattoo of the server is not to be drawn. */
    public static boolean alone(Player player) {
        if (broken) return false;
        BodyLook look = Bodies.of(player);
        return look != null && look.hideServer && !choosing();
    }

    /** Gives our images to the layer. */
    public static void tattoos(AbstractClientPlayer player, Object stats, BiConsumer<Object, Object> layer) {
        if (broken) return;
        BodyLook look = Bodies.of(player);
        if (look == null || choosing()) return;
        try {
            Object sheet = Reflect.call(stats, "getCharacter");
            if (ape(sheet)) return;
            if (!look.hideOwn && !look.layers.isEmpty()) {
                Layout layout = layout();
                boolean thin = layout == null && "female".equalsIgnoreCase((String) Reflect.call(sheet, "getGender"))
                        && THIN.contains(String.valueOf(Reflect.call(sheet, "getRenderLogicKey")));
                ResourceLocation image = BodyTextures.sheet(MenuTwin.real(player).getUUID(), look, Bodies.designs(player), thin, layout);
                if (image != null) layer.accept(image, WHITE);
            }
            if (look.beard == Beard.STUBBLE) {
                ResourceLocation image = BodyTextures.stubble(look.length, layout());
                if (image != null) layer.accept(image, color(player, sheet, look));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
    }

    /** One of our images: it needs soft edges, where DragonMineZ only keeps or cuts each point. */
    public static boolean ours(ResourceLocation image) {
        return image != null && image.getNamespace().equals(ZenkaiSMPUtilities.ID) && image.getPath().startsWith("body/");
    }

    private static boolean inked;

    /** The face is about to be drawn, or is done (null). With a shader, what has soft edges is drawn after the rest: the eyes, the nose and
     *  the mouth then go the same way as the ink, to stay above it. */
    public static void face(Player player) {
        inked = false;
        BodyLook look = player == null || broken ? null : Bodies.of(player);
        if (look == null || choosing()) return;
        inked = look.beard == Beard.STUBBLE;
        if (!look.hideOwn) for (BodyLook.Layer layer : look.layers) inked |= layer.region() == Motif.Region.HEAD;
    }

    public static boolean overInk() {
        return inked;
    }

    // ------------------------------------------------------------------ bodies of the server

    private static final Map<Object, Optional<Layout>> LAYOUTS = new WeakHashMap<>();
    private static Object model;

    /** Body whose skin is being drawn; null afterwards. */
    public static void body(Object baked) {
        model = baked;
    }

    private static Layout layout() throws ReflectiveOperationException {
        if (model == null) return null;
        Optional<Layout> known = LAYOUTS.get(model);
        if (known == null) LAYOUTS.put(model, known = Optional.ofNullable(measure(model)));
        return known.orElse(null);
    }

    /** Boxes of a GeckoLib model, turned ones left aside. */
    private static Layout measure(Object model) throws ReflectiveOperationException {
        List<Layout.Box> boxes = new ArrayList<>();
        for (Motif.Region region : Motif.Region.values()) {
            Object bone = ((Optional<?>) Reflect.method(model.getClass(), "getBone", String.class).invoke(model, region == Motif.Region.TORSO ? "body"
                    : region.name().toLowerCase(java.util.Locale.ROOT))).orElse(null);
            if (bone != null) for (Object cube : (List<?>) Reflect.call(bone, "getCubes")) {
                Vec3 turned = (Vec3) Reflect.call(cube, "rotation");
                if (turned.lengthSqr() > 1e-6) continue;
                float[] low = {99, 99, 99}, high = {-99, -99, -99};
                List<Layout.Side> sides = new ArrayList<>();
                for (Object quad : (Object[]) Reflect.call(cube, "quads")) {
                    if (quad == null) continue;
                    Object[] vertices = (Object[]) Reflect.call(quad, "vertices");
                    float[] corners = new float[vertices.length * 5];
                    for (int i = 0; i < vertices.length; i++) {
                        Vector3f at = (Vector3f) Reflect.call(vertices[i], "position");
                        for (int axis = 0; axis < 3; axis++) {
                            corners[i * 5 + axis] = at.get(axis);
                            low[axis] = Math.min(low[axis], at.get(axis));
                            high[axis] = Math.max(high[axis], at.get(axis));
                        }
                        corners[i * 5 + 3] = (float) Reflect.call(vertices[i], "texU");
                        corners[i * 5 + 4] = (float) Reflect.call(vertices[i], "texV");
                    }
                    Vector3f normal = (Vector3f) Reflect.call(quad, "normal");
                    sides.add(new Layout.Side(normal.x(), normal.z(), corners));
                }
                if (high[0] - low[0] > 0.01f && high[1] - low[1] > 0.01f && high[2] - low[2] > 0.01f)
                    boxes.add(new Layout.Box(region, low[0], low[1], low[2], high[0], high[1], high[2], sides));
            }
        }
        float arms = 0;
        for (Layout.Box box : boxes) arms += box.region() == Motif.Region.LEFT_ARM ? box.x0() + box.x1() : box.region() == Motif.Region.RIGHT_ARM
                ? -box.x0() - box.x1() : 0;
        Object properties = Reflect.call(model, "properties");
        return Layout.of(boxes, arms > 0, (int) Math.round((double) Reflect.call(properties, "textureWidth") / 64));
    }

    // ------------------------------------------------------------------ height and width

    /** Bones changed for the player being drawn: the model is shared by all those who have this body. */
    private static final List<Runnable> UNDO = new ArrayList<>();

    /** After the size of the form, feet on the ground. Never for the first person view, whose eyes would move. */
    public static void size(Object renderer, Player player, PoseStack pose) {
        if (broken) return;
        BodyLook look = Bodies.of(player);
        if (look == null || look.tall == 100 && look.wide == 100 || renderer.getClass().getSimpleName().startsWith("DMZPOV")) return;
        float tall = look.tall / 100f, wide = look.wide / 100f;
        pose.scale(tall * wide, tall, tall * wide);
    }

    /** Once the body is posed. The head keeps most of its shape, whatever the width of the body; the arms follow the shoulders. */
    public static void posed(Object model, Player player) {
        over();
        if (broken) return;
        BodyLook look = Bodies.of(player);
        if (look == null || look.wide == 100 && look.shoulders == 100) return;
        try {
            Object bones = Reflect.method(model.getClass(), "getAnimationProcessor").invoke(model);
            float head = (float) Math.pow(look.wide / 100.0, -0.7), chest = look.shoulders / 100f;
            stretch(bones, "head", head, head);
            if (chest == 1) return;
            stretch(bones, "body", chest, 1);
            for (String kept : KEPT) stretch(bones, kept, 1 / chest, 1);
            for (String arm : ARMS) {
                Object bone = bone(bones, arm);
                if (bone == null) continue;
                float side = (float) Reflect.call(bone, "getPivotX"), before = (float) Reflect.call(bone, "getPosX");
                // The arm turns around a point one pixel away from the chest.
                float out = (Math.abs(side) - 1) * (chest - 1);
                set(bone, "setPosX", before - Math.signum(side) * out);
                UNDO.add(() -> set(bone, "setPosX", before));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
    }

    public static void over() {
        if (UNDO.isEmpty()) return;
        UNDO.forEach(Runnable::run);
        UNDO.clear();
    }

    /** On the chest, but not as wide as it. */
    private static final String[] KEPT = {"tail1", "angel_halo"}, ARMS = {"right_arm", "left_arm"};

    private static Object bone(Object bones, String name) throws ReflectiveOperationException {
        return Reflect.method(bones.getClass(), "getBone", String.class).invoke(bones, name);
    }

    private static void stretch(Object bones, String name, float x, float z) throws ReflectiveOperationException {
        Object bone = bone(bones, name);
        if (bone == null) return;
        float oldX = (float) Reflect.call(bone, "getScaleX"), oldZ = (float) Reflect.call(bone, "getScaleZ");
        set(bone, "setScaleX", oldX * x);
        set(bone, "setScaleZ", oldZ * z);
        UNDO.add(() -> {
            set(bone, "setScaleX", oldX);
            set(bone, "setScaleZ", oldZ);
        });
    }

    private static void set(Object bone, String setter, float value) {
        try {
            Reflect.method(bone.getClass(), setter, float.class).invoke(bone, value);
        } catch (ReflectiveOperationException e) {
            failed(e);
        }
    }

    // ------------------------------------------------------------------ beard

    private static final class Mesh {
        private List<Lock> own;
        private float[] near, far;
    }

    private static final Map<BodyLook, Mesh> MESHES = new WeakHashMap<>();
    private static final Matrix4f POSE = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();
    private static AbstractClientPlayer head;
    /** Place of the head on the screen, for the pages that come closer to it or that move the locks: kept while watched is set. */
    static boolean watched, stiff;
    static final Matrix4f SEEN = new Matrix4f();
    /** Lock being edited, shown in another color on the player's own character; -1 for none. */
    static int picked = -1;

    /** The head has just been placed. */
    public static void head(AbstractClientPlayer player, PoseStack pose) {
        head = null;
        if (watched) SEEN.set(pose.last().pose());
        if (broken || Bodies.of(player) == null) return;
        POSE.set(pose.last().pose());
        NORMAL.set(pose.last().normal());
        head = player;
    }

    /** After the body. hairs: layer that decides whether the head shows its hair (helmet, first person, invisible). */
    public static void beard(Object hairs, AbstractClientPlayer player, MultiBufferSource buffers, RenderType after, int light, int overlay) {
        if (head != player) return;
        head = null;
        BodyLook look = Bodies.of(player);
        if (look == null || look.beard <= Beard.STUBBLE && look.moustache == 0 || player.isSpectator()) return;
        Minecraft mc = Minecraft.getInstance();
        double away = mc.screen != null || player == mc.player ? 0 : player.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition());
        if (away > GONE * GONE) return;
        try {
            if (!(boolean) Reflect.method(hairs.getClass(), "shouldRenderHair", AbstractClientPlayer.class).invoke(hairs, player)) return;
            Object sheet = Reflect.call(Reflect.stats(player), "getCharacter");
            if (ape(sheet)) return;
            float[] color = color(player, sheet, look);
            VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(HAIR));
            // In their page, the locks stay where the mouse takes them.
            float[] sway = stiff ? null : sway(player, away);
            List<Lock> own = look.beard == Beard.OWN ? Bodies.beard(player) : List.of();
            if (picked >= 0 && picked < own.size() && MenuTwin.real(player) == mc.player) {
                List<Lock> others = new ArrayList<>(own);
                List<Lock> one = List.of(others.remove(picked));
                emit(to, Beard.shape(Beard.OWN, 0, others, look.length, look.volume, false), color, sway, light, overlay);
                emit(to, Beard.shape(Beard.OWN, 0, one, look.length, look.volume, false), new float[]{1, 0.55f, 0.1f}, sway, light, overlay);
            } else emit(to, mesh(look, own, away > FAR * FAR), color, sway, light, overlay);
            // The layers that follow write in the buffer they already have.
            buffers.getBuffer(after);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
    }

    private static final Map<Player, Moving> MOVING = new WeakHashMap<>();
    private static final float[] SWAY = new float[Sway.GROUPS * 3], REST = new float[3];

    private static final class Moving {
        private final Sway sway = new Sway();
        private long last;
    }

    /** Movement of the locks now, with the setting of the hair of DragonMineZ; null for a still beard. */
    private static float[] sway(Player player, double away) {
        try {
            return still ? null : moved(player, away);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            still = true;
            ZenkaiSMPUtilities.LOGGER.warn("Beards no longer move, DragonMineZ changed", e);
            return null;
        }
    }

    private static boolean still;

    private static float[] moved(Player player, double away) throws ReflectiveOperationException {
        if (away >= FAR * FAR || "OFF".equals(Reflect.call(Class.forName("com.dragonminez.common.config.ConfigManager").getMethod("getUserConfig")
                .invoke(null), "getHairPhysicsQuality"))) return null;
        Moving moving = MOVING.computeIfAbsent(player, key -> new Moving());
        long now = System.nanoTime();
        Matrix4f view = RenderSystem.getProjectionMatrix();
        // The menus and the shadows of a shader have no perspective: they show the movement of the last image.
        if (view.m23() != 0 && view.m33() == 0 && now - moving.last > 1_000_000) {
            Matrix3f back = new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
            double[] axes = new double[9];
            Vector3f to = new Vector3f();
            for (int axis = 0; axis < 3; axis++) {
                back.transform(to.set(POSE.get(axis, 0), POSE.get(axis, 1), POSE.get(axis, 2))).normalize();
                for (int i = 0; i < 3; i++) axes[axis * 3 + i] = to.get(i);
            }
            back.transform(to.set(POSE.m30(), POSE.m31(), POSE.m32()));
            Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            moving.sway.step(eye.x + to.x, eye.y + to.y, eye.z + to.z, axes, (now - moving.last) / 1e9);
            moving.last = now;
        }
        Object status = Reflect.call(Reflect.stats(player), "getStatus");
        boolean wild = (boolean) Reflect.call(status, "isChargingKi") || (boolean) Reflect.call(status, "isAuraActive")
                || (boolean) Reflect.call(status, "isPermanentAura");
        float share = (float) Math.min(1, (FAR - Math.sqrt(away)) / (FAR - STILL));
        Sway.groups(now - moving.last < 200_000_000 ? moving.sway.lean : REST, now / 1e9 % 10000 + player.getId(), wild, share, SWAY);
        return SWAY;
    }

    private static float[] mesh(BodyLook look, List<Lock> own, boolean far) {
        Mesh mesh = MESHES.computeIfAbsent(look, key -> new Mesh());
        if (mesh.own != own) {
            mesh.own = own;
            mesh.near = mesh.far = null;
        }
        if (far) return mesh.far != null ? mesh.far : (mesh.far = Beard.shape(look.beard, look.moustache, own, look.length, look.volume, true));
        return mesh.near != null ? mesh.near : (mesh.near = Beard.shape(look.beard, look.moustache, own, look.length, look.volume, false));
    }

    private static void emit(VertexConsumer to, float[] shape, float[] color, float[] sway, int light, int overlay) {
        if (shape.length > 0) BeardWork.draw(to, shape, POSE, NORMAL, color, sway, light, overlay);
    }

    /** The color chosen for the beard; otherwise the one of the hair now, transformation included. */
    private static float[] color(Player player, Object sheet, BodyLook look) throws ReflectiveOperationException {
        int rgb = look.beardColor;
        if (rgb >= 0) return new float[]{(rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f};
        // Bald characters publish nothing.
        float[] hair = (float[]) Reflect.method(Class.forName("com.dragonminez.client.render.hair.HairStyleResolver"), "getPublishedBaseColor",
                int.class, long.class).invoke(null, player.getId(), player.level().getGameTime());
        if (hair != null && hair.length > 2) return hair;
        Object form = (boolean) Reflect.call(sheet, "hasActiveForm") ? Reflect.call(sheet, "getActiveFormData") : null;
        hair = form == null ? null : (float[]) Reflect.call(form, "getRgbHairColor");
        if (hair == null) hair = (float[]) Reflect.call(sheet, "getRgbHairColor");
        return hair == null || hair.length < 3 ? WHITE : hair;
    }
}
