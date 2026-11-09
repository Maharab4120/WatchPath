package com.watchpath.app.util;

import com.watchpath.app.data.local.MediaEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Graph algorithms used for "WatchPath" suggestions.
 *
 * Nodes are titles. Edge weight between two titles measures how different they
 * feel (year gap + rating gap + type mismatch). Lower weight = closer pick.
 */
public final class WatchPathRecommender {

    public static class PathResult {
        public final List<MediaEntity> ordered;
        public final double totalCost;

        public PathResult(List<MediaEntity> ordered, double totalCost) {
            this.ordered = ordered;
            this.totalCost = totalCost;
        }
    }

    private WatchPathRecommender() { }

    /**
     * SSSP (Dijkstra's Algorithm): from a source title, compute the shortest-path
     * distance to every other title in the user's list, then return reachable
     * titles ordered by that distance.
     *
     * Graph is undirected/complete (we can compare any two titles), with
     * non-negative edge weights, so Dijkstra is valid.
     */
    public static PathResult dijkstraSuggestions(List<MediaEntity> all, MediaEntity source,
                                                 int limit) {
        List<MediaEntity> nodes = uniqueNodes(all);
        if (source == null || nodes.isEmpty()) return new PathResult(Collections.emptyList(), 0);

        int sourceIndex = indexOf(nodes, source);
        if (sourceIndex < 0) {
            // Source not in list (e.g. viewing a title not saved): add it as start node.
            nodes.add(0, source);
            sourceIndex = 0;
        }

        int n = nodes.size();
        double[] dist = new double[n];
        boolean[] used = new boolean[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        dist[sourceIndex] = 0.0;

        // Dijkstra main loop: pick the unused node with smallest tentative distance.
        for (int i = 0; i < n; i++) {
            int u = -1;
            double best = Double.POSITIVE_INFINITY;
            for (int v = 0; v < n; v++) {
                if (!used[v] && dist[v] < best) {
                    best = dist[v];
                    u = v;
                }
            }
            if (u == -1 || Double.isInfinite(best)) break; // remaining nodes unreachable
            used[u] = true;

            // Relax edges u -> v.
            for (int v = 0; v < n; v++) {
                if (used[v] || u == v) continue;
                double w = edgeWeight(nodes.get(u), nodes.get(v));
                if (dist[u] + w < dist[v]) {
                    dist[v] = dist[u] + w;
                }
            }
        }

        List<int[]> candidates = new ArrayList<>();
        for (int v = 0; v < n; v++) {
            if (v == sourceIndex || Double.isInfinite(dist[v])) continue;
            candidates.add(new int[] { v });
        }
        // Sort by Dijkstra distance (closest first), tie-break by title.
        Collections.sort(candidates, (a, b) -> {
            int c = Double.compare(dist[a[0]], dist[b[0]]);
            if (c != 0) return c;
            return safeTitle(nodes.get(a[0])).compareToIgnoreCase(safeTitle(nodes.get(b[0])));
        });

        List<MediaEntity> ordered = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < candidates.size() && ordered.size() < limit; i++) {
            int idx = candidates.get(i)[0];
            ordered.add(nodes.get(idx));
            total += dist[idx];
        }
        return new PathResult(ordered, total);
    }

    /**
     * MST (Prim's Algorithm): build a minimum-spanning tree over the selected
     * titles using the same distance weight. Then produce a "marathon order" by
     * walking the MST from the chosen start (a greedy preorder walk).
     *
     * This minimizes the total "mood jump" cost to connect all titles.
     */
    public static PathResult primMarathonOrder(List<MediaEntity> items, MediaEntity start) {
        List<MediaEntity> nodes = uniqueNodes(items);
        if (nodes.isEmpty()) return new PathResult(Collections.emptyList(), 0);

        int startIndex = indexOf(nodes, start);
        if (startIndex < 0) startIndex = 0;

        int n = nodes.size();
        boolean[] inTree = new boolean[n];
        double[] key = new double[n];
        int[] parent = new int[n];
        Arrays.fill(key, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);
        key[startIndex] = 0.0;

        // Prim: grow MST by adding the cheapest edge leaving the tree.
        for (int count = 0; count < n; count++) {
            int u = -1;
            double best = Double.POSITIVE_INFINITY;
            for (int v = 0; v < n; v++) {
                if (!inTree[v] && key[v] < best) {
                    best = key[v];
                    u = v;
                }
            }
            if (u == -1) break; // disconnected (should not happen in a complete graph)
            inTree[u] = true;

            for (int v = 0; v < n; v++) {
                if (inTree[v] || u == v) continue;
                double w = edgeWeight(nodes.get(u), nodes.get(v));
                if (w < key[v]) {
                    key[v] = w;
                    parent[v] = u;
                }
            }
        }

        // Build adjacency list of MST.
        List<List<Integer>> mst = new ArrayList<>();
        for (int i = 0; i < n; i++) mst.add(new ArrayList<Integer>());
        double totalCost = 0;
        for (int v = 0; v < n; v++) {
            if (parent[v] != -1) {
                mst.get(parent[v]).add(v);
                mst.get(v).add(parent[v]);
                totalCost += edgeWeight(nodes.get(parent[v]), nodes.get(v));
            }
        }
        // Sort neighbors by edge weight for a pleasant local order.
        for (int i = 0; i < n; i++) {
            final int from = i;
            Collections.sort(mst.get(i), Comparator.comparingDouble(o -> edgeWeight(nodes.get(from), nodes.get(o))));
        }

        // Preorder walk of MST gives a watch order starting from selected title.
        List<MediaEntity> order = new ArrayList<>();
        boolean[] seen = new boolean[n];
        walk(startIndex, mst, seen, nodes, order);
        // Add any disconnected nodes (defensive).
        for (int v = 0; v < n; v++) if (!seen[v]) order.add(nodes.get(v));

        return new PathResult(order, totalCost);
    }

    private static void walk(int u, List<List<Integer>> mst, boolean[] seen,
                             List<MediaEntity> nodes, List<MediaEntity> out) {
        seen[u] = true;
        out.add(nodes.get(u));
        for (int v : mst.get(u)) {
            if (!seen[v]) walk(v, mst, seen, nodes, out);
        }
    }

    /** Non-negative distance between two titles (smaller = more similar). */
    public static double edgeWeight(MediaEntity a, MediaEntity b) {
        double ratingDiff = Math.abs(safeRating(a) - safeRating(b)); // 0..10
        int ya = ListSorter.parseYear(a == null ? null : a.year);
        int yb = ListSorter.parseYear(b == null ? null : b.year);
        double yearDiff = (ya == 0 || yb == 0) ? 1.5 : Math.min(10, Math.abs(ya - yb)) / 10.0;
        double typeDiff = safeType(a).equals(safeType(b)) ? 0.0 : 1.0;
        double statusDiff = safeStatus(a).equals(safeStatus(b)) ? 0.0 : 0.5;
        // Weighted sum: rating matters most, then year, then type/status.
        return (ratingDiff * 1.0) + (yearDiff * 2.0) + typeDiff + statusDiff;
    }

    private static List<MediaEntity> uniqueNodes(List<MediaEntity> items) {
        List<MediaEntity> out = new ArrayList<>();
        Map<String, Boolean> seen = new HashMap<>();
        if (items == null) return out;
        for (MediaEntity e : items) {
            if (e == null) continue;
            String k = key(e);
            if (seen.containsKey(k)) continue;
            seen.put(k, true);
            out.add(e);
        }
        return out;
    }

    private static int indexOf(List<MediaEntity> nodes, MediaEntity target) {
        if (target == null) return -1;
        String k = key(target);
        for (int i = 0; i < nodes.size(); i++) {
            if (key(nodes.get(i)).equals(k)) return i;
        }
        return -1;
    }

    private static String key(MediaEntity e) {
        return (e == null ? "" : e.type) + "_" + (e == null ? 0 : e.id);
    }

    private static String safeTitle(MediaEntity e) { return e == null || e.title == null ? "" : e.title; }
    private static double safeRating(MediaEntity e) { return e == null ? 0 : e.rating; }
    private static String safeType(MediaEntity e) { return e == null || e.type == null ? "" : e.type; }
    private static String safeStatus(MediaEntity e) { return e == null || e.status == null ? "" : e.status; }
}
