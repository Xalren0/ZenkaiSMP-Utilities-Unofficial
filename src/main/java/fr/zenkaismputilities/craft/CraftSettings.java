package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import fr.zenkaismputilities.market.SellLogic;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Workshop: blocks, recipes and keycraft. */
public final class CraftSettings extends Section {
    /** Recipe saved by the player (CraftBook): nine slots and a result, written the way the game writes an item. */
    public static final class SavedRecipe {
        public String result = "";
        public List<String> grid = new ArrayList<>();
        /** Also crafted by itself when the inventory is full. */
        public boolean auto;
    }

    /** Ingots to blocks as soon as the inventory is full (BlockEngine), and button above the crafting table. */
    public boolean autoBlocks, blockButton = true;
    /** Glowstone and quartz too in "everything" and automatic blocks: their blocks cannot be undone. */
    public boolean oneWayBlocks;
    /** Button above chests to count them in the workshop (ChestBook). */
    public boolean chestButton = true;
    /** Recipes of each account, never reset. */
    @Kept
    public Map<String, List<SavedRecipe>> recipes = new HashMap<>();
    /**
     * Keycraft: chosen keys, sale price of each, sale after crafting, workshop chests only, and number per run (0: as many as
     * possible).
     */
    public List<String> keyForge = new ArrayList<>();
    public Map<String, Long> keyPrices = new HashMap<>();
    public boolean keySell, keyMine;
    public int keyMost;

    @Override
    public void sanitize() {
        if (recipes == null) recipes = new HashMap<>();
        recipes.values().removeIf(Objects::isNull);
        for (List<SavedRecipe> list : recipes.values()) {
            list.removeIf(r -> r == null || r.result == null || r.grid == null || r.grid.size() != CraftBook.CELLS
                    || r.grid.contains(null));
            cut(list, CraftBook.MAX);
        }
        if (keyForge == null) keyForge = new ArrayList<>();
        if (keyPrices == null) keyPrices = new HashMap<>();
        keyForge.removeIf(Objects::isNull);
        keyPrices.values().removeIf(price -> price == null || price < 1 || price > SellLogic.MAX_PRICE);
        keyMost = clamp(keyMost, 0, 640);
    }
}
