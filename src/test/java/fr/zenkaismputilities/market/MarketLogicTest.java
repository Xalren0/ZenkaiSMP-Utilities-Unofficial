package fr.zenkaismputilities.market;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class MarketLogicTest {
    private static final MarketLogic.Names NONE = new MarketLogic.Names();

    @Test
    public void readsListings() {
        MarketLogic.Listing sale = MarketLogic.read("\uE001 \u00a7eGoku \u00a77listed \u00a7f3x \u00a7bSenzu Bean \u00a77for \u00a7a$10,000 \u00a77on the market!");
        assertEquals("Goku", sale.seller());
        assertEquals(3, sale.count());
        assertEquals("Senzu Bean", ChatLogic.plain(sale.item()));
        assertEquals(10_000, sale.price());
        assertEquals("never lower than it is", 3_334, sale.unit());
        assertNull(MarketLogic.read("Goku \u00bb I listed 3x Senzu Bean for $5 on the market!"));
        assertNull(MarketLogic.read("Goku listed 0x Senzu Bean for $5 on the market!"));
        assertEquals(Long.MAX_VALUE, MarketLogic.read("Goku listed 1x A for $" + "9".repeat(30) + " on the market!").price());
    }

    @Test
    public void paints() {
        assertEquals("\u00a7d\u00a7lCharge Crate \u00a7r\u00a7eKey", MarketLogic.paint("dlCharge Crate reKey", NONE));
        for (String name : new String[]{"Senzu Bean", "1Star Ball", "apple", "3x stuff"}) assertEquals(name, MarketLogic.paint(name, NONE));
    }

    @Test
    public void filters() {
        assertTrue(MarketLogic.matches("Senzu Bean", "\u00a7bSENZU bean"));
        assertFalse(MarketLogic.matches("Senzu", "Senzu Bean"));
        assertTrue(MarketLogic.matches("~senzu", "Senzu Bean"));
        assertFalse("an empty rule targets nothing", MarketLogic.matches("~", "Senzu Bean"));
        List<String> rules = List.of("~key");
        assertTrue(MarketLogic.shown(MarketLogic.ALL, rules, "GT Dungeon Key"));
        assertFalse(MarketLogic.shown(MarketLogic.HIDE, rules, "GT Dungeon Key"));
        assertTrue(MarketLogic.shown(MarketLogic.ONLY, rules, "GT Dungeon Key"));
        assertFalse(MarketLogic.shown(MarketLogic.ONLY, rules, "Senzu Bean"));
    }

    @Test
    public void groupsRepeats() {
        MarketLogic.Repeats repeats = new MarketLogic.Repeats();
        MarketLogic.Listing sale = new MarketLogic.Listing("Goku", 1, "Senzu Bean", 5, 0, 0);
        Object line = new Object();
        repeats.add(sale, "Senzu Bean", 0).shown(line, 0);
        assertSame(line, repeats.add(sale, "\u00a7bSenzu Bean", MarketLogic.REPEAT_MS - 1).line);
        assertNull(repeats.add(sale, "Senzu Bean", MarketLogic.REPEAT_MS).line);
    }
}
