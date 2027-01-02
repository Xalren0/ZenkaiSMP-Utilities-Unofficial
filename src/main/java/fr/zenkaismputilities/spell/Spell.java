package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.List;

/** A technique placed in a slot. lines: its name, on one or two lines. */
public final class Spell {
    /** Less than this many seconds left: it can be fired. */
    private static final double READY = 0.05;

    final int slot;
    final String id, name;
    final List<String> lines;
    private final int own;
    private int synced;
    private long syncedAt;

    public Spell(int slot, String id, String name, int color) {
        this.slot = slot;
        this.id = id;
        this.name = name;
        own = color & 0xFFFFFF;
        lines = lines(name);
    }

    /** Cut at the space closest to the middle. */
    private static List<String> lines(String name) {
        int middle = name.length() / 2, cut = -1;
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) == ' ' && (cut < 0 || Math.abs(i - middle) < Math.abs(cut - middle))) cut = i;
        }
        return cut < 0 || name.length() < 9 ? List.of(name) : List.of(name.substring(0, cut), name.substring(cut + 1));
    }

    /** Colour chosen for this technique, otherwise that of the wheel, otherwise its own. */
    int color(Settings s, Theme.Look look, double angle) {
        Integer mine = id.isEmpty() ? null : s.spell.spellColors.get(id);
        return mine != null ? visible(mine) : look != null ? WheelSkin.bright(s.spell.spellStyle, look, angle) : own;
    }

    /** Black ki would be invisible on the wheel. */
    static int visible(int color) {
        int most = Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
        return most >= 110 ? color : Theme.mix(color, 0xFFFFFF, 0.45);
    }

    /** Remaining time sent by the server, in ticks. */
    void sync(int ticks, long now) {
        if (ticks == synced) return;
        synced = ticks;
        syncedAt = now;
    }

    /** Seconds left. The server only sends the remaining time now and then: in between, it is counted here. */
    double left(long now) {
        return synced <= 0 ? 0 : Math.max(0, synced / 20.0 - (now - syncedAt) / 1000.0);
    }

    boolean ready(long now) {
        return left(now) <= READY;
    }
}
