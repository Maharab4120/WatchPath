package com.watchpath.app.util;

import com.watchpath.app.data.local.MediaEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Divide & Conquer: Merge Sort implementation for My List ordering.
 *
 * Merge sort splits the list in half, recursively sorts each half, then merges
 * the two sorted halves. It is stable, so ties keep their previous order.
 */
public final class ListSorter {

    public enum SortBy {
        RECENTLY_ADDED,
        RATING_DESC,
        YEAR_DESC,
        TITLE_ASC
    }

    private ListSorter() { }

    public static List<MediaEntity> sort(List<MediaEntity> items, SortBy sortBy) {
        List<MediaEntity> copy = new ArrayList<>(items);
        if (copy.size() <= 1) return copy;
        Comparator<MediaEntity> cmp = comparator(sortBy);
        return mergeSort(copy, cmp);
    }

    private static Comparator<MediaEntity> comparator(SortBy sortBy) {
        switch (sortBy) {
            case RATING_DESC:
                return (a, b) -> {
                    int c = Double.compare(safeRating(b), safeRating(a));
                    if (c != 0) return c;
                    return safeTitle(a).compareToIgnoreCase(safeTitle(b));
                };
            case YEAR_DESC:
                return (a, b) -> {
                    int c = Integer.compare(parseYear(b.year), parseYear(a.year));
                    if (c != 0) return c;
                    return safeTitle(a).compareToIgnoreCase(safeTitle(b));
                };
            case TITLE_ASC:
                return (a, b) -> safeTitle(a).compareToIgnoreCase(safeTitle(b));
            case RECENTLY_ADDED:
            default:
                return (a, b) -> Long.compare(b.addedAt, a.addedAt);
        }
    }

    private static List<MediaEntity> mergeSort(List<MediaEntity> list,
                                               Comparator<MediaEntity> cmp) {
        // Base case: a list of size 0/1 is already sorted.
        if (list.size() <= 1) return list;

        // Divide: split into two halves.
        int mid = list.size() / 2;
        List<MediaEntity> left = new ArrayList<>(list.subList(0, mid));
        List<MediaEntity> right = new ArrayList<>(list.subList(mid, list.size()));

        // Conquer: recursively sort each half.
        List<MediaEntity> sortedLeft = mergeSort(left, cmp);
        List<MediaEntity> sortedRight = mergeSort(right, cmp);

        // Combine: merge the two sorted halves.
        return merge(sortedLeft, sortedRight, cmp);
    }

    private static List<MediaEntity> merge(List<MediaEntity> left,
                                           List<MediaEntity> right,
                                           Comparator<MediaEntity> cmp) {
        List<MediaEntity> merged = new ArrayList<>(left.size() + right.size());
        int i = 0;
        int j = 0;

        while (i < left.size() && j < right.size()) {
            // <= keeps merge sort stable (left item wins ties).
            if (cmp.compare(left.get(i), right.get(j)) <= 0) {
                merged.add(left.get(i++));
            } else {
                merged.add(right.get(j++));
            }
        }
        while (i < left.size()) merged.add(left.get(i++));
        while (j < right.size()) merged.add(right.get(j++));
        return merged;
    }

    private static String safeTitle(MediaEntity e) {
        return e == null || e.title == null ? "" : e.title;
    }

    private static double safeRating(MediaEntity e) {
        return e == null ? 0 : e.rating;
    }

    public static int parseYear(String year) {
        if (year == null) return 0;
        try {
            String digits = year.trim();
            if (digits.length() >= 4) digits = digits.substring(0, 4);
            return Integer.parseInt(digits);
        } catch (Exception ignored) {
            return 0;
        }
    }
}
