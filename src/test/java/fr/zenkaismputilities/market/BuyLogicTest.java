package fr.zenkaismputilities.market;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BuyLogicTest {
    @Test
    public void steps() {
        assertEquals(1_000L, BuyLogic.step(0));
        assertEquals(2_000L, BuyLogic.step(1));
        assertEquals(5_000L, BuyLogic.step(2));
        assertEquals(1_000_000_000_000L, BuyLogic.step(BuyLogic.LAST));
        assertEquals(1_000_000_000_000L, BuyLogic.step(99));
        assertEquals(BuyLogic.START, BuyLogic.step(BuyLogic.index(BuyLogic.START)));
        for (int i = 0; i <= BuyLogic.LAST; i++) assertEquals(i, BuyLogic.index(BuyLogic.step(i)));
        assertEquals(BuyLogic.index(BuyLogic.START), BuyLogic.index(123_000_000L));
        assertEquals(0, BuyLogic.index(1));
        assertEquals(BuyLogic.LAST, BuyLogic.index(SellLogic.MAX_PRICE));
    }

    @Test
    public void brief() {
        assertEquals("100M", BuyLogic.brief(100_000_000L));
        assertEquals("1.5B", BuyLogic.brief(1_500_000_000L));
        assertEquals("1.05B", BuyLogic.brief(1_050_000_000L));
        assertEquals("1.25M", BuyLogic.brief(1_250_000L));
        assertEquals("8K", BuyLogic.brief(8_000L));
        assertEquals("999", BuyLogic.brief(999L));
        assertEquals("123 456 789", BuyLogic.brief(123_456_789L));
        assertEquals("1000T", BuyLogic.brief(SellLogic.MAX_PRICE));
    }

    /** What the field displays must always be read back the same. */
    @Test
    public void readBack() {
        for (long price : new long[]{1, 999, 1_000, 1_234, 12_345, 123_456, 1_234_567, 100_000_000L, 1_050_000_000L,
                123_456_789_012L, SellLogic.MAX_PRICE})
            assertEquals(price, SellLogic.parsePrice(BuyLogic.brief(price)));
        for (int i = 0; i <= BuyLogic.LAST; i++) assertEquals(BuyLogic.step(i), SellLogic.parsePrice(BuyLogic.brief(BuyLogic.step(i))));
    }

    @Test
    public void asks() {
        assertTrue(BuyLogic.asks(true, 100_000_000L, 100_000_000L));
        assertTrue(BuyLogic.asks(true, 100_000_001L, 100_000_000L));
        assertFalse(BuyLogic.asks(true, 99_999_999L, 100_000_000L));
        assertFalse(BuyLogic.asks(false, 5_000_000_000L, 100_000_000L));
        assertTrue(BuyLogic.asks(true, -1, 100_000_000L));
    }
}
