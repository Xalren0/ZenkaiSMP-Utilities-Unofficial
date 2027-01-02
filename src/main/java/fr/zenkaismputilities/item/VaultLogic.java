package fr.zenkaismputilities.item;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognise the vault menu and the chests opened from it, without anything from the game. */
public final class VaultLogic {
    private VaultLogic() {}

    /** Longest time between the click in the menu and the opening of the chest. */
    public static final long CLICK_MS = 3000;

    private static final Pattern NUMBERED = Pattern.compile("vault\\s*#\\s*\\d+");

    private static String clean(String title) {
        return title == null ? "" : ChatLogic.plain(title).trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isMenu(String title) {
        return clean(title).equals("personal vaults");
    }

    private static final Pattern NUMBER = Pattern.compile("vault\\s*#?\\s*(\\d{1,3})\\b");

    /** An open vault, by its title alone. */
    static boolean numbered(String title) {
        return NUMBERED.matcher(clean(title)).find();
    }

    /** Number of the vault written on a menu item, or 0. */
    static int number(String name) {
        Matcher found = NUMBER.matcher(clean(name));
        return found.find() ? Integer.parseInt(found.group(1)) : 0;
    }

    /** Vault the player does not have yet. */
    static boolean locked(String text) {
        String line = clean(text);
        return line.contains("locked") && !line.contains("unlocked") || line.contains("not unlocked") || line.contains("store.")
                || line.contains("click to buy");
    }

    /** May a stack meant for vault want (0: any) go into this one? A chosen vault wins over those left out. */
    static boolean takes(int vault, int want, Set<Integer> skip) {
        return want == 0 ? !skip.contains(vault) : want == vault;
    }

    /**
     * Time for a run of the automatic storage?
     * @param asked whole stacks asked by the player, 0: a single item is enough
     * @param slots inventory slots with something to store
     * @param whole whole stacks: 64 of the same item, or 16, or 1, as the item allows, wherever they are in the inventory
     * @param full  no free slot left: partial stacks would otherwise block the inventory forever
     */
    static boolean enough(int asked, int slots, int whole, boolean full) {
        return slots > 0 && (asked <= 0 || whole >= asked || full);
    }

    /** First open vault useful to one of the stacks, or 0. closed: full, or not opened by the server. */
    static int first(Collection<Integer> owned, Set<Integer> closed, Set<Integer> skip, Collection<Integer> wants) {
        int best = 0;
        for (int vault : owned) {
            if (closed.contains(vault) || best > 0 && best < vault) continue;
            for (int want : wants) if (takes(vault, want, skip)) best = vault;
        }
        return best;
    }

    /** Next vault after this one, in order, without those left out; 0 at the end. */
    static int after(Collection<Integer> owned, int last, Set<Integer> skip) {
        return owned.stream().filter(vault -> vault > last && !skip.contains(vault)).min(Integer::compare).orElse(0);
    }

    /** Wait before a new attempt, in milliseconds: nothing after a success, then from 30 seconds to 10 minutes. */
    public static long retry(int failures) {
        return failures <= 0 ? 0 : Math.min(600_000, 30_000L << Math.min(5, failures - 1));
    }

    /**
     * Is the chest window being opened a vault?
     * @param fromVault it replaces a vault already open (other page, refresh)
     * @param sinceClick milliseconds since the last click in the vault menu
     */
    public static boolean isVault(String title, boolean fromVault, long sinceClick) {
        if (isMenu(title)) return false;
        return fromVault || NUMBERED.matcher(clean(title)).find() || sinceClick >= 0 && sinceClick <= CLICK_MS;
    }
}
