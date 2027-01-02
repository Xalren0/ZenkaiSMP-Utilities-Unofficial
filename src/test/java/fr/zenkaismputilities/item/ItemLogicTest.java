package fr.zenkaismputilities.item;

import fr.zenkaismputilities.craft.BlockLogic;
import fr.zenkaismputilities.craft.CraftLogic;
import fr.zenkaismputilities.craft.SmeltLogic;
import fr.zenkaismputilities.travel.HomeLogic;
import fr.zenkaismputilities.world.PlanetLogic;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Inventory: blocks, recipes, smelting, thrown items, refilled hand, planets. */
public class ItemLogicTest {
    @Test
    public void blocks() {
        assertEquals("one stack into blocks", -1, BlockLogic.freed(64, 9, 1, 64, 0));
        assertEquals(9, BlockLogic.freed(9 * 64, 9, 9, 64, 64));
        assertEquals(0, BlockLogic.freed(8, 9, 1, 64, 0));
        assertEquals("glowstone, four for a block", 3, BlockLogic.freed(4 * 64, 4, 4, 64, 0));
        assertTrue(BlockLogic.fits(0, 7, 7, 0, 0, 64));
        assertFalse(BlockLogic.fits(0, 8, 7, 0, 0, 64));
        assertTrue(BlockLogic.fits(2, 64, 0, 5, 0, 64));
        assertFalse(BlockLogic.fits(1, 64, 0, 5, 0, 64));
    }

    @Test
    public void crafts() {
        assertEquals(3, CraftLogic.crafts(new int[]{27, 10}, new int[]{9, 3}));
        assertEquals(0, CraftLogic.crafts(new int[0], new int[0]));
        assertEquals(2, CraftLogic.freed(new int[]{10, 5, 20}, 16));
        assertTrue(CraftLogic.fits(1, 64, 0, 64, 0));
        assertFalse(CraftLogic.fits(1, 64, 0, 64, 1));
        assertEquals(7, CraftLogic.share(64, 9, 7));
        assertEquals("too many per slot", 0, CraftLogic.share(64, 9, 6));
        assertEquals(0, CraftLogic.share(5, 0, 6));
    }

    @Test
    public void smelting() {
        int[] counts = {0, 32, 64, 10, 32};
        assertEquals(1, SmeltLogic.whole(counts, 40));
        assertEquals(2, SmeltLogic.whole(counts, 64));
        assertEquals(-1, SmeltLogic.whole(counts, 5));
        assertEquals(3, SmeltLogic.larger(counts, 5));
        assertEquals(-1, SmeltLogic.larger(counts, 64));
        assertEquals(12, SmeltLogic.wait("Wait 12s before using this again"));
        assertEquals(0, SmeltLogic.wait("<Goku> Wait 12s before using this again"));
        assertEquals(100, SmeltLogic.amount(" 250 ", 100));
        assertEquals(-1, SmeltLogic.amount("-1", 100));
    }

    @Test
    public void drops() {
        assertFalse("in hand", DropLogic.allowed(3, 3, true));
        assertFalse("hotbar", DropLogic.allowed(4, 3, false));
        assertTrue(DropLogic.allowed(9, 3, false));
        assertFalse("armor", DropLogic.allowed(36, 3, true));
        assertEquals(36, DropLogic.menuSlot(0));
        assertEquals(9, DropLogic.menuSlot(9));
        DropLogic.Pace pace = new DropLogic.Pace();
        for (int i = 1; i <= DropLogic.MOST; i++) {
            assertTrue(pace.free(i));
            pace.add(i);
        }
        assertFalse(pace.free(1_000));
        assertTrue(pace.free(1 + DropLogic.MINUTE));
    }

    @Test
    public void refill() {
        int[] counts = new int[36];
        counts[1] = 64;
        assertEquals(1, RefillLogic.source(counts, 0));
        assertEquals("not the hand itself", -1, RefillLogic.source(counts, 1));
        counts[20] = 5;
        counts[21] = 9;
        assertEquals("the inventory first", 21, RefillLogic.source(counts, 0));
        assertTrue(RefillLogic.finished(100, 90, 50));
        assertFalse("thrown", RefillLogic.finished(100, 79, 50));
        assertFalse(RefillLogic.finished(100, 100, 95));
    }

    @Test
    public void planets() {
        PlanetLogic logic = new PlanetLogic();
        assertNull(logic.read("+168 Coal, +4 Raw Copper (100% of Zoon)", 0));
        assertTrue(logic.delivering(false, 100));
        assertNull(logic.read("Inventory full! Still owed: 212 Coal, 68 Raw Iron (delivered automatically later)", 100));
        PlanetLogic.Destroyed done = logic.read("Zoon was destroyed! (1 fighter rewarded)", 200);
        assertTrue("owed as long as it is full", logic.delivering(true, 60_000));
        assertTrue(logic.delivering(false, 69_000));
        assertFalse("room for ten seconds: all of it has arrived", logic.delivering(false, 70_000));
        assertFalse(logic.delivering(true, 70_100));
        assertEquals("Zoon", done.planet());
        assertEquals(Map.of("Coal", 380, "Raw Copper", 4, "Raw Iron", 68), done.loot());
        assertNull("someone else's planet", logic.read("Zoon was destroyed! (3 fighters rewarded)", 300));
        logic.read("+1 Coal (50% of Vampa)", 400);
        assertNull(logic.expired(400 + PlanetLogic.TOGETHER_MS));
        assertEquals(50, logic.expired(401 + PlanetLogic.TOGETHER_MS).share());
        assertNull(PlanetLogic.items("+1 Coal, +2x"));
        assertEquals("9999", PlanetLogic.compact(9_999));
        assertEquals("12.3k", PlanetLogic.compact(12_345));
        assertEquals("1M", PlanetLogic.compact(999_999));
        assertEquals("2G", PlanetLogic.compact(2_000_000_000));
    }

    @Test
    public void homes() {
        assertEquals(List.of("base", "tt"), HomeLogic.names("Homes (2/25): base, tt  Tap a name to go there, or type it"));
        assertNull("incomplete", HomeLogic.names("Homes (3/25): base, tt"));
        assertNull(HomeLogic.names("Goku \u00bb Homes (1/25): base"));
        assertEquals(new HomeLogic.Change("base", true), HomeLogic.read("Home 'base' set."));
        assertEquals(new HomeLogic.Change("base", false), HomeLogic.read("Home 'base' not found."));
        assertEquals(new HomeLogic.Change("base", true), HomeLogic.read("Teleporting to home 'base'"));
        assertNull(HomeLogic.read("Home sweet home"));
        assertTrue(HomeLogic.isHome("/home base") && HomeLogic.changes("/sethome x") && HomeLogic.lists("/homes"));
        assertFalse(HomeLogic.isHome("/homestead") || HomeLogic.changes("/home") || HomeLogic.lists("/home"));
    }
}
