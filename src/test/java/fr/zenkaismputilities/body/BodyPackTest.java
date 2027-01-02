package fr.zenkaismputilities.body;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.Test;
import static org.junit.Assert.*;

public class BodyPackTest {
    private final Design a = Surprise.make(new Random(1)), b = Surprise.make(new Random(2));

    private BodyLook look(int... slots) {
        BodyLook look = new BodyLook();
        for (int slot : slots) look.layers.add(new BodyLook.Layer(slot));
        look.weapon = WeaponPlace.WAIST;
        return look;
    }

    @Test
    public void designsFindTheirPlaceAgain() {
        BodyPack pack = BodyPack.read(BodyPack.write(look(3, 5), Map.of(3, a, 5, b, 7, a), List.of()));
        assertEquals("only those that are worn", 2, pack.designs().size());
        Map<Integer, Design> mine = new TreeMap<>(Map.of(0, b));
        BodyLook worn = pack.into(mine);
        assertEquals(2, mine.size());
        assertEquals(Design.FIRST + 1, worn.layers.get(0).motif);
        assertEquals("the same one is not kept twice", Design.FIRST, worn.layers.get(1).motif);
        assertEquals(WeaponPlace.WAIST, worn.weapon);
    }

    @Test
    public void nothingIsReplacedWhenEverythingIsTaken() {
        Map<Integer, Design> mine = new TreeMap<>();
        for (int slot = 0; slot < Design.SLOTS; slot++) mine.put(slot, b);
        assertEquals(0, BodyPack.read(BodyPack.write(look(3), Map.of(3, a), List.of())).into(mine).layers.size());
    }

    @Test
    public void damagedTextIsRefused() {
        for (String text : new String[]{null, "", "a|b", "||", "!|!|!"}) assertNull(BodyPack.read(text));
    }
}
