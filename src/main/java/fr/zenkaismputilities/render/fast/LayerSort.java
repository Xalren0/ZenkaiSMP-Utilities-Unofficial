package fr.zenkaismputilities.render.fast;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/** Bridge between the Oculus graphs and {@link SortLogic}. At the slightest problem, Oculus goes back to its own computation. */
public final class LayerSort {
    private static MethodHandle vertices, targets, weight, create, put;
    private static boolean broken;

    private LayerSort() {}

    /** Links to cut in order to sort the layers, or null when Oculus must take care of it. */
    public static Object cut(Object graph, Object weights) {
        if (broken) return null;
        try {
            if (put == null) resolve();
            List<Object> all = new ArrayList<>();
            Map<Object, Integer> index = new HashMap<>();
            for (Object v : (Iterable<?>) vertices.invoke(graph)) {
                index.put(v, all.size());
                all.add(v);
            }
            int[][] to = new int[all.size()][], cost = new int[all.size()][];
            for (int i = 0; i < to.length; i++) {
                Object source = all.get(i);
                List<Object> near = new ArrayList<>();
                for (Object t : (Iterable<?>) targets.invoke(graph, source)) near.add(t);
                to[i] = new int[near.size()];
                cost[i] = new int[near.size()];
                for (int k = 0; k < near.size(); k++) {
                    to[i][k] = index.get(near.get(k));
                    cost[i][k] = ((OptionalInt) weight.invoke(weights, source, near.get(k))).getAsInt();
                }
            }
            Object cut = create.invoke();
            boolean[] seen = new boolean[to.length];
            for (int source : SortLogic.order(to, cost)) {
                seen[source] = true;
                for (int k = 0; k < to[source].length; k++)
                    if (!seen[to[source][k]]) put.invoke(cut, all.get(source), all.get(to[source][k]), cost[source][k]);
            }
            return cut;
        } catch (Throwable t) {
            broken = true;
            return null;
        }
    }

    private static void resolve() throws ReflectiveOperationException {
        String base = "de.odysseus.ithaka.digraph.";
        Class<?> digraph = Class.forName(base + "Digraph"), costs = Class.forName(base + "EdgeWeights"),
                map = Class.forName(base + "MapDigraph");
        MethodHandles.Lookup look = MethodHandles.publicLookup();
        vertices = look.findVirtual(digraph, "vertices", MethodType.methodType(Iterable.class));
        targets = look.findVirtual(digraph, "targets", MethodType.methodType(Iterable.class, Object.class));
        weight = look.findVirtual(costs, "get", MethodType.methodType(OptionalInt.class, Object.class, Object.class));
        create = look.findConstructor(map, MethodType.methodType(void.class));
        put = look.findVirtual(map, "put", MethodType.methodType(OptionalInt.class, Object.class, Object.class, int.class));
    }
}
