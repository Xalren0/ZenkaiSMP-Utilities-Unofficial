package fr.zenkaismputilities;

import fr.zenkaismputilities.TabLogic.Kind;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class TabLogicTest {
    @Test
    public void sortsLines() {
        assertEquals(Kind.GLOBAL, TabLogic.of("\uE001 \uE002 Goku \u00bb hi", false));
        assertEquals(Kind.CLAN, TabLogic.of("[CC] [GOD] Goku: hello clan", false));
        assertEquals(Kind.CLAN_NEWS, TabLogic.of("[Clan] Goku joined the clan!", false));
        assertEquals(Kind.DM, TabLogic.of("\uE003 Goku \u00bb You \u00bb hey!", false));
        assertEquals(Kind.PARTY, TabLogic.of("[DMZ-Party] Goku joined the party!", false));
        assertEquals(Kind.DUNGEON, TabLogic.of("[Dungeon] The Boss will spawn in 5 seconds!", false));
        assertEquals(Kind.TRADE, TabLogic.of("\u00a7aYou sold 1x Senzu Bean for $5,000!", false));
        assertEquals(Kind.ADS, TabLogic.of("[ZenkaiSMP] GEM SHOP", true));
        assertEquals(Kind.OTHER, TabLogic.of("Teleported to your destination.", false));
        // Un joueur qui imite une annonce reste un joueur.
        assertEquals(Kind.GLOBAL, TabLogic.of("\uE001 \uE002 Goku \u00bb [Dungeon] fake", true));
    }

    @Test
    public void mentions() {
        assertTrue(TabLogic.mentions("<Goku> hey VEGETA!", "Vegeta"));
        assertFalse(TabLogic.mentions("<Goku> hey Vegeta2", "Vegeta"));
        assertFalse(TabLogic.mentions("<Vegeta> I am Vegeta", "Vegeta"));
        assertFalse(TabLogic.mentions("Vegeta was slain", "Vegeta"));
    }

    @Test
    public void words() {
        List<String> words = new ArrayList<>();
        assertTrue(MentionLogic.add(words, "  épée   rare "));
        assertFalse("déjà là", MentionLogic.add(words, "EPEE rare"));
        assertFalse("trop court", MentionLogic.add(words, "k"));
        assertTrue(MentionLogic.add(words, "ki"));
        assertTrue(MentionLogic.alerts("<Goku> selling Epee Rare", "Vegeta", false, words));
        assertFalse(MentionLogic.alerts("<Goku> kill it", "Vegeta", true, words));
        assertTrue(MentionLogic.alerts("<Goku> vegeta?", "Vegeta", true, List.of()));
        assertFalse(MentionLogic.alerts("<Vegeta> ki", "Vegeta", true, words));
    }
}
