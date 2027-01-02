package fr.zenkaismputilities.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import fr.zenkaismputilities.chat.SavedChat.Row;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class SavedChatTest {
    private static final long NOW = 1_800_000_000_000L;

    private static Row row(long age, String text) {
        return new Row(NOW - age, true, text);
    }

    @Test
    public void comesBackInTheSameOrder() {
        List<Row> rows = List.of(row(1, "{\"text\":\"b\\nc \u00bb\"}"), row(2, "{\"text\":\"a\"}"));
        assertEquals(rows, SavedChat.read(SavedChat.write(rows, NOW, 100), NOW, 100));
        assertEquals(List.of(), SavedChat.read(SavedChat.write(List.of(), NOW, 100), NOW, 100));
    }

    @Test
    public void theOldestGoesFirst() {
        List<Row> rows = List.of(row(1, "new"), row(2, "middle"), row(3, "old"));
        assertEquals(rows.subList(0, 2), SavedChat.read(SavedChat.write(rows, NOW, 2), NOW, 100));
        assertEquals(rows.subList(0, 1), SavedChat.read(SavedChat.write(rows, NOW, 100), NOW, 1));
        assertEquals(List.of(), SavedChat.read(SavedChat.write(rows, NOW, 100), NOW + SavedChat.KEPT_MS + 10, 100));
        assertEquals("", SavedChat.write(rows, NOW + SavedChat.KEPT_MS + 10, 100));
    }

    @Test
    public void aBrokenLineLosesNothingElse() {
        String file = SavedChat.write(List.of(row(1, "new"), row(2, "old")), NOW, 100);
        assertEquals(2, SavedChat.read("{\"at\":12\n\nnull\n[]\n" + file, NOW, 100).size());
    }

    @Test
    public void theFileHasALimit() {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < 1000; i++) rows.add(row(i, "x".repeat(10_000)));
        rows.add(0, row(0, "x".repeat(SavedChat.MAX_LINE)));
        String file = SavedChat.write(rows, NOW, 3000);
        assertTrue(file.length() <= SavedChat.MAX_CHARS);
        assertEquals(rows.get(1), SavedChat.read(file, NOW, 3000).get(0));
    }
}
