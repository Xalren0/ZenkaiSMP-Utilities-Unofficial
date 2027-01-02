package fr.zenkaismputilities.body;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** A look with the designs and the beard it needs, in one text: nothing is missing when it is put on later, or by someone else. */
record BodyPack(BodyLook look, Map<Integer, Design> designs, List<Lock> beard) {
    private static final String SPLIT = "|";

    static String write(BodyLook look, Map<Integer, Design> designs, List<Lock> beard) {
        Map<Integer, Design> used = new TreeMap<>(designs);
        used.keySet().retainAll(look.designs());
        return BodySettings.text(look.bytes()) + SPLIT + BodySettings.text(Design.write(used)) + SPLIT
                + BodySettings.text(look.beard == Beard.OWN ? Lock.write(beard) : new byte[0]);
    }

    /** Null for a damaged text. */
    static BodyPack read(String text) {
        String[] parts = text == null ? new String[0] : text.split("\\|", -1);
        if (parts.length != 3) return null;
        BodyLook look = BodySettings.look(parts[0]);
        Map<Integer, Design> designs = BodySettings.designs(parts[1]);
        List<Lock> beard = parts[2].isEmpty() ? List.of() : BodySettings.locks(parts[2]);
        return look == null || designs == null || beard == null ? null : new BodyPack(look, designs, beard);
    }

    /** The look with its designs among these ones: the same one is used again, a new one is added. Without a free slot, it is left out. */
    BodyLook into(Map<Integer, Design> all) {
        Map<Integer, Integer> slots = new HashMap<>();
        designs.forEach((slot, design) -> {
            int to = find(all, design);
            if (to >= 0) slots.put(slot, to);
        });
        BodyLook out = look.copy();
        out.layers.removeIf(layer -> Design.is(layer.motif) && !slots.containsKey(layer.motif - Design.FIRST));
        for (BodyLook.Layer layer : out.layers) if (Design.is(layer.motif)) layer.motif = Design.FIRST + slots.get(layer.motif - Design.FIRST);
        return out;
    }

    private static int find(Map<Integer, Design> all, Design design) {
        for (Map.Entry<Integer, Design> entry : all.entrySet()) if (Arrays.equals(entry.getValue().bytes(), design.bytes())) return entry.getKey();
        for (int slot = 0; slot < Design.SLOTS; slot++) if (!all.containsKey(slot)) {
            all.put(slot, design.copy());
            return slot;
        }
        return -1;
    }
}
