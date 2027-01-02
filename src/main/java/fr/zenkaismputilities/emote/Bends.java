package fr.zenkaismputilities.emote;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.render.fast.CubeShape;
import fr.zenkaismputilities.render.fast.FastCubes;
import fr.zenkaismputilities.wardrobe.LimbLogic;
import java.util.Map;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Elbows and knees of the emotes. The bodies of DragonMineZ have arms and legs in one piece: everything drawn on a limb goes through
 * {@link BentVertices}, and what is held follows the hand. Nothing happens here for a player without a bent limb.
 */
public final class Bends {
    private Bends() {}

    /** Usual middle of a limb, when the part being drawn has nothing at that place: sixteenths of a block, x counted to the right. */
    private static final float[][] USUAL = {{6, 18}, {-6, 18}, {1.9f, 6}, {-1.9f, 6}};
    private static final int OTHER = -1;
    /** Limb of each bone, found from its parents. */
    private static final Map<Object, Integer> LIMBS = new MapMaker().weakKeys().makeMap();
    /** Middle of the limbs of each model. */
    private static final Map<Object, Vec3> MIDDLES = new MapMaker().weakKeys().makeMap();

    /** The player being drawn: how much each limb bends, null for a straight one. Null as a whole: no bent limb. */
    private static float[][] now;
    private static BendLogic[] joints = new BendLogic[LimbLogic.COUNT];
    /** Where each bent limb is, for the coat drawn after the body. */
    private static final Matrix4f[] PLACES = new Matrix4f[LimbLogic.COUNT];
    private static boolean broken;

    /** What was being drawn before a player. */
    public record Before(float[][] now, BendLogic[] joints) {}

    public static Before player(AbstractClientPlayer player) {
        Before before = new Before(now, joints);
        now = broken || player == null ? null : EmotePose.bends(player);
        if (now != null) joints = new BendLogic[LimbLogic.COUNT];
        for (int i = 0; i < PLACES.length; i++) PLACES[i] = null;
        return before;
    }

    public static void restore(Before before) {
        now = before == null ? null : before.now;
        joints = before == null ? new BendLogic[LimbLogic.COUNT] : before.joints;
    }

    /** Joint of the limb this bone belongs to. Null: nothing bends there. */
    private static BendLogic joint(Object bone) {
        if (now == null) return null;
        try {
            int limb = limb(bone);
            return limb == OTHER || now[limb] == null ? null : joint(bone, limb);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            now = null;
            ZenkaiSMPUtilities.LOGGER.warn("Elbows and knees stay straight, the body changed", e);
            return null;
        }
    }

    private static int limb(Object bone) throws ReflectiveOperationException {
        Integer known = LIMBS.get(bone);
        if (known != null) return known;
        int limb = OTHER;
        for (Object up = bone; up != null && limb == OTHER; up = Reflect.call(up, "getParent"))
            limb = LimbLogic.limb((String) Reflect.call(up, "getName"));
        LIMBS.put(bone, limb);
        return limb;
    }

    private static BendLogic joint(Object bone, int limb) throws ReflectiveOperationException {
        if (joints[limb] != null) return joints[limb];
        // The body comes first, so its own limb gives the joint to all that is drawn over it.
        Vec3 middle = MIDDLES.get(bone);
        if (middle == null) {
            CubeShape shape = LimbLogic.limb((String) Reflect.call(bone, "getName")) == limb ? FastCubes.copy(bone) : null;
            middle = shape == null || shape.quads == 0
                    ? new Vec3(USUAL[limb][0] / 16, USUAL[limb][1] / 16, 0) : middle(shape);
            MIDDLES.put(bone, middle);
        }
        return joints[limb] = new BendLogic((float) middle.x, (float) middle.y, (float) middle.z, now[limb][0], now[limb][1]);
    }

    private static Vec3 middle(CubeShape shape) {
        Vector3f low = new Vector3f(Float.MAX_VALUE), high = new Vector3f(-Float.MAX_VALUE), point = new Vector3f();
        for (CubeShape.Cube cube : shape.cubes) {
            Matrix4f turn = new Matrix4f().translate(cube.px(), cube.py(), cube.pz());
            for (Quaternionf by : new Quaternionf[]{cube.z(), cube.y(), cube.x()}) if (by != null) turn.rotate(by);
            turn.translate(cube.ax(), cube.ay(), cube.az());
            for (int k = 0; k < cube.points().length; k += LimbLogic.SIZE) {
                turn.transformPosition(point.set(cube.points()[k], cube.points()[k + 1], cube.points()[k + 2]));
                low.min(point);
                high.max(point);
            }
        }
        low.add(high).mul(0.5f);
        return new Vec3(low.x, low.y, low.z);
    }

    // ------------------------------------------------------------------ what is drawn

    /** Buffer for the cubes of this bone, or null when they stay straight. */
    public static VertexConsumer cubes(Object bone, PoseStack stack, VertexConsumer to) {
        if (now == null || to instanceof BentVertices) return null;
        BendLogic joint = joint(bone);
        return joint == null ? null : new BentVertices(to, joint, stack.last().pose());
    }

    /** Buffers for what is worn on this bone: armour, sleeves. */
    public static MultiBufferSource worn(Object bone, PoseStack stack, MultiBufferSource buffers) {
        BendLogic joint = held(bone) ? null : joint(bone);
        if (joint == null) return buffers;
        Matrix4f pose = new Matrix4f(stack.last().pose());
        try {
            PLACES[limb(bone)] = pose;
        } catch (ReflectiveOperationException e) {
            return buffers;
        }
        return type -> type.mode() == VertexFormat.Mode.QUADS
                ? new BentVertices(buffers.getBuffer(type), joint, pose) : buffers.getBuffer(type);
    }

    private static boolean held(Object bone) {
        try {
            return now != null && ((String) Reflect.call(bone, "getName")).endsWith("_hand_item");
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** What is in the hand goes where the forearm goes. True: the stack must be given back with a pop. */
    public static boolean hold(Object bone, PoseStack stack) {
        return held(bone) && follow(bone, stack);
    }

    /** Same for a weapon of ki, drawn from the arm itself. */
    public static boolean follow(Object bone, PoseStack stack) {
        BendLogic joint = joint(bone);
        if (joint == null) return false;
        stack.pushPose();
        stack.translate(joint.x(), joint.y(), joint.z());
        stack.mulPose(new Quaternionf().rotationAxis(joint.angle(), joint.axisX(), 0, joint.axisZ()));
        stack.translate(-joint.x(), -joint.y(), -joint.z());
        return true;
    }

    /** Face of a long coat, which draws its sleeves by itself: they are recognised by their direction. */
    public static VertexConsumer coat(PoseStack.Pose pose, VertexConsumer to) {
        if (now == null) return to;
        for (int limb = 0; limb < PLACES.length; limb++)
            if (PLACES[limb] != null && joints[limb] != null && along(pose.pose(), PLACES[limb]))
                return new BentVertices(to, joints[limb], PLACES[limb]);
        return to;
    }

    private static boolean along(Matrix4f one, Matrix4f other) {
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (int axis = 1; axis < 3; axis++)
            if (Math.abs(one.getColumn(axis, a).normalize().dot(other.getColumn(axis, b).normalize())) < 0.9999f) return false;
        return true;
    }
}
