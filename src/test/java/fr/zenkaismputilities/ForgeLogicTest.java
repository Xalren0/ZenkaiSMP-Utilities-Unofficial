package fr.zenkaismputilities;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ForgeLogicTest {
    private static final Map<String, String> BLOCKS = Map.of("iron", "iron_block", "gold", "gold_block");
    private static final List<ForgeLogic.Need> NEEDS = List.of(new ForgeLogic.Need("iron", 1152), new ForgeLogic.Need("gold", 100));

    @Test
    public void counts() {
        assertEquals(576, ForgeLogic.units("iron_block", 64, BLOCKS));
        assertEquals(64, ForgeLogic.units("iron", 64, BLOCKS));
        assertEquals("iron", ForgeLogic.serves("iron_block", NEEDS, BLOCKS));
        assertNull(ForgeLogic.serves("dirt", NEEDS, BLOCKS));
        assertEquals(2, ForgeLogic.possible(NEEDS, Map.of("iron", 2400, "gold", 900), 640));
        assertEquals(1, ForgeLogic.possible(NEEDS, Map.of("iron", 2400, "gold", 900), 1));
        assertEquals(0, ForgeLogic.possible(NEEDS, Map.of("iron", 2400), 640));
        assertEquals(0, ForgeLogic.possible(List.of(), Map.of(), 640));
    }

    @Test
    public void missingAndRoom() {
        assertEquals(new ForgeLogic.Need("gold", 90), ForgeLogic.missing(NEEDS, Map.of("iron", 1152, "gold", 10)));
        assertNull(ForgeLogic.missing(NEEDS, Map.of("iron", 1152, "gold", 100)));
        // Une clé : 128 blocs de fer (2 cases) et 12 blocs d'or (1 case).
        assertEquals(1, ForgeLogic.batch(NEEDS, BLOCKS, 3, 10));
        assertEquals(2, ForgeLogic.batch(NEEDS, BLOCKS, 5, 10));
        assertEquals(1, ForgeLogic.batch(NEEDS, BLOCKS, 0, 10));
    }
}
