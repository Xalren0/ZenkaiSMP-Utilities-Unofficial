package fr.zenkaismputilities.session;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Disk;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/** Gains of the last days, one file per account, kept on this PC. */
final class DayBook {
    private DayBook() {}

    static final int SHOWN = 7;
    private static final int KEPT = 60, SAVE_MS = 60_000;
    private static final Gson GSON = new Gson();

    /** played: milliseconds on the server. */
    static final class Day {
        double money, tp;
        long played;
    }

    private static UUID account;
    private static TreeMap<Long, Day> days = new TreeMap<>();
    private static long savedAt;
    private static boolean changed;

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("ZenkaiSMPUtilities").resolve("days-" + account + ".json");
    }

    private static void open(UUID player) {
        if (player.equals(account)) return;
        save();
        account = player;
        days = new TreeMap<>();
        Map<Long, Day> read = Disk.read(file(), text -> GSON.fromJson(text, new TypeToken<>() {}));
        if (read != null) read.forEach((day, gains) -> {
            if (day != null && gains != null) days.put(day, gains);
        });
    }

    static void add(UUID player, double money, double tp, long played) {
        open(player);
        if (money <= 0 && tp <= 0 && played <= 0) return;
        Day today = days.computeIfAbsent(LocalDate.now().toEpochDay(), day -> new Day());
        today.money += Math.max(0, money);
        today.tp += Math.max(0, tp);
        today.played += Math.max(0, played);
        while (days.size() > KEPT) days.pollFirstEntry();
        changed = true;
        if (System.currentTimeMillis() - savedAt > SAVE_MS) save();
    }

    static void save() {
        if (!changed || account == null) return;
        changed = false;
        savedAt = System.currentTimeMillis();
        String text = GSON.toJson(days);
        Path file = file();
        Disk.later("days-" + account, () -> Disk.write(file, text));
    }

    /** Gains of a day, all at zero when the player did not play. */
    static Day of(LocalDate day) {
        Day found = days.get(day.toEpochDay());
        return found == null ? new Day() : found;
    }
}
