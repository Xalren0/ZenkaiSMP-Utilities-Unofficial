package fr.zenkaismputilities.core;

import fr.zenkaismputilities.camera.CameraMath;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.menu.SearchLogic;
import fr.zenkaismputilities.render.fast.SortLogic;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

/** Versions, search, keys, camera and layer sort. */
public class CoreLogicTest {
    @Test
    public void versions() {
        assertTrue(NewsLogic.compare("1.10", "1.9") > 0);
        assertEquals(0, NewsLogic.compare("1.4", "1.4.0"));
        assertTrue(NewsLogic.isNew("2.3.8", "2.3.7", "2.3.8"));
        assertFalse(NewsLogic.isNew("2.3.9", "2.3.7", "2.3.8"));
        assertFalse(NewsLogic.isNew("2.3.7", "2.3.7", "2.3.8"));
        assertEquals("2.4", NewsLogic.from("2.4", "2.4.1"));
        assertTrue(NewsLogic.isNew("2.4.1", "2.4", "2.4.1"));
        assertTrue(NewsLogic.fromCurse("2.4") && NewsLogic.fromCurse("2.4.0"));
        assertFalse(NewsLogic.fromCurse("2.4.1") || NewsLogic.fromCurse("2.3.8"));
        assertEquals("2.3.8", NewsLogic.from("2.3.8", "2.4.1"));
        assertEquals("2.3.6", NewsLogic.from("2.5", "2.4.1"));
        // From 2.4.1 to 2.4.2: only 2.4.2.
        assertEquals("2.4.1", NewsLogic.from("2.4.1", "2.4.2"));
        assertTrue(NewsLogic.isNew("2.5", "2.4.2", "2.5") && !NewsLogic.isNew("2.4.2", "2.4.2", "2.5"));
        assertTrue(NewsLogic.isNew("2.4.2", "2.4.1", "2.4.2") && !NewsLogic.isNew("2.4.1", "2.4.1", "2.4.2"));
        for (String bad : new String[]{null, "", "1.", "v2", "1..2"}) assertFalse(bad, NewsLogic.valid(bad));
        assertEquals(List.of(new NewsLogic.Piece(' ', "a "), new NewsLogic.Piece('*', "b"), new NewsLogic.Piece(' ', " _c "),
                new NewsLogic.Piece('(', "(d)")),
                NewsLogic.pieces("a *b* _c (d)"));
        assertEquals("One.", NewsLogic.first("One. Two."));
    }

    @Test
    public void search() {
        assertEquals(3, SearchLogic.score("came", "Caméra", ""));
        assertEquals(2, SearchLogic.score("libre camera", "Caméra libre", ""));
        assertEquals(1, SearchLogic.score("camera touche", "Caméra", "Change la touche"));
        assertEquals(0, SearchLogic.score("xyz", "Caméra", "libre"));
        assertEquals(0, SearchLogic.score("  ", "Caméra", ""));
    }

    @Test
    public void keys() {
        assertTrue(KeyLogic.on(-1, "fr", "fr_fr") && KeyLogic.on(1, "en", "en_us"));
        assertFalse(KeyLogic.on(-1, "fr", "fr_ca") || KeyLogic.on(0, "fr", "fr_fr"));
        java.util.function.IntFunction<String> azerty = key -> key == 'W' ? "z" : key == 'A' ? "q" : String.valueOf((char) key);
        assertEquals("Use ZQSD to move", KeyLogic.sentence("Use WASD to move", azerty));
        assertEquals("Press Q and D", KeyLogic.sentence("Press A and D", azerty));
        assertEquals("SPACE", KeyLogic.letter("SPACE", azerty));
        assertNull(KeyLogic.sentence(null, azerty));
    }

    @Test
    public void camera() {
        assertEquals(1, CameraMath.tanHalf(90), 1e-9);
        assertEquals(4, CameraMath.verticalOffset(1, 4, 90, 0, 0), 1e-9);
        assertEquals(8, CameraMath.sideOffset(1, 4, 90, 2, 0), 1e-9);
        assertTrue("never upside down", CameraMath.verticalOffset(1, 0, 90, 0, -5) > 0);
    }

    @Test
    public void layersKeepEveryPlace() {
        Random random = new Random(1);
        for (int turn = 0; turn < 50; turn++) {
            int n = 2 + random.nextInt(8);
            int[][] targets = new int[n][], weights = new int[n][];
            for (int v = 0; v < n; v++) {
                int from = v;
                targets[v] = random.ints(0, n).distinct().limit(n).filter(t -> t != from && random.nextInt(3) == 0).toArray();
                weights[v] = random.ints(targets[v].length, 1, 5).toArray();
            }
            // A start from which the whole graph is reachable: this is always the case with Oculus.
            targets[0] = java.util.stream.IntStream.range(1, n).toArray();
            weights[0] = random.ints(n - 1, 1, 5).toArray();
            int[] order = SortLogic.order(targets, weights);
            assertTrue(order.length > 0 && java.util.stream.IntStream.of(order).distinct().count() == order.length);
            assertArrayEquals(order, SortLogic.order(targets, weights));
        }
    }
}
