package fr.zenkaismputilities.chat;

import org.junit.Test;
import static org.junit.Assert.*;

/** Lines in the server format: who is speaking, where, and what is not a player. */
public class ChatLogicTest {
    private static final String GLOBAL = "\uE001 [GOD] \uE002 Goku \u00bb hello", DM = "\uE003 Goku \u00bb You \u00bb hey",
            SENT = "\uE003 You \u00bb Goku \u00bb hey",
            CLAN = "[CC] [GOD] \uE004 Goku: hello clan";

    @Test
    public void findsTheSender() {
        for (String line : new String[]{GLOBAL, DM, CLAN, "<Goku> hi", "\u00a7a\uE001 \u00a7b\uE002 \u00a7cGoku \u00a77\u00bb \u00a7fhi"})
            assertEquals(line, "Goku", ChatLogic.sender(line));
        for (String line : new String[]{SENT, "[Rift] You cleared the Time Rift: Cell", "You sold 1x Senzu Bean for $5,000!", ""})
            assertNull(line, ChatLogic.sender(line));
    }

    @Test
    public void findsTheChannel() {
        assertEquals(ChatLogic.GLOBAL, ChatLogic.channel(GLOBAL));
        assertEquals(ChatLogic.DM, ChatLogic.channel(DM));
        assertEquals(ChatLogic.DM, ChatLogic.channel(SENT));
        assertEquals(ChatLogic.CLAN, ChatLogic.channel(CLAN));
        assertEquals(ChatLogic.NONE, ChatLogic.channel("Teleported to your destination."));
    }

    @Test
    public void keepsOnlyTheMessage() {
        assertEquals("hello", ChatLogic.body(GLOBAL));
        assertEquals("hey", ChatLogic.body(SENT));
        assertNull(ChatLogic.body("Zoon was destroyed!"));
    }

    @Test
    public void censorsWithoutMovingAnything() {
        String line = GLOBAL.replace("hello", "\u00a7csh\u00a7dit happens"), out = ChatLogic.censor(line);
        assertEquals(line.length(), out.length());
        assertTrue(out, out.endsWith("\u00a7c**\u00a7d** happens"));
        assertEquals(GLOBAL, ChatLogic.censor(GLOBAL));
        // The name stays readable, even when it contains a forbidden word.
        assertTrue(ChatLogic.censor("<shit> ok").startsWith("<shit> "));
    }

    private static boolean hides(String text) {
        for (boolean hidden : Censor.find(text)) if (hidden) return true;
        return false;
    }

    @Test
    public void seesDisguises() {
        for (String text : new String[]{"shit", "SHIIIT", "sh1t", "s h i t", "shit!"}) assertTrue(text, hides(text));
        for (String text : new String[]{"hello", "as you wish", "1000 senzu", "class", "assassin", "", "\uD83D\uDE00"})
            assertFalse(text, hides(text));
    }

    @Test
    public void validNames() {
        assertTrue(ChatLogic.validName(".Goku_1"));
        for (String name : new String[]{null, "", "a", "bad name", "seventeen_letters"}) assertFalse(name, ChatLogic.validName(name));
    }
}
