package fr.zenkaismputilities.render.fast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Sort of the transparent Oculus layers, redone with arrays of integers. Same traversal, same random draws and same answer as {@code
 * SimpleFeedbackArcSetProvider.lfas}: only the computation time changes.
 */
public final class SortLogic {
    private static final int KEPT = 6;
    /** Last computations: the scene changes little from one frame to the next, and the answer only depends on the graph. */
    private static final Result[] LAST = new Result[KEPT];
    private static int next;

    private record Result(int[][] targets, int[][] weights, int[] order) {}

    private SortLogic() {}

    /** Order kept. {@code targets[v]}: neighbours of v, in the order of the graph; {@code weights}: weights of the same links. */
    public static synchronized int[] order(int[][] targets, int[][] weights) {
        for (Result r : LAST)
            if (r != null && Arrays.deepEquals(r.targets, targets) && Arrays.deepEquals(r.weights, weights)) return r.order;
        int[] order = compute(targets, weights);
        LAST[next] = new Result(targets, weights, order);
        next = (next + 1) % KEPT;
        return order;
    }

    static int[] compute(int[][] targets, int[][] weights) {
        int n = targets.length, edges = 0;
        for (int[] t : targets) edges += t.length;
        int[][][] copies = copies(targets, Math.min(10, n));
        int left = Math.max(1, 1000000 / (n + edges));
        int minWeight = Integer.MAX_VALUE, minSize = Integer.MAX_VALUE;
        int[] best = null, finished = new int[n], seen = new int[n];
        int mark = 0;
        for (int start = 0; start < n; start++) {
            for (int[][] copy : copies) {
                int count = visit(copy, start, seen, ++mark, finished, 0);
                int weight = 0, size = 0;
                mark++;
                for (int i = 0; i < count; i++) {
                    int source = finished[i];
                    seen[source] = mark;
                    int[] to = targets[source], w = weights[source];
                    for (int k = 0; k < to.length; k++) {
                        if (seen[to[k]] != mark) {
                            weight += w[k];
                            size++;
                        }
                    }
                    if (weight > minWeight) break;
                }
                if (weight < minWeight || weight == minWeight && size < minSize) {
                    best = Arrays.copyOf(finished, count);
                    minWeight = weight;
                    minSize = size;
                }
            }
            if (--left == 0) break;
        }
        return best;
    }

    private static int visit(int[][] graph, int vertex, int[] seen, int mark, int[] finished, int count) {
        if (seen[vertex] == mark) return count;
        seen[vertex] = mark;
        for (int target : graph[vertex]) count = visit(graph, target, seen, mark, finished, count);
        finished[count] = vertex;
        return count + 1;
    }

    /** The graph, then its copies with shuffled neighbours. Seed and random draws of Oculus: the answer depends on them. */
    private static int[][][] copies(int[][] targets, int count) {
        int n = targets.length;
        int[][][] copies = new int[count + 1][][];
        copies[0] = targets;
        List<Integer> shuffle = new ArrayList<>(n);
        for (int i = 0; i < n; i++) shuffle.add(i);
        Random random = new Random(7L);
        int[] place = new int[n];
        for (int c = 1; c <= count; c++) {
            Collections.shuffle(shuffle, random);
            for (int i = 0; i < n; i++) place[shuffle.get(i)] = i;
            int[][] copy = new int[n][];
            for (int v = 0; v < n; v++) {
                int[] keys = new int[targets[v].length];
                for (int k = 0; k < keys.length; k++) keys[k] = shuffle.get(targets[v][k]);
                Arrays.sort(keys);
                for (int k = 0; k < keys.length; k++) keys[k] = place[keys[k]];
                copy[v] = keys;
            }
            copies[c] = copy;
        }
        return copies;
    }
}
