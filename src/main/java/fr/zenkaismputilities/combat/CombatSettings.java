package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Fights: lock-on, flight, alerts, mental training, look of the form. */
public final class CombatSettings extends Section {
    public static final int TRIP_NO = 0, TRIP_ASK = 1, TRIP_ALWAYS = 2, TRIPS = 3;

    /** Banner when a fight becomes available again. */
    public boolean fightAlert = true;
    /** Same banner when the mental training becomes available again (MentalTimer). */
    public boolean mentalAlert = true;
    /** Mental training restarted automatically, with the opponents and difficulty of the last time. */
    public boolean mentalAgain;
    @Kept
    public List<String> mentalFoes = new ArrayList<>();
    @Kept
    public String mentalLevel = "";
    /** Money Tournament ready: question in the middle of the screen, or teleport without asking (MoneyTrip). */
    public boolean fightPopup = true, fightTravel;
    /** One press locks, a longer press unlocks (LockKey). */
    public boolean lockKey = true;
    /** Long press to unlock, and its duration; off, a simple press unlocks. */
    public boolean lockHold = true;
    public int lockHoldMs = 300;
    /** A short press with a locked target: the next target. */
    public boolean lockNext = true;
    /** The lock-on resumes by itself: transformed enemy, or the next one when the target is defeated. */
    public boolean lockKeep = true;
    /** DragonMineZ flight keeps its height in both modes (StableFlight). */
    public boolean stableFlight = false;
    /** Flight modes concerned: StableFlight.BOTH, COMBAT or SEARCH. */
    public int stableMode = 0;
    /** The stable flight key turns it off while held; otherwise each press turns it off or on. */
    public boolean stableHold = false;
    /** Shift + click on the + of a stat raises it to the maximum (StatMax). */
    public boolean statMax = true;
    /** End time of each wait, kept when the game is restarted. */
    @Kept
    public Map<String, Long> fightReady = new HashMap<>();
    /** Per account: body shown over the form (FormLook). */
    public Map<String, String> formLooks = new HashMap<>();
    /** Right click with a senzu in the off hand: a ki blast (KiShot). */
    public boolean senzuClick;
    /** "FOLLOW" teleport: 0 double right click, 1 not during a mashing technique, 2 Instant Transmission key, 3 never (Follow). */
    public int followMode = 1;

    @Override
    public void sanitize() {
        if (mentalFoes == null) mentalFoes = new ArrayList<>();
        mentalFoes.removeIf(Objects::isNull);
        cut(mentalFoes, 32);
        if (mentalLevel == null) mentalLevel = "";
        if (fightReady == null) fightReady = new HashMap<>();
        long latest = System.currentTimeMillis() + FightLogic.MAX_MS;
        fightReady.values().removeIf(at -> at == null || at > latest);
        lockHoldMs = clamp(lockHoldMs, 100, 1000);
        followMode = clamp(followMode, 0, 3);
        stableMode = clamp(stableMode, 0, 2);
        if (formLooks == null) formLooks = new HashMap<>();
        formLooks.values().removeIf(id -> id == null || id.length() > PresetLogic.MAX_ID);
    }

    /** The teleport to the Money Tournament: one choice for the two former switches, which keep their fields. */
    public int fightTrip() {
        return fightTravel ? TRIP_ALWAYS : fightPopup ? TRIP_ASK : TRIP_NO;
    }

    public void fightTrip(int trip) {
        fightTravel = trip == TRIP_ALWAYS;
        fightPopup = trip != TRIP_NO;
    }
}
