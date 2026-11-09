package com.watchpath.app.util;

import com.watchpath.app.data.local.MediaEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Dynamic Programming: 0/1 Knapsack for "Plan my night".
 *
 * Each title is an item with:
 *  - weight  = estimated runtime in minutes
 *  - value   = rating score (higher is better), with a small bonus for Planned/Watching
 *
 * We choose a subset that fits within the time budget and maximizes total value.
 * DP table: dp[i][w] = best value using first i items within budget w.
 */
public final class WatchPlanner {

    public static class PlanResult {
        public final List<MediaEntity> picks;
        public final int totalMinutes;
        public final int totalValue; // scaled score (x10) for display

        public PlanResult(List<MediaEntity> picks, int totalMinutes, int totalValue) {
            this.picks = picks;
            this.totalMinutes = totalMinutes;
            this.totalValue = totalValue;
        }
    }

    private WatchPlanner() { }

    public static PlanResult plan(List<MediaEntity> items, int budgetMinutes) {
        List<MediaEntity> candidates = new ArrayList<>();
        if (items != null) {
            for (MediaEntity e : items) {
                if (e != null) candidates.add(e);
            }
        }
        if (candidates.isEmpty() || budgetMinutes <= 0) {
            return new PlanResult(Collections.emptyList(), 0, 0);
        }

        // Cap budget to keep the DP table small on-device.
        int budget = Math.min(budgetMinutes, 600);
        int n = candidates.size();
        int[] weights = new int[n];
        int[] values = new int[n];
        for (int i = 0; i < n; i++) {
            weights[i] = estimateMinutes(candidates.get(i));
            values[i] = valueScore(candidates.get(i));
        }

        // dp[i][w] uses first i items (i from 0..n), budget w from 0..budget.
        int[][] dp = new int[n + 1][budget + 1];
        for (int i = 1; i <= n; i++) {
            int wt = Math.max(1, weights[i - 1]);
            int val = values[i - 1];
            for (int w = 0; w <= budget; w++) {
                // Option 1: skip item i-1.
                dp[i][w] = dp[i - 1][w];
                // Option 2: take item i-1 (only if it fits).
                if (wt <= w) {
                    int take = dp[i - 1][w - wt] + val;
                    if (take > dp[i][w]) dp[i][w] = take;
                }
            }
        }

        // Backtrack to reconstruct chosen items.
        List<MediaEntity> picks = new ArrayList<>();
        int w = budget;
        for (int i = n; i > 0; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                MediaEntity chosen = candidates.get(i - 1);
                picks.add(chosen);
                w -= Math.max(1, weights[i - 1]);
                if (w < 0) w = 0;
            }
        }
        Collections.reverse(picks); // keep stable/original-ish order

        int totalMinutes = 0;
        int totalValue = 0;
        for (MediaEntity e : picks) {
            totalMinutes += estimateMinutes(e);
            totalValue += valueScore(e);
        }
        return new PlanResult(picks, totalMinutes, totalValue);
    }

    /** Estimated runtime when actual runtime is not stored. */
    public static int estimateMinutes(MediaEntity e) {
        if (e == null) return 90;
        // TV episodes/shows tend to take longer viewing blocks in this planner.
        return "tv".equals(e.type) ? 45 : 110;
    }

    /** Value score (scaled x10) used by the DP objective. */
    public static int valueScore(MediaEntity e) {
        if (e == null) return 0;
        double rating = e.rating <= 0 ? 5.0 : e.rating; // neutral default
        int score = (int) Math.round(rating * 10);      // 0..100
        // Small bias toward items the user actually plans to watch.
        if ("Watching".equals(e.status)) score += 10;
        else if ("Planned".equals(e.status)) score += 5;
        return score;
    }
}
