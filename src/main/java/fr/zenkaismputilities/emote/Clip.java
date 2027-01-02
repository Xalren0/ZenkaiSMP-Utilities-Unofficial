package fr.zenkaismputilities.emote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One animation in the Bedrock format, the one of DragonMineZ: ours, and those of the server, read from its own files. Any moment can be
 * asked, in any order, which is what the slider of photo mode needs.
 */
public final class Clip {
    /** What an animation changes on a part of the body: degrees, sixteenths of a block, and size. */
    public static final int TURN = 0, MOVE = 1, SIZE = 2;
    private static final String[] NAMES = {"rotation", "position", "scale"};

    private record Key(double time, Molang.Value[] before, Molang.Value[] after, String easing) {}

    private final Map<String, Key[][]> bones = new HashMap<>();
    /** Movement that starts and stops gently between two poses: our own animations. */
    private final boolean smooth;
    public final double length;

    private Clip(JsonObject from) {
        smooth = from.has("smooth") && from.get("smooth").getAsBoolean();
        double last = 0;
        if (from.has("bones")) for (Map.Entry<String, JsonElement> bone : from.getAsJsonObject("bones").entrySet()) {
            Key[][] channels = new Key[NAMES.length][];
            for (int i = 0; i < NAMES.length; i++) {
                JsonElement channel = bone.getValue().getAsJsonObject().get(NAMES[i]);
                if (channel == null) continue;
                channels[i] = keys(channel);
                if (channels[i].length > 0) last = Math.max(last, channels[i][channels[i].length - 1].time);
            }
            bones.put(bone.getKey(), channels);
        }
        length = from.has("animation_length") ? from.get("animation_length").getAsDouble() : last;
    }

    /** All the animations of a file. */
    public static Map<String, Clip> read(JsonObject file) {
        Map<String, Clip> clips = new HashMap<>();
        for (Map.Entry<String, JsonElement> one : file.getAsJsonObject("animations").entrySet()) {
            clips.put(one.getKey(), new Clip(one.getValue().getAsJsonObject()));
        }
        return clips;
    }

    private static Key[] keys(JsonElement channel) {
        if (!channel.isJsonObject() || channel.getAsJsonObject().has("vector")) {
            Molang.Value[] value = vector(channel);
            return new Key[]{new Key(0, value, value, "")};
        }
        List<Key> keys = new ArrayList<>();
        for (Map.Entry<String, JsonElement> key : channel.getAsJsonObject().entrySet()) {
            double time;
            try {
                time = Double.parseDouble(key.getKey());
            } catch (NumberFormatException e) {
                continue;
            }
            JsonElement value = key.getValue();
            JsonObject split = value.isJsonObject() ? value.getAsJsonObject() : null;
            Molang.Value[] after = vector(split != null && split.has("post") ? split.get("post") : value);
            Molang.Value[] before = split != null && split.has("pre") ? vector(split.get("pre")) : after;
            keys.add(new Key(time, before, after, split != null && split.has("easing") ? split.get("easing").getAsString() : ""));
        }
        keys.sort(Comparator.comparingDouble(Key::time));
        return keys.toArray(new Key[0]);
    }

    private static Molang.Value[] vector(JsonElement from) {
        if (from.isJsonObject()) from = from.getAsJsonObject().get("vector");
        Molang.Value[] value = new Molang.Value[3];
        JsonArray array = from != null && from.isJsonArray() ? from.getAsJsonArray() : null;
        for (int i = 0; i < 3; i++) value[i] = number(array == null ? from : array.get(Math.min(i, array.size() - 1)));
        return value;
    }

    private static Molang.Value number(JsonElement from) {
        if (from == null || !from.isJsonPrimitive()) return time -> 0;
        JsonPrimitive value = from.getAsJsonPrimitive();
        if (!value.isNumber()) return Molang.read(value.getAsString());
        double number = value.getAsDouble();
        return time -> number;
    }

    public Collection<String> parts() {
        return bones.keySet();
    }

    /** Writes the value of this part at this moment, and says whether the animation touches it. */
    public boolean sample(String bone, int channel, double time, float[] out) {
        Key[][] channels = bones.get(bone);
        Key[] keys = channels == null ? null : channels[channel];
        if (keys == null || keys.length == 0) return false;
        int next = 0;
        while (next < keys.length && keys[next].time <= time) next++;
        Key from = keys[Math.max(0, next - 1)], to = keys[Math.min(next, keys.length - 1)];
        double part = to.time > from.time ? ease(to.easing, (time - from.time) / (to.time - from.time)) : 0;
        part = Math.max(0, Math.min(1, part));
        for (int i = 0; i < 3; i++) {
            double a = (next == 0 ? from.before : from.after)[i].at(time), b = to.before[i].at(time);
            out[i] = (float) (a + (b - a) * (to == from ? 0 : part));
        }
        return true;
    }

    private double ease(String easing, double part) {
        if (smooth) return part * part * (3 - 2 * part);
        return switch (easing) {
            case "easeInQuad" -> part * part;
            case "easeInCubic" -> part * part * part;
            default -> part;
        };
    }
}
