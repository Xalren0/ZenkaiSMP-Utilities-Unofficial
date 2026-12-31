package fr.zenkaismputilities.menu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Order of the menu tabs and of the Automation cards, chosen by the player. Without Minecraft. */
public final class MenuLogic {
    private MenuLogic() {}

    /** The player's order, repaired: nothing unknown or duplicated, and a tab added since goes to the end of its original category. */
    public static List<List<Integer>> clean(List<List<Integer>> saved, int[][] base) {
        Set<Integer> known = new HashSet<>(), seen = new HashSet<>();
        for (int[] group : base) for (int id : group) known.add(id);
        List<List<Integer>> groups = new ArrayList<>();
        for (int i = 0; i < base.length; i++) {
            List<Integer> group = new ArrayList<>();
            if (saved != null && i < saved.size() && saved.get(i) != null) {
                for (Integer id : saved.get(i)) if (id != null && known.contains(id) && seen.add(id)) group.add(id);
            }
            groups.add(group);
        }
        for (int i = 0; i < base.length; i++) for (int id : base[i]) if (seen.add(id)) groups.get(i).add(id);
        // An empty category would no longer have a place to drop a tab.
        for (List<Integer> group : groups) if (group.isEmpty()) return clean(null, base);
        return groups;
    }

    /** Moves id into the category group, before rank at counted before the move. The last tab of a category stays there. */
    static List<List<Integer>> move(List<List<Integer>> groups, int id, int group, int at) {
        List<List<Integer>> next = new ArrayList<>();
        for (List<Integer> old : groups) next.add(new ArrayList<>(old));
        for (int i = 0; i < next.size(); i++) {
            int from = next.get(i).indexOf(id);
            if (from < 0) continue;
            if (i != group && next.get(i).size() == 1) return next;
            next.get(i).remove(from);
            int to = i == group && from < at ? at - 1 : at;
            next.get(group).add(Math.max(0, Math.min(to, next.get(group).size())), id);
            return next;
        }
        return next;
    }

    public static boolean original(List<List<Integer>> groups, int[][] base) {
        return groups.equals(clean(null, base));
    }
}
