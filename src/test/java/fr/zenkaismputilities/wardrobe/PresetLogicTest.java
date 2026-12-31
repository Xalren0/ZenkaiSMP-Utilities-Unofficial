package fr.zenkaismputilities.wardrobe;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class PresetLogicTest {
    @Test
    public void changesOnlyWhatDiffers() {
        Map<String, String> worn = new HashMap<>(Map.of("head", "crown", "halo", "gold"));
        Map<String, String> wanted = Map.of("head", "crown", "back", "wings", "halo", "", "aura", "3d:smooth");
        PresetLogic.Step step = PresetLogic.next(wanted, worn, Set.of());
        assertEquals(new PresetLogic.Step("back", "", "wings"), step);
        worn.put("back", "wings");
        step = PresetLogic.next(wanted, worn, Set.of());
        assertEquals(new PresetLogic.Step("halo", "gold", ""), step);
        worn.put("halo", "");
        assertEquals("aura", PresetLogic.next(wanted, worn, Set.of()).slot());
        assertNull(PresetLogic.next(wanted, worn, Set.of("aura")));
        worn.put("aura", "3d:smooth");
        assertNull(PresetLogic.next(wanted, worn, Set.of()));
        assertTrue(PresetLogic.same(wanted, worn));
    }

    @Test
    public void leavesOtherSlotsAlone() {
        assertNull(PresetLogic.next(Map.of("champa", "1"), Map.of("head", "crown"), Set.of()));
        assertFalse(PresetLogic.same(Map.of("head", ""), Map.of("head", "crown")));
    }

    @Test
    public void names() {
        List<String> names = List.of("Combat", "Preset 1");
        assertEquals(0, PresetLogic.find(names, "  combat "));
        assertEquals(-1, PresetLogic.find(names, "other"));
        assertEquals("Preset 2", PresetLogic.free(names, "Preset"));
        assertEquals(1, PresetLogic.after(names, "Combat"));
        assertEquals(0, PresetLogic.after(names, "Preset 1"));
        assertEquals(0, PresetLogic.after(names, "deleted"));
        assertEquals(-1, PresetLogic.after(List.of(), "x"));
        assertEquals(PresetLogic.MAX_NAME, PresetLogic.clean("a".repeat(60)).length());
    }

    @Test
    public void armors() {
        assertArrayEquals(new String[]{"goku_kid", "boots"}, PresetLogic.piece("goku_kid_armor_boots"));
        assertNull(PresetLogic.piece("armor_crafting_kit"));
        assertArrayEquals(new String[]{"bulma11", "chestplate"}, PresetLogic.piece("bulma11_chest"));
        assertArrayEquals(new String[]{"bulma11", "helmet"}, PresetLogic.piece("bulma11_head"));
        assertTrue(PresetLogic.sameOutfit("Broly Control Jewelry Set", "Broly Control Jewelry Set"));
        assertTrue(PresetLogic.sameOutfit("Demon GI (Piccolo)", "Piccolo Demon GI"));
        assertFalse(PresetLogic.sameOutfit("Demon GI (Piccolo)", "Gohan Demon GI"));
        assertFalse(PresetLogic.sameOutfit("Azure Crate Key", "Videl"));
        assertEquals(new PresetLogic.Name("Vegeta - Namek", "Saiyan Armor"), PresetLogic.name("Saiyan Armor Chestplate (Vegeta - Namek)"));
        assertEquals(new PresetLogic.Name("Broly", "Armure Saiyan"), PresetLogic.name("Plastron de l'Armure Saiyan (Broly)"));
        assertEquals(new PresetLogic.Name("Whis", "Ange"), PresetLogic.name("Plastron d'Ange (Whis)"));
        assertEquals(new PresetLogic.Name("Piccolo", "GI Démoniaque"), PresetLogic.name("Plastron de GI Démoniaque (Piccolo)"));
        assertEquals(new PresetLogic.Name("Buu", "Majin"), PresetLogic.name("Peto Majin (Buu)"));
        assertEquals(new PresetLogic.Name("Videl", ""), PresetLogic.name("Videl Chestplate"));
        assertEquals(new PresetLogic.Name("Chaotzu", "Crane School GI"), PresetLogic.name("Crane School GI Chesptlate (Chaotzu)"));
    }

    @Test
    public void spellSlots() {
        String[] now = {"a", "", "b", "", "", "", "", ""};
        List<String> want = List.of("b", "x", "a", "", "", "", "", "");
        assertEquals(0, PresetLogic.nextSpell(now, want, java.util.Set.of("x")));
        now[0] = "b";
        now[2] = "a";
        assertEquals(-1, PresetLogic.nextSpell(now, want, java.util.Set.of("x")));
        assertEquals(1, PresetLogic.nextSpell(now, want, java.util.Set.of()));
    }
}
