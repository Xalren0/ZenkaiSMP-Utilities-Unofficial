package fr.zenkaismputilities.world;

import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class DragonLogicTest {
    @Test
    public void readsTheRest() {
        DragonLogic.Rest rest = DragonLogic.read("SHENRON Off_ has summoned the Eternal Dragon. The Dragon Balls will return to the world in 30 minutes.");
        assertEquals("shenron", rest.dragon());
        assertEquals(30, rest.minutes());
        assertEquals(12, DragonLogic.read("Shenron was summoned moments ago and is still resting. Try again in 12 minutes.").minutes());
        assertNull(DragonLogic.read("[U11] Bob » Shenron was summoned moments ago and is still resting. Try again in 12 minutes."));
        assertTrue(DragonLogic.taken("Someone else got to this Dragon Ball first."));
    }

    @Test
    public void nearestHomeMustHelp() {
        Map<String, DragonLogic.Spot> homes = Map.of("base", new DragonLogic.Spot("minecraft:overworld", 0, 0), "far",
                new DragonLogic.Spot("minecraft:overworld", 9000, 0),
                "namek", new DragonLogic.Spot("dragonminez:namek", 1000, 0));
        assertEquals("base", DragonLogic.nearest(homes, "minecraft:overworld", 1000, 0, Double.POSITIVE_INFINITY));
        assertNull(DragonLogic.nearest(homes, "minecraft:overworld", 1000, 0, 1100));
        assertNull(DragonLogic.nearest(homes, "minecraft:the_end", 1000, 0, Double.POSITIVE_INFINITY));
    }

    @Test
    public void texts() {
        assertEquals("4:05", DragonLogic.clock(245_000));
        assertEquals("1 h 12", DragonLogic.clock(72 * 60_000));
        assertEquals("950 m", DragonLogic.metres(950));
        assertEquals("12.5 km", DragonLogic.metres(12_500));
    }
}
