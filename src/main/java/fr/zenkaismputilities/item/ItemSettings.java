package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.Section;

import java.util.Set;
import java.util.TreeSet;

/** Items: hand, drops, chests and vaults. */
public final class ItemSettings extends Section {
    public static final int MAX_VAULT = 50;

    /** Escape in a vault goes back to the vault menu. */
    public boolean vaultBack = true;
    /** Item in hand: finished stack replaced, and total shown at the same time. */
    public boolean handRefill = true, handTotal = true;
    /** /nv sent again when a teleport drops night vision. */
    public boolean nightKeep;
    /** Items thrown away automatically (list in DropRules), hotbar included. */
    public boolean dropOn, dropBar;
    /** Chests: Sort button, sorting on opening (ChestSort), button to empty a vault into them, and its number (VaultRun). */
    public boolean sortButton = true, chestSort, vaultButton = true;
    public int vaultPour = 1;
    /** Chosen items stored automatically in the vaults, from this number of whole stacks on (0: a single item); hotbar included or not. */
    public boolean vaultOn, vaultBar;
    public int vaultStacks = 9;
    /** Vaults the automatic storage never touches, unless an item is meant for them. */
    public Set<Integer> vaultSkip = new TreeSet<>();
    /** Favourites that cannot be thrown away (list in Favorites). */
    public boolean favoriteItems = true;

    @Override
    public void sanitize() {
        vaultPour = clamp(vaultPour, 1, MAX_VAULT);
        vaultStacks = clamp(vaultStacks, 0, 27);
        if (vaultSkip == null) vaultSkip = new TreeSet<>();
        vaultSkip.removeIf(number -> number == null || number < 1 || number > MAX_VAULT);
    }
}
