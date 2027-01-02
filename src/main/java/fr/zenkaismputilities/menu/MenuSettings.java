package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Profiles;
import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Menu of the mod: favourites, order, first launch and news. */
public final class MenuSettings extends Section {
    private static final Map<String, String> MOVED = Map.ofEntries(
            Map.entry("0:Free view key", "11:Free view key"),
            Map.entry("0:Photo mode key", "11:Photo mode key"),
            Map.entry("0:Zoom key", "11:Zoom key"),
            Map.entry("0:Key to hold", "11:OptiFine zoom key"),
            Map.entry("2:Key", "11:Shortcut wheel key"),
            Map.entry("2:Fast spell key", "11:Fast spell key"),
            Map.entry("2:Add a wheel", "11:Add a wheel"),
            Map.entry("2:Delete a wheel", "11:Delete a wheel"),
            Map.entry("6:Auto drop", "4:Auto drop"),
            Map.entry("6:Favorite items", "4:Favorite items"),
            Map.entry("6:Auto vault", "4:Auto vault"),
            Map.entry("6:Keycraft", "4:Keycraft"),
            Map.entry("6:Planets", "4:Destroyed planets"),
            Map.entry("12:Beerus in HD", "12:All armors in HD"),
            Map.entry("2:Whole wheel", "2:Opacity"),
            Map.entry("4:Teleport window", "4:Tournament teleport"),
            Map.entry("4:Automatic teleport", "4:Tournament teleport"));

    /** Character menu without the Zenkai card: the character follows the mouse, as in DragonMineZ (CharacterMenu). */
    public boolean freeCharacter;
    /** Settings of the Favourites tab: "tab:English name" (ConfigScreen). At first, the recent automatic actions. */
    public List<String> favorites = defaultFavorites();
    /** The seven balls of the menu, in the order chosen by dragging them; empty: original order. */
    public List<Integer> ballOrder = new ArrayList<>();
    /** Order of the menu before the 3.0: no longer read, kept for a player who goes back to an older version. */
    @Kept
    public List<List<Integer>> menuOrder = new ArrayList<>();
    /** Tips marked as known (Tips.Tip.id). */
    @Kept
    public Set<String> tipsRead = new TreeSet<>();
    /** Order of the cards of Auto menus (ToolsScreen); empty: original order. */
    public List<Integer> toolOrder = new ArrayList<>();
    /** The first setup is only offered once. */
    @Kept
    public boolean setupDone;
    /** Profile chosen at the first launch or in the menu (Profiles.Kind), or empty. */
    @Kept
    public String profile = "";
    /** Last version whose news was shown. Like setupDone, never reset. */
    @Kept
    public String seenVersion;
    /** Last shown state of the heart on the About page: on screen, then on the page. Never reset. */
    @Kept
    public boolean heartBroken, heartPage;
    /** Exact announcement already seen (Features.edition), for two jars with the same number. */
    @Kept
    public String seenNews;
    /** Wheel in the paged menus of the server. */
    public boolean pageWheel = true;

    @Override
    public void sanitize() {
        if (!Profiles.known(profile)) profile = "";
        if (menuOrder == null) menuOrder = new ArrayList<>();
        if (tipsRead == null) tipsRead = new TreeSet<>();
        tipsRead.removeIf(Objects::isNull);
        if (toolOrder == null) toolOrder = new ArrayList<>();
        // Original order: nothing is recorded, to follow that of future versions.
        List<List<Integer>> balls = MenuLogic.clean(ballOrder == null ? null : List.of(ballOrder), MenuMap.ORDER);
        ballOrder = MenuLogic.original(balls, MenuMap.ORDER) ? new ArrayList<>() : balls.get(0);
        if (favorites == null) favorites = defaultFavorites();
        favorites.removeIf(id -> id == null || id.isBlank() || id.length() > 100);
        // A setting that changed place or joined another one: the favourites follow.
        favorites = favorites.stream().map(id -> MOVED.getOrDefault(id, id)).distinct().collect(Collectors.toCollection(ArrayList::new));
        if (!NewsLogic.valid(seenVersion)) seenVersion = null;
        if (seenNews != null && seenNews.length() > 40) seenNews = null;
    }

    private static List<String> defaultFavorites() {
        return new ArrayList<>(List.of("4:Tournament teleport", "4:Leave finished dungeons",
                "4:Join my party", "4:Join my clan"));
    }

    public void resetFavorites() {
        favorites = defaultFavorites();
    }
}
