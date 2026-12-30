package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ordre des onglets du menu et des cartes de Menus auto, choisi par le joueur. Sans Minecraft. */
final class MenuLogic {
    private MenuLogic() {}

    /** L'ordre du joueur, réparé : rien d'inconnu ni en double, et un onglet arrivé depuis va à la fin de sa catégorie d'origine. */
    static List<List<Integer>> clean(List<List<Integer>> saved, int[][] base) {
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
        // Une catégorie vide n'aurait plus de place où déposer un onglet.
        for (List<Integer> group : groups) if (group.isEmpty()) return clean(null, base);
        return groups;
    }

    /** Déplace id dans la catégorie group, devant le rang at compté avant le déplacement. Le dernier onglet d'une catégorie y reste. */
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

    static boolean original(List<List<Integer>> groups, int[][] base) {
        return groups.equals(clean(null, base));
    }
}
