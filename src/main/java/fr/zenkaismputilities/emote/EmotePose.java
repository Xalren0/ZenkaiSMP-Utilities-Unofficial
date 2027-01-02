package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.wardrobe.Preview;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

/** Puts the pose of the emote on the body of DragonMineZ, over its own animation: walking, breathing and looking around go on. */
public final class EmotePose {
    private EmotePose() {}

    /** A bone of GeckoLib: turns in radians and moves in sixteenths of a block, on x, y and z. */
    public interface Bone {
        void zenkaismp$read(float[] turn, float[] move);

        void zenkaismp$write(float[] turn, float[] move);
    }

    private static final float RAD = Mth.DEG_TO_RAD;
    /** Parts that DragonMineZ leans or moves back in flight. */
    private static final List<String> BODY = List.of("root", "waist", "body", "right_arm", "left_arm", "right_leg", "left_leg");
    /** In the clips only: x is how much the limb folds, y which way, from the front of an arm or the back of a leg. */
    private static final String[] JOINTS = {"right_forearm", "left_forearm", "right_shin", "left_shin"};
    private static final float[] VALUE = new float[3], ANGLES = new float[3], PLACE = new float[3];
    /** Emote tried on the character of the menu, which is the same player as the one in the world. */
    private static Emote tried;
    private static double triedAt;
    private static boolean broken;

    /** The character drawn until the next call does this emote. Null: the real one again. */
    static void tried(Emote emote, double time) {
        tried = emote;
        triedAt = time;
    }

    /** Called once per drawn player, when its own pose is ready. */
    public static void apply(Object model, AbstractClientPlayer player) {
        if (broken) return;
        EmotePlay.Act act = tried == null ? EmotePlay.of(player) : null;
        // In the menus that show the character, arms in front would hide the outfit.
        EmotePlay.Act stance = tried == null && !Preview.drawing() ? Stance.of(player) : null;
        if (tried == null && act == null && stance == null) return;
        boolean flying = DmzPlayer.flying(player);
        try {
            // An emote takes its place, even with the time stopped.
            if (stance != null) {
                float much = (float) (stance.weight * (act == null ? 1 : 1 - act.weight));
                if (flying) straighten(model, much);
                pose(model, stance.emote, stance.time, much, 1, flying);
            }
            if (tried == null && act == null) return;
            if (act == null) {
                pose(model, tried, triedAt, 1, 1, false);
                return;
            }
            boolean floor = act.emote.floor();
            if (flying && floor) straighten(model, (float) act.weight);
            pose(model, act.emote, act.time, (float) act.weight, legs(act.emote, player), false);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Emotes: the body of DragonMineZ changed", e);
        }
    }

    /** Elbows and knees, in the order of the limbs: degrees to the front and to the left. Null: all straight. */
    static float[][] bends(AbstractClientPlayer player) {
        if (broken) return null;
        EmotePlay.Act act = tried == null ? EmotePlay.of(player) : null;
        EmotePlay.Act stance = tried == null && !Preview.drawing() ? Stance.of(player) : null;
        if (tried == null && act == null && stance == null) return null;
        float[][] all = new float[JOINTS.length][2];
        if (tried != null) bend(all, tried, triedAt, 1, 1);
        if (stance != null) bend(all, stance.emote, stance.time, (float) (stance.weight * (act == null ? 1 : 1 - act.weight)), 1);
        if (act != null) bend(all, act.emote, act.time, (float) act.weight, legs(act.emote, player));
        boolean some = false;
        for (int i = 0; i < all.length; i++) {
            if (Math.hypot(all[i][0], all[i][1]) < 0.5) all[i] = null;
            some |= all[i] != null;
        }
        return some ? all : null;
    }

    private static void bend(float[][] all, Emote emote, double time, float weight, float legs) {
        for (int i = 0; i < JOINTS.length; i++) {
            if (!emote.pose(JOINTS[i], Clip.TURN, time, VALUE)) continue;
            boolean leg = i > 1;
            double much = leg ? -VALUE[0] : VALUE[0], way = VALUE[1] * RAD;
            blend(all[i], 0, (float) (much * Math.cos(way)), leg ? weight * legs : weight, false);
            blend(all[i], 1, (float) (much * Math.sin(way)), leg ? weight * legs : weight, false);
        }
    }

    private static float legs(Emote emote, AbstractClientPlayer player) {
        return emote.floor() ? 1
                : EmoteLogic.legs(player.walkAnimation.speed(Minecraft.getInstance().getFrameTime()), DmzPlayer.flying(player));
    }

    /** Flight leans the body and sends the legs back: a pose held in the air starts from a body standing straight. */
    private static void straighten(Object model, float much) throws ReflectiveOperationException {
        Object bones = Reflect.call(model, "getAnimationProcessor");
        var find = Reflect.method(bones.getClass(), "getBone", String.class);
        for (String part : BODY) {
            if (!(find.invoke(bones, part) instanceof Bone bone)) continue;
            bone.zenkaismp$read(ANGLES, PLACE);
            for (int i = 0; i < 3; i++) {
                blend(ANGLES, i, 0, much, false);
                blend(PLACE, i, 0, much, false);
            }
            bone.zenkaismp$write(ANGLES, PLACE);
        }
    }

    /** whole: the pose sets the trunk too, even when the emote only adds to it. */
    private static void pose(Object model, Emote emote, double time, float weight, float legs, boolean whole) throws ReflectiveOperationException {
        Object bones = Reflect.call(model, "getAnimationProcessor");
        var find = Reflect.method(bones.getClass(), "getBone", String.class);
        for (String part : emote.parts()) {
            if (!(find.invoke(bones, part) instanceof Bone bone)) continue;
            boolean low = part.equals("root") || part.endsWith("_leg");
            float much = low ? weight * legs : weight;
            // The head keeps looking where the player looks, and a body that leans in flight still leans.
            boolean over = part.equals("head") || !emote.floor() && !whole && (part.equals("waist") || part.equals("root"));
            bone.zenkaismp$read(ANGLES, PLACE);
            if (emote.pose(part, Clip.TURN, time, VALUE)) {
                blend(ANGLES, 0, -VALUE[0] * RAD, much, over);
                blend(ANGLES, 1, -VALUE[1] * RAD, much, over);
                blend(ANGLES, 2, VALUE[2] * RAD, much, over);
            }
            if (emote.pose(part, Clip.MOVE, time, VALUE)) for (int i = 0; i < 3; i++) blend(PLACE, i, VALUE[i], much, over);
            if (part.equals("root")) PLACE[1] += (float) Stunts.lift(emote, time) * 16 * weight;
            bone.zenkaismp$write(ANGLES, PLACE);
        }
    }

    private static void blend(float[] values, int at, float wanted, float much, boolean over) {
        values[at] += (over ? wanted : wanted - values[at]) * much;
    }
}
