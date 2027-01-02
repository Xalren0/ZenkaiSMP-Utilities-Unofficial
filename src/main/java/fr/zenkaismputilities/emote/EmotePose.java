package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.wardrobe.Preview;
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
        try {
            // An emote takes its place, even with the time stopped.
            if (stance != null) pose(model, stance.emote, stance.time, (float) (stance.weight * (act == null ? 1 : 1 - act.weight)), 1);
            if (tried == null && act == null) return;
            if (act == null) pose(model, tried, triedAt, 1, 1);
            else pose(model, act.emote, act.time, (float) act.weight, act.emote.floor() ? 1
                    : EmoteLogic.legs(player.walkAnimation.speed(Minecraft.getInstance().getFrameTime()), DmzPlayer.flying(player)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Emotes: the body of DragonMineZ changed", e);
        }
    }

    private static void pose(Object model, Emote emote, double time, float weight, float legs) throws ReflectiveOperationException {
        Object bones = Reflect.call(model, "getAnimationProcessor");
        var find = Reflect.method(bones.getClass(), "getBone", String.class);
        for (String part : emote.parts()) {
            if (!(find.invoke(bones, part) instanceof Bone bone)) continue;
            boolean low = part.equals("root") || part.endsWith("_leg");
            float much = low ? weight * legs : weight;
            // The head keeps looking where the player looks, and a body that leans in flight still leans.
            boolean over = part.equals("head") || !emote.floor() && (part.equals("waist") || part.equals("root"));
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
