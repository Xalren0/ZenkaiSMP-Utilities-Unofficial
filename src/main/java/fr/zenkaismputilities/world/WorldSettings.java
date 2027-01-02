package fr.zenkaismputilities.world;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Sagas, planets and Dragon Balls. */
public final class WorldSettings extends Section {
    /** Chains the quests of the chosen saga, after an optional pause in seconds. Button in the quest menu. */
    public boolean sagaChain, sagaButton = true;
    public int sagaPause;
    /** Former pause (3 s by default): carried over once into sagaPause if the player had changed it, then empty. */
    @Kept
    public Integer sagaDelay;
    /** Saga followed per account, empty once finished. Never reset. */
    @Kept
    public Map<String, String> sagaFollow = new HashMap<>();
    /** History of destroyed planets (Planets), and the look of each planet seen in the galaxy (never reset). */
    public boolean planetTracker = true;
    @Kept
    public Map<String, String> planetStyles = new HashMap<>();
    /**
     * Dragon Balls (DragonBalls): arrow to the closest one, end of rest alert, end of rest time of each dragon, home places of each
     * account.
     */
    public boolean dragonTrack, dragonAlert;
    @Kept
    public Map<String, Long> dragonRest = new HashMap<>();

    @Override
    public void sanitize() {
        if (sagaDelay != null && sagaDelay != 3) sagaPause = sagaDelay;
        sagaDelay = null;
        sagaPause = clamp(sagaPause, 0, 30);
        if (sagaFollow == null) sagaFollow = new HashMap<>();
        sagaFollow.values().removeIf(Objects::isNull);
        if (planetStyles == null) planetStyles = new HashMap<>();
        planetStyles.values().removeIf(Objects::isNull);
        while (planetStyles.size() > 500) planetStyles.remove(planetStyles.keySet().iterator().next());
        if (dragonRest == null) dragonRest = new HashMap<>();
        // A clock set back does not block a cooldown forever.
        long longest = System.currentTimeMillis() + 24 * 3_600_000L;
        dragonRest.values().removeIf(end -> end == null || end > longest);
    }
}
