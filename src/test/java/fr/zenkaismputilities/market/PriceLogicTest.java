package fr.zenkaismputilities.market;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class PriceLogicTest {
    private static final int TODAY = 20_000;

    private static List<PriceLogic.Seen> listings(long... units) {
        List<PriceLogic.Seen> list = new ArrayList<>();
        for (int i = 0; i < units.length; i++) PriceLogic.add(list, units[i], i, TODAY);
        return list;
    }

    @Test
    public void theMiddlePriceIgnoresOneAbsurdListing() {
        PriceLogic.Usual usual = PriceLogic.usual(listings(100, 110, 90, 105, 9_000_000), TODAY);
        assertEquals(105, usual.usual());
        assertEquals(90, usual.low());
        assertEquals(5, usual.count());
        assertEquals(100, PriceLogic.usual(listings(80, 90, 110, 300), TODAY).usual());
    }

    @Test
    public void twoListingsSayNothing() {
        assertNull(PriceLogic.usual(listings(100, 100), TODAY));
    }

    @Test
    public void oneSellerCountsOnceWithTheirLastPrice() {
        List<PriceLogic.Seen> list = listings(100, 100, 100);
        for (int i = 1; i < 10; i++) PriceLogic.add(list, 1000 + i, 0, TODAY);
        assertEquals(3, PriceLogic.usual(list, TODAY).count());
        assertEquals(100, PriceLogic.usual(list, TODAY).usual());
    }

    @Test
    public void theSameListingRepeatedIsNotNew() {
        List<PriceLogic.Seen> list = new ArrayList<>();
        assertTrue(PriceLogic.add(list, 100, 7, TODAY));
        assertFalse(PriceLogic.add(list, 100, 7, TODAY));
        assertTrue(PriceLogic.add(list, 100, 7, TODAY + 1));
        assertEquals(1, list.size());
        assertFalse(PriceLogic.add(list, 0, 8, TODAY));
        for (int i = 0; i < 60; i++) PriceLogic.add(list, 100, 100 + i, TODAY);
        assertEquals(PriceLogic.KEPT, list.size());
    }

    @Test
    public void oldPricesNoLongerCount() {
        List<PriceLogic.Seen> list = listings(100, 100, 100, 100);
        assertNull(PriceLogic.usual(list, TODAY + PriceLogic.DAYS + 1));
        PriceLogic.clean(list, TODAY + PriceLogic.DAYS + 1);
        assertTrue(list.isEmpty());
    }

    @Test
    public void bargains() {
        PriceLogic.Usual usual = PriceLogic.usual(listings(100, 100, 100, 100, 100), TODAY);
        assertEquals(40, PriceLogic.bargain(usual, 60));
        assertEquals(0, PriceLogic.bargain(usual, 80));
        assertEquals(0, PriceLogic.bargain(usual, 130));
        assertEquals("Another item with the same name, most often", 0, PriceLogic.bargain(usual, 1));
        assertEquals(0, PriceLogic.bargain(PriceLogic.usual(listings(100, 100, 100, 100), TODAY), 60));
        assertEquals(0, PriceLogic.bargain(null, 60));
    }

    @Test
    public void texts() {
        assertEquals("12.3M", PriceLogic.about(12_345_678));
        assertEquals("950", PriceLogic.about(950));
        assertEquals(Long.MAX_VALUE, PriceLogic.times(Long.MAX_VALUE / 2, 64));
        assertEquals(640, PriceLogic.times(10, 64));
    }
}
