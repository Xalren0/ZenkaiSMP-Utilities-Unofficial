package fr.zenkaismputilities.market;

import fr.zenkaismputilities.market.SellSort.Item;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class SellSortTest {
    private static final List<Item> ALL = List.of(new Item(0, "Épée", 1, 500, 3), new Item(1, "Senzu Bean", 64, 6400, 0),
            new Item(2, "Apple", 1, 200, 9));

    private static String names(String search, boolean stock, int mode, boolean reversed) {
        StringBuilder out = new StringBuilder();
        for (Item item : SellSort.view(ALL, search, stock, mode, reversed)) out.append(item.index());
        return out.toString();
    }

    @Test
    public void sorts() {
        assertEquals("210", names("", false, SellSort.RECENT, false));
        assertEquals("012", names("", false, SellSort.RECENT, true));
        assertEquals("201", names("", false, SellSort.NAME, false));
        assertEquals("201", names("", false, SellSort.PRICE, false));
        assertEquals("120", names("", false, SellSort.UNIT, false));
        assertEquals("201", names("", false, SellSort.STOCK, false));
    }

    @Test
    public void searches() {
        assertEquals("0", names("epee", false, SellSort.NAME, false));
        assertEquals("1", names("BEAN senzu", false, SellSort.NAME, false));
        assertEquals("", names("bean", true, SellSort.NAME, false));
    }
}
