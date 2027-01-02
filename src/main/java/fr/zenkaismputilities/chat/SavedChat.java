package fr.zenkaismputilities.chat;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;

/** Pure decisions, without Minecraft: the lines of the saved chat, and what is too old or too large to stay. */
final class SavedChat {
    private SavedChat() {}

    private static final Gson GSON = new Gson();
    /** Private messages are in there: nothing stays for ever on the disk. */
    static final long KEPT_MS = 7 * 24 * 3600_000L;
    static final int MAX_CHARS = 4_000_000, MAX_LINE = 20_000;

    /** at: when it was received. text: the message as the game writes it, colors, clicks and hovers included. */
    record Row(long at, boolean server, String text) {}

    /** Newest first, like the game: what no longer fits is the oldest. In the file, the oldest comes first. */
    static String write(List<Row> newest, long now, int most) {
        List<String> lines = new ArrayList<>();
        int size = 0;
        for (Row row : newest) {
            if (lines.size() >= most) break;
            if (row.text == null || now - row.at > KEPT_MS) continue;
            String line = GSON.toJson(row);
            if (line.length() > MAX_LINE) continue;
            if ((size += line.length() + 1) > MAX_CHARS) break;
            lines.add(0, line);
        }
        return lines.isEmpty() ? "" : String.join("\n", lines) + "\n";
    }

    /** Newest first. A damaged line is skipped, the others stay. */
    static List<Row> read(String file, long now, int most) {
        List<Row> rows = new ArrayList<>();
        for (String line : file.split("\n")) {
            if (line.isBlank()) continue;
            try {
                Row row = GSON.fromJson(line, Row.class);
                if (row != null && row.text != null && row.at <= now && now - row.at <= KEPT_MS) rows.add(0, row);
            } catch (JsonParseException e) {
                // The next lines are still good.
            }
        }
        return new ArrayList<>(rows.subList(0, Math.min(most, rows.size())));
    }
}
