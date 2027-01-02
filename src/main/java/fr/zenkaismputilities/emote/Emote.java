package fr.zenkaismputilities.emote;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * One emote. Its number is what the other players of the mod hear: it never changes, and a removed one is never given again.
 *
 * @param key   name used by the command and in the animation file
 * @param floor the whole body takes the pose: walking ends it. Otherwise the legs go on with what the player does
 * @param server animation of the server it plays, or null when it is ours or an attack
 * @param stunt attack of the server that is shown with it, or null. Only its picture: nothing is sent, nobody is hit
 */
public record Emote(int id, String key, Supplier<String> name, String icon, boolean loop, boolean floor,
        String server, Stunt stunt) {
    /** Seconds to go from the charge to the release. */
    private static final double RELEASE = 0.12;
    /** One turn of a pose that has no length of its own: its breathing starts again there without a jump. */
    private static final double POSE = 6;

    public boolean attack() {
        return stunt != null;
    }

    private Clip clip() {
        if (stunt != null) return Clips.server(stunt.cast());
        return server == null ? Clips.ours(key) : Clips.server(server);
    }

    /** False when the server no longer has this animation. */
    public boolean known() {
        return clip() != null && (stunt == null || stunt.fire() == null || Clips.server(stunt.fire()) != null);
    }

    /** Length in seconds; one turn for an emote that loops. */
    public double length() {
        if (stunt != null) return stunt.length();
        Clip clip = clip();
        return clip == null ? 0 : clip.length <= 0 ? POSE : clip.length;
    }

    Collection<String> parts() {
        Clip clip = clip();
        if (clip == null) return Set.of();
        Clip after = stunt == null || stunt.fire() == null ? null : Clips.server(stunt.fire());
        if (after == null) return clip.parts();
        Set<String> all = new LinkedHashSet<>(clip.parts());
        all.addAll(after.parts());
        return all;
    }

    /** Pose of this part at this moment, in degrees or sixteenths of a block. False when the emote does not touch it. */
    boolean pose(String part, int channel, double time, float[] out) {
        Clip clip = clip();
        if (clip == null) return false;
        if (stunt == null) return clip.sample(part, channel, EmoteLogic.within(time, length(), loop), out);
        double release = stunt.castTicks() / 20;
        Clip after = stunt.fire() == null ? null : Clips.server(stunt.fire());
        if (after == null || time < release) return clip.sample(part, channel, time, out);
        boolean found = after.sample(part, channel, time - release, out);
        double late = (time - release) / RELEASE;
        if (late >= 1) return found;
        if (!found) out[0] = out[1] = out[2] = 0;
        float x = out[0], y = out[1], z = out[2];
        boolean held = clip.sample(part, channel, release, out);
        if (!held) out[0] = out[1] = out[2] = 0;
        out[0] += (float) ((x - out[0]) * late);
        out[1] += (float) ((y - out[1]) * late);
        out[2] += (float) ((z - out[2]) * late);
        return found || held;
    }
}
