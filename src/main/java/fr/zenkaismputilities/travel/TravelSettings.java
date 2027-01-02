package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import fr.zenkaismputilities.world.DragonLogic;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Time rifts, dungeons, lobby map and homes. */
public final class TravelSettings extends Section {
    public static final int MAX_CODE = 16;

    public boolean riftReturn = true;
    /** Window when a time rift opens (RiftCall). */
    public boolean riftPopup = true;
    /** Confirmation before spending a time rift ticket. */
    public boolean riftTicketAsk = true;
    /** Confirmation before a time rift or the Money Tournament with fewer Senzu Beans than this. */
    public boolean senzuAsk = true;
    public int senzuMin = 16;
    public String riftCommand = "/warp timerifts";
    public boolean riftBlack = true;
    /** /exit sent automatically after a win, with its delay. */
    public boolean riftAutoExit = false;
    public int riftExitDelayMs = 1000;
    /** -1: default value of the mod, which allows changing it in a future version. */
    public int riftDelayMs = -1;
    /** /exit after the reward, and entry behind a member of the party or clan (Dungeons). */
    public boolean dungeonExit, dungeonParty, dungeonClan;
    /** DMZ party formed again when a lobby change or a dungeon lost it. */
    public boolean partyKeep = true;
    public int dungeonExitDelayMs = 1000;
    /** Password of private dungeons, in capitals like the server; empty: they are never joined. Never shown in the chat nor exported. */
    public String dungeonCode = "";
    /** Favourites, last visited and stars on /lobbymap (LobbyMap). Neither list is ever reset. */
    public boolean lobbyMapExtras = true;
    @Kept
    public List<String> npcFavorites = new ArrayList<>(), npcRecent = new ArrayList<>();
    @Kept
    public Map<String, Map<String, DragonLogic.Spot>> homeSpots = new HashMap<>();
    @Kept
    public Map<String, List<String>> homes = new HashMap<>();

    @Override
    public void sanitize() {
        if (npcFavorites == null) npcFavorites = new ArrayList<>();
        if (npcRecent == null) npcRecent = new ArrayList<>();
        npcFavorites.removeIf(Objects::isNull);
        npcRecent.removeIf(Objects::isNull);
        cut(npcFavorites, LobbyMap.MAX_FAVORITES);
        cut(npcRecent, LobbyMap.MAX_RECENT);
        if (homeSpots == null) homeSpots = new HashMap<>();
        homeSpots.values().removeIf(Objects::isNull);
        for (Map<String, DragonLogic.Spot> spots : homeSpots.values()) spots.values().removeIf(spot -> spot == null || !spot.valid());
        if (homes == null) homes = new HashMap<>();
        homes.values().removeIf(Objects::isNull);
        for (List<String> names : homes.values()) names.removeIf(name -> !HomeLogic.valid(name));
        senzuMin = clamp(senzuMin, 1, 256);
        riftExitDelayMs = clamp(riftExitDelayMs, 0, 5000);
        dungeonExitDelayMs = clamp(dungeonExitDelayMs, 0, 5000);
        dungeonCode = DungeonLogic.code(dungeonCode);
        if (riftCommand == null || riftCommand.trim().isEmpty()) riftCommand = new TravelSettings().riftCommand;
    }

    public long riftDelay() {
        return riftDelayMs < 0 ? RiftLogic.DELAY_MS : Math.min(riftDelayMs, RiftLogic.MAX_DELAY_MS);
    }
}
