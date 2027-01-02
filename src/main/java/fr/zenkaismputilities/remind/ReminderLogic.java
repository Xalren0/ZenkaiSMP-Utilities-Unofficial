package fr.zenkaismputilities.remind;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: when a reminder is due, and how it is written. */
public final class ReminderLogic {
    private ReminderLogic() {}

    public static final int MAX = 20, MAX_TEXT = 60, MAX_MINUTES = 24 * 60;
    static final long MINUTE = 60_000L;
    /** "20 my text", "30m my text", "2h my text". */
    private static final Pattern TYPED = Pattern.compile("(\\d{1,4})\\s*(m|min|h)?\\s+(\\S.*)", Pattern.CASE_INSENSITIVE);

    public static String clean(String text) {
        String clean = text == null ? "" : text.replace('§', ' ').strip().replaceAll("\\s+", " ");
        return clean.length() > MAX_TEXT ? clean.substring(0, MAX_TEXT).strip() : clean;
    }

    static void start(Reminder r, long now) {
        r.next = now + r.minutes * MINUTE;
    }

    /** After a launch. A repeated one missed while the game was closed starts again; one asked for once is shown, late. */
    static void wake(List<Reminder> all, long now) {
        for (Reminder r : all) if (r.repeat && r.next > 0 && r.next <= now) start(r, now);
    }

    /** The one waiting for the longest time, or null. */
    static Reminder due(List<Reminder> all, long now) {
        Reminder first = null;
        for (Reminder r : all) {
            // The clock of the PC went back: never longer than the chosen delay.
            if (r.next > now + r.minutes * MINUTE) start(r, now);
            if (r.next > 0 && r.next <= now && !r.text.isEmpty() && (first == null || r.next < first.next)) first = r;
        }
        return first;
    }

    static void told(Reminder r, long now) {
        if (r.repeat) start(r, now);
        else r.next = 0;
    }

    /** What was typed after the command, or null if it has no delay or no text. */
    static Reminder typed(String line) {
        Matcher m = TYPED.matcher(line.strip());
        if (!m.matches()) return null;
        int minutes = Integer.parseInt(m.group(1)) * ("h".equalsIgnoreCase(m.group(2)) ? 60 : 1);
        String text = clean(m.group(3));
        return minutes < 1 || minutes > MAX_MINUTES || text.isEmpty() ? null : new Reminder(text, minutes, false);
    }

    /** One or two lines of about the same length, cut at a space. */
    static String[] lines(String text) {
        int best = -1, middle = text.length() / 2;
        for (int i = text.indexOf(' '); i >= 0; i = text.indexOf(' ', i + 1))
            if (best < 0 || Math.abs(i - middle) < Math.abs(best - middle)) best = i;
        return text.length() <= 14 || best < 0 ? new String[] {text, ""} : new String[] {text.substring(0, best), text.substring(best + 1)};
    }

    /** 5 min, 1 h, 1 h 30. */
    static String time(long minutes) {
        long h = minutes / 60, m = minutes % 60;
        return h == 0 ? m + " min" : m == 0 ? h + " h" : h + " h " + (m < 10 ? "0" : "") + m;
    }

    /** Minutes left, counting the one that has begun. */
    static long left(Reminder r, long now) {
        return Math.max(0, (r.next - now + MINUTE - 1) / MINUTE);
    }
}
