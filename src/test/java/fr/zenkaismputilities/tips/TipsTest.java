package fr.zenkaismputilities.tips;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** The list is read as text: its translations need the running game. */
public class TipsTest {
    private static final Pattern TIP = Pattern.compile(
            "new Tip\\(Topic\\.\\w+, \"(\\w+)\", \"[^\"]+\", L\\.t\\(\"[^\"]+\"\\),\\s+L\\.t\\(\"[^\"]+\"\\),\\s+\"([^\"]*)\"\\)");
    /** Commands that act on their own instead of opening a page: a click on Go must never spend or start anything. */
    private static final List<String> NEVER = List.of("limitbreak", "moneytournament", "rebirth", "mentaltraining", "rtp", "craft", "smelt");

    @Test
    public void everyTipIsSafeAndUnique() throws Exception {
        String source = Files.readString(Path.of(System.getProperty("sources"), "fr/zenkaismputilities/tips/Tips.java"));
        Matcher tip = TIP.matcher(source);
        Set<String> ids = new HashSet<>();
        while (tip.find()) {
            assertTrue(tip.group(1), ids.add(tip.group(1)));
            assertFalse(tip.group(1), tip.group(2).startsWith("/") || NEVER.contains(tip.group(2).split(" ")[0]));
        }
        Matcher by = Pattern.compile("\"(\\w+)\", \"[^\"]+\"[,)]").matcher(source.substring(source.indexOf("BY = "), source.indexOf("static List<Tip> all")));
        int named = 0;
        while (by.find()) {
            assertTrue(by.group(1), ids.contains(by.group(1)));
            named++;
        }
        assertTrue("" + named, named == 9);
        assertTrue("" + ids.size(), ids.size() >= 30 && ids.size() == source.split("new Tip\\(", -1).length - 1);
    }
}
