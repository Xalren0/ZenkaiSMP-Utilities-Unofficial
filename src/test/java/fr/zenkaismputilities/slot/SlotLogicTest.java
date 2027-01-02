package fr.zenkaismputilities.slot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import fr.zenkaismputilities.slot.SlotLogic.Need;
import fr.zenkaismputilities.slot.SlotLogic.Part;
import java.util.List;
import org.junit.Test;

public class SlotLogicTest {
    private static Need need(Sheet a, Sheet b) {
        return SlotLogic.need(SlotLogic.differences(a, b));
    }

    @Test
    public void theSameCharacterNeedsNothing() {
        Sheet a = new Sheet(), b = a.copy();
        b.skin = b.skin.toLowerCase();
        b.custom = "{other:1}";
        assertEquals(Need.NOTHING, need(a, b));
    }

    @Test
    public void onlyTheClassNeedsAClassChange() {
        Sheet a = new Sheet(), b = a.copy();
        b.cls = "tank";
        assertEquals(Need.CLASS, need(a, b));
        b.eyes = 2;
        assertEquals(Need.RACE, need(a, b));
    }

    @Test
    public void raceAndColorsNeedARaceReset() {
        Sheet a = new Sheet(), b = a.copy();
        b.aura = "#112233";
        assertEquals(Need.RACE, need(a, b));
        b = a.copy();
        b.race = "saiyan";
        assertEquals(List.of(Part.RACE), SlotLogic.differences(a, b));
        assertEquals(Need.RACE, need(a, b));
    }

    @Test
    public void aDamagedFileIsRepaired() {
        Sheet a = new Sheet();
        a.race = "../x";
        a.cls = null;
        a.gender = "?";
        a.skin = "red";
        a.eyes = -4;
        a.chest = Float.NaN;
        a.custom = null;
        SlotLogic.clean(a);
        assertEquals("human", a.race);
        assertEquals("warrior", a.cls);
        assertEquals("male", a.gender);
        assertEquals("#F5D5A6", a.skin);
        assertEquals(0, a.eyes);
        assertEquals(1, a.chest, 0);
        assertTrue(a.custom.isEmpty());
    }

    @Test
    public void bonesAreAddedAndRemoved() {
        assertEquals("hair+horns1", SlotLogic.toggle("hair", "horns1"));
        assertEquals("hair", SlotLogic.toggle("hair+horns1", "horns1"));
        assertEquals("horns1", SlotLogic.toggle("", "horns1"));
        assertEquals("hair+horns2", SlotLogic.toggle("hair+horns1", "horns2"));
    }
}
