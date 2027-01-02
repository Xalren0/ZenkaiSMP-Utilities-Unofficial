package fr.zenkaismputilities.emote;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.Test;

public class ClipTest {
    private static Map<String, Clip> read(String json) {
        return Clip.read(JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    public void goesFromOneKeyToTheNext() {
        Clip clip = read("{\"animations\":{\"a\":{\"animation_length\":2,\"bones\":{\"head\":{\"rotation\":"
                + "{\"0\":[0,0,0],\"2\":[10,20,-30]}}}}}}").get("a");
        float[] out = new float[3];
        assertEquals(2, clip.length, 1e-6);
        assertTrue(clip.sample("head", Clip.TURN, 1, out));
        assertArrayEquals(new float[]{5, 10, -15}, out, 1e-4f);
        assertTrue(clip.sample("head", Clip.TURN, 9, out));
        assertArrayEquals(new float[]{10, 20, -30}, out, 1e-4f);
        assertFalse(clip.sample("body", Clip.TURN, 1, out));
    }

    /** A loop that does not end where it started would jump at each turn. */
    @Test
    public void everyEmoteHasItsDrawingAndEveryLoopCloses() throws Exception {
        Map<String, Clip> clips;
        try (Reader in = new InputStreamReader(ClipTest.class.getResourceAsStream("/assets/zenkaismp_utilities/emotes/emotes.json"),
                StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
            clips = Clip.read(json);
        }
        float[] start = new float[3], end = new float[3];
        for (Emote emote : EmoteList.all()) {
            if (emote.attack() || emote.server() != null) continue;
            Clip clip = clips.get(emote.key());
            assertTrue(emote.key(), clip != null && clip.length > 0);
            if (emote.loop()) for (String part : clip.parts()) for (int channel : new int[]{Clip.TURN, Clip.MOVE}) {
                if (!clip.sample(part, channel, 0, start)) continue;
                clip.sample(part, channel, clip.length, end);
                assertArrayEquals(emote.key() + " " + part, start, end, 0.01f);
            }
        }
    }
}
