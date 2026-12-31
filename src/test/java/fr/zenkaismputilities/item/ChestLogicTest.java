package fr.zenkaismputilities.item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChestLogicTest {
    private static ChestLogic.Thing thing(String id, String name) {
        return new ChestLogic.Thing(id, name, false, false);
    }

    /** A left click of the game: take, put, complete or swap. */
    private static ChestLogic.Cell click(ChestLogic.Cell[] cells, int slot, ChestLogic.Cell held) {
        ChestLogic.Cell there = cells[slot];
        if (held.empty() || there.empty() || held.kind() != there.kind()) {
            cells[slot] = held;
            return there;
        }
        int moved = Math.min(held.count(), Math.max(0, there.max() - there.count()));
        cells[slot] = new ChestLogic.Cell(there.kind(), there.count() + moved, there.max());
        return held.count() == moved ? ChestLogic.Cell.EMPTY : new ChestLogic.Cell(held.kind(), held.count() - moved, held.max());
    }

    @Test
    public void everyChestEndsSortedAndNothingIsLost() {
        Random random = new Random(7);
        for (int round = 0; round < 400; round++) {
            int kinds = 1 + random.nextInt(12);
            int[] rank = new int[kinds], total = new int[kinds], max = new int[kinds];
            for (int k = 0; k < kinds; k++) {
                rank[k] = (k * 5 + 3) % 97;
                max[k] = random.nextInt(4) == 0 ? 1 : random.nextBoolean() ? 16 : 64;
            }
            ChestLogic.Cell[] cells = new ChestLogic.Cell[54];
            for (int i = 0; i < cells.length; i++) {
                int k = random.nextInt(kinds);
                cells[i] = random.nextInt(3) == 0 ? ChestLogic.Cell.EMPTY : new ChestLogic.Cell(k, 1 + random.nextInt(max[k]), max[k]);
                if (!cells[i].empty()) total[k] += cells[i].count();
            }
            int steps = 0;
            for (int[] clicks = ChestLogic.next(cells, rank); clicks.length > 0; clicks = ChestLogic.next(cells, rank)) {
                ChestLogic.Cell held = ChestLogic.Cell.EMPTY;
                for (int slot : clicks) held = click(cells, slot, held);
                assertTrue(held.empty());
                assertTrue(++steps < 200);
            }
            for (int i = 1; i < cells.length; i++) {
                assertFalse(cells[i - 1].empty() && !cells[i].empty());
                if (!cells[i].empty()) assertTrue(rank[cells[i - 1].kind()] <= rank[cells[i].kind()]);
            }
            for (ChestLogic.Cell cell : cells) if (!cell.empty()) total[cell.kind()] -= cell.count();
            for (int left : total) assertEquals(0, left);
        }
    }

    @Test
    public void serverItemsComeFirst() {
        List<ChestLogic.Thing> list = new ArrayList<>(Arrays.asList(
                new ChestLogic.Thing("minecraft:dirt", "Dirt", true, false), thing("minecraft:coal", "Coal"),
                thing("dragonminez:goku_armor_boots", "Goku Boots"),
                thing("dragonminez:goku_armor_helmet", "Goku Helmet"), thing("zenkaismp:charge_str", "Strength Charge"),
                thing("minecraft:paper", "Charge Crate X Key"),
                thing("minecraft:paper", "Charge Crate II Key"), thing("minecraft:tripwire_hook", "Weapons Crate V Key"),
                thing("zenkaismp:dungeon_key", "Buu Dungeon Key"),
                thing("zenkaismp:orb_red", "ORB: Kid Buu"), thing("dragonminez:z_sword", "Z-Sword")));
        list.sort(ChestLogic.ORDER);
        assertEquals(List.of("Weapons Crate V Key", "Charge Crate II Key", "Charge Crate X Key", "Buu Dungeon Key", "ORB: Kid Buu",
                "Strength Charge", "Z-Sword",
                "Goku Helmet", "Goku Boots", "Coal", "Dirt"), list.stream().map(ChestLogic.Thing::name).toList());
    }
}
