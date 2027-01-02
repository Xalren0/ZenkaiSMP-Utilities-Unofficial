package fr.zenkaismputilities.body;

import java.util.Map;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class WeaponPlaceTest {
    @Test
    public void everyPlaceIsStraightAndOutsideTheBody() {
        for (int place = 1; place < WeaponPlace.HIDDEN; place++) for (boolean up : new boolean[]{false, true}) {
            WeaponPlace.Spot spot = WeaponPlace.spot(place, up, 1.6f);
            assertEquals(1, spot.along().length(), 1e-5);
            assertEquals(1, spot.across().length(), 1e-5);
            assertEquals(0, spot.along().dot(spot.across()), 1e-5);
            assertEquals("flat against the body", 1, Math.abs(new Vector3f(spot.along()).cross(spot.across()).dot(spot.away())), 1e-5);
            assertTrue(spot.at().dot(spot.away()) >= 0.2f);
            assertTrue("the handle of a sword is not below its tip", up == spot.along().y > 0);
            assertNotEquals(place, WeaponPlace.other(place));
        }
    }

    @Test
    public void usualPlacesAreTheOnesOfThe31() {
        float half = (float) Math.sqrt(0.5);
        assertTrue(WeaponPlace.spot(WeaponPlace.LEFT_SHOULDER, false, 1).along().equals(new Vector3f(half, -half, 0), 1e-5f));
        assertTrue(WeaponPlace.spot(WeaponPlace.LEFT_SHOULDER, false, 1).across().equals(new Vector3f(half, half, 0), 1e-5f));
        assertTrue(WeaponPlace.spot(WeaponPlace.RIGHT_SHOULDER, true, 1).along().equals(new Vector3f(half, half, 0), 1e-5f));
    }

    @Test
    public void placeIsKeptAndSaidApart() {
        BodyLook look = new BodyLook();
        assertTrue(look.plain());
        int length = look.bytes().length;
        look.weapon = WeaponPlace.LEFT_HIP;
        assertFalse(look.plain());
        assertEquals(WeaponPlace.LEFT_HIP, look.copy().weapon);
        assertEquals("the 3.1 reads what is said", length, look.said().length);
        assertEquals(WeaponPlace.LEFT_HIP, Design.weapon(Design.with(null, look.weapon)));
        assertEquals(0, Design.weapon(null));
        byte[] second = {2, 9, 1, 2, 3};
        assertEquals(7, Design.weapon(Design.with(second, 7)));
        assertEquals("the message itself is not changed", 2, second[0]);
        assertTrue(Design.read(new byte[]{2, 0}, null) == null || Design.read(new byte[]{2, 0}, null).equals(Map.of()));
    }
}
