package fr.zenkaismputilities.core;

import fr.zenkaismputilities.remind.Reminder;
import fr.zenkaismputilities.remind.ReminderLogic;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Window, connection, resource pack and keys. */
public final class GeneralSettings extends Section {
    @Kept
    public String language = "en";
    public boolean borderless;
    public boolean borderlessHdr = true;
    /** The farm autoclick goes on when the window is no longer in front (FarmFocus). */
    public boolean farmFocus = true;
    /**
     * Letters of the keys requested in combat, matching the keyboard: -1 as long as the player chose nothing (KeyLogic.on), 0 no,
     * 1 yes.
     */
    public int azertyKeys = -1;
    /** Server resource pack kept loaded (ServerPack). The rest is recorded by the mod, never reset. */
    public boolean keepPack = true;
    @Kept
    public String packHash = "", packFile = "";
    /** True during a launch with the pack: if it stays so, the game did not get to the end. */
    @Kept
    public boolean packLoading;
    public boolean autoJoin;
    /** TIME TO EAT A SENZUWARMA, after this many hours in a row (SenzuBreak). */
    public boolean senzuBreak = true;
    public double senzuBreakHours = 2;
    /** Reminders written by the player (Reminders). */
    @Kept
    public List<Reminder> reminders = new ArrayList<>();
    /** Button of the sleep mode at the bottom right of the menu (SleepMode). */
    public boolean sleepButton = true;
    /** One chat line per launch when a newer version is out (UpdateNotice). */
    public boolean updateNotice = true;
    @Kept
    public Map<String, String> keys = new HashMap<>();

    @Override
    public void sanitize() {
        if (packHash == null || packFile == null || !HASH.matcher(packHash).matches() || !HASH.matcher(packFile).matches())
            packHash = packFile = "";
        if (!Arrays.asList(L.CODES).contains(language)) language = "en";
        senzuBreakHours = clamp(senzuBreakHours, 0.5, 6);
        azertyKeys = clamp(azertyKeys, -1, 1);
        if (reminders == null) reminders = new ArrayList<>();
        reminders.removeIf(r -> r == null || ReminderLogic.clean(r.text).isEmpty());
        cut(reminders, ReminderLogic.MAX);
        for (Reminder r : reminders) {
            r.text = ReminderLogic.clean(r.text);
            if (r.icon == null) r.icon = "";
            r.minutes = clamp(r.minutes, 1, ReminderLogic.MAX_MINUTES);
        }
        if (keys == null) keys = new HashMap<>();
    }

    private static final Pattern HASH = Pattern.compile("[a-f0-9]{40}");
}
