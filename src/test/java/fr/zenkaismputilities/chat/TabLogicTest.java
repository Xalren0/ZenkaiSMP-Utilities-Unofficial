package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.chat.TabLogic.Kind;
import fr.zenkaismputilities.travel.HomeLogic;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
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
        // A player who imitates an announcement remains a player.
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
    public void rareMessagesOutliveTheGlobalChat() {
        List<String> chat = new ArrayList<>();
        String thanks = "\uE001 \uE002 Lou \u00bb thanks Ami", dm = "\uE003 Lou \u00bb You \u00bb hey!";
        for (int i = 0; i < 500; i++) {
            chat.add(0, i == 5 ? thanks : i == 6 ? dm : "\uE001 \uE002 Lou \u00bb message " + i);
            TabLogic.trim(chat, 100, line -> TabLogic.rare(line, "Ami"));
        }
        assertEquals(102, chat.size());
        assertEquals(List.of(dm, thanks), chat.subList(100, 102));
        for (int i = 0; i < 500; i++) {
            chat.add(0, dm + i);
            TabLogic.trim(chat, 100, line -> TabLogic.rare(line, "Ami"));
        }
        assertEquals("never endless", 200, chat.size());
    }

    @Test
    public void refusedInsideADungeon() {
        assertTrue(HomeLogic.refused("\u00a78[\u00a74Dungeon\u00a78]\u00a7r \u00a7cCommands are disabled inside the dungeon. Type \u00a7f/exit \u00a7cto leave."));
        assertFalse(HomeLogic.refused("[Dungeon] The Boss will spawn in 5 seconds!"));
        assertFalse(HomeLogic.refused("\uE001 \uE002 Lou \u00bb [Dungeon] Commands are disabled inside the dungeon."));
    }

    @Test
    public void words() {
        List<String> words = new ArrayList<>();
        assertTrue(MentionLogic.add(words, "  épée   rare "));
        assertFalse("already there", MentionLogic.add(words, "EPEE rare"));
        assertFalse("too short", MentionLogic.add(words, "k"));
        assertTrue(MentionLogic.add(words, "ki"));
        assertTrue(MentionLogic.alerts("<Goku> selling Epee Rare", "Vegeta", false, words));
        assertFalse(MentionLogic.alerts("<Goku> kill it", "Vegeta", true, words));
        assertTrue(MentionLogic.alerts("<Goku> vegeta?", "Vegeta", true, List.of()));
        assertFalse(MentionLogic.alerts("<Vegeta> ki", "Vegeta", true, words));
    }
}
