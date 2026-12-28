package fr.zenkaismputilities;

import java.util.List;
import java.util.Map;

/** Comptes de Keycraft, sans Minecraft. Tout est compté à l'unité : un bloc en vaut neuf, comme dans /keyforge. */
final class ForgeLogic {
    private ForgeLogic() {}

    static final int PER_BLOCK = 9, STACK = 64;

    record Need(String item, int count) {}

    static int units(String item, int count, Map<String, String> blocks) {
        return blocks.containsKey(item) ? count : blocks.containsValue(item) ? count * PER_BLOCK : count;
    }

    /** L'ingrédient auquel cet objet sert : lui-même, ou celui dont il est le bloc ; null si aucun. */
    static String serves(String item, List<Need> needs, Map<String, String> blocks) {
        for (Need need : needs) if (need.item.equals(item) || item.equals(blocks.get(need.item))) return need.item;
        return null;
    }

    /** Nombre de clés possibles avec ces unités, au plus "most". */
    static int possible(List<Need> needs, Map<String, Integer> stock, int most) {
        int keys = needs.isEmpty() ? 0 : most;
        for (Need need : needs) if (need.count > 0) keys = Math.min(keys, stock.getOrDefault(need.item, 0) / need.count);
        return Math.max(0, keys);
    }

    /** Le premier ingrédient qui manque pour une clé, et combien ; null si tout y est. */
    static Need missing(List<Need> needs, Map<String, Integer> stock) {
        for (Need need : needs) {
            int have = stock.getOrDefault(need.item, 0);
            if (have < need.count) return new Need(need.item, need.count - have);
        }
        return null;
    }

    /** Clés dont les matériaux tiennent dans ces cases, en comptant des blocs quand ils existent ; au moins une. */
    static int batch(List<Need> needs, Map<String, String> blocks, int free, int most) {
        int best = 1;
        for (int keys = 1; keys <= most; keys++) {
            int slots = 0;
            for (Need need : needs) {
                int each = blocks.containsKey(need.item) ? PER_BLOCK : 1;
                slots += (int) Math.ceil(Math.ceil((double) need.count * keys / each) / STACK);
            }
            if (slots > free) break;
            best = keys;
        }
        return best;
    }
}
