package fr.zenkaismputilities.market;

import org.junit.Test;
import static org.junit.Assert.*;

/** A misread price sells an item for next to nothing: at the slightest doubt, -1. */
public class SellLogicTest {
    @Test
    public void readsPrices() {
        assertEquals(8_000_000, SellLogic.parsePrice("8M"));
        assertEquals(11_500_000, SellLogic.parsePrice("11,5m"));
        assertEquals(500_000, SellLogic.parsePrice(" 500k "));
        assertEquals(8_000_000, SellLogic.parsePrice("8 000 000"));
        assertEquals(8_000_000, SellLogic.parsePrice("$8,000,000"));
        assertEquals(8_000_000, SellLogic.parsePrice("8.000.000"));
        assertEquals(SellLogic.MAX_PRICE, SellLogic.parsePrice("1000t"));
    }

    @Test
    public void refusesDoubt() {
        for (String text : new String[]{null, "", "0", "-5", "8,000", "8.000", "abc", "8mm", "8m5", "0.0001k", "1001t",
                "1e9", "99999999999999999999999999"})
            assertEquals(text, -1, SellLogic.parsePrice(text));
    }

    @Test
    public void writtenPricesReadBack() {
        for (long price : new long[]{1, 999, 1000, 12_345, 8_000_000, 11_500_000, 123_456_789, SellLogic.MAX_PRICE}) {
            assertEquals(price, SellLogic.parsePrice(SellLogic.format(price)));
            // The menu also shows this short form: it must never round.
            String brief = SellSort.brief(price);
            if (!brief.matches("\\d+\\.\\d{2}[KMBT]")) assertEquals(SellLogic.format(price), brief);
            else assertEquals(price, SellLogic.parsePrice(brief));
        }
    }

    @Test
    public void onlyWholeLotsLeaveTheVaults() {
        assertEquals(16, SellLogic.missing(0, 20, 16));
        assertEquals(12, SellLogic.missing(4, 20, 16));
        assertEquals(0, SellLogic.missing(4, 11, 16));
        assertEquals(0, SellLogic.missing(32, 0, 16));
        assertEquals(64, SellLogic.missing(0, 64, 1));
    }
}
