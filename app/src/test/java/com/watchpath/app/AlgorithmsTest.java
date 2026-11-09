package com.watchpath.app;

import com.watchpath.app.data.local.MediaEntity;
import com.watchpath.app.util.ListSorter;
import com.watchpath.app.util.WatchPathRecommender;
import com.watchpath.app.util.WatchPlanner;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** Unit tests for the four implemented algorithm categories. */
public class AlgorithmsTest {

    private static MediaEntity m(int id, String type, String title, double rating,
                                 String year, String status, long addedAt) {
        MediaEntity e = new MediaEntity();
        e.id = id;
        e.type = type;
        e.title = title;
        e.rating = rating;
        e.year = year;
        e.status = status;
        e.addedAt = addedAt;
        return e;
    }

    @Test
    public void mergeSortOrdersByRatingDescThenTitle() {
        List<MediaEntity> in = Arrays.asList(
                m(1, "movie", "Low", 5.0, "2010", "Planned", 1),
                m(2, "movie", "Zeta", 8.0, "2011", "Planned", 2),
                m(3, "movie", "Alpha", 8.0, "2012", "Planned", 3));

        List<MediaEntity> out = ListSorter.sort(in, ListSorter.SortBy.RATING_DESC);

        assertEquals("Alpha", out.get(0).title);
        assertEquals("Zeta", out.get(1).title);
        assertEquals("Low", out.get(2).title);
        assertEquals(3, in.size()); // input untouched (sort returns a copy)
    }

    @Test
    public void mergeSortIsStableForTies() {
        List<MediaEntity> in = Arrays.asList(
                m(1, "movie", "First", 8.0, "2010", "Planned", 1),
                m(2, "movie", "Second", 8.0, "2011", "Planned", 2));

        List<MediaEntity> out = ListSorter.sort(in, ListSorter.SortBy.RECENTLY_ADDED);
        assertEquals("Second", out.get(0).title);
        assertEquals("First", out.get(1).title);
    }

    @Test
    public void knapsackRespectsBudgetAndMaximizesValue() {
        List<MediaEntity> items = Arrays.asList(
                m(1, "movie", "A", 9.0, "2019", "Watching", 1),  // 110 min, value 100
                m(2, "movie", "B", 8.0, "2019", "Planned", 2),   // 110 min, value 85
                m(3, "tv", "C", 8.0, "2019", "Planned", 3));     // 45 min, value 85

        WatchPlanner.PlanResult plan = WatchPlanner.plan(items, 150);

        assertTrue(plan.totalMinutes <= 150);
        assertEquals(1, plan.picks.size());
        assertEquals("A", plan.picks.get(0).title); // highest value item that fits
    }

    @Test
    public void knapsackCanChooseMultipleTitles() {
        List<MediaEntity> items = Arrays.asList(
                m(1, "movie", "A", 9.0, "2019", "Watching", 1),
                m(2, "tv", "C", 8.0, "2019", "Planned", 3));

        WatchPlanner.PlanResult plan = WatchPlanner.plan(items, 200);

        assertEquals(2, plan.picks.size());
        assertEquals(155, plan.totalMinutes);
    }

    @Test
    public void dijkstraReturnsClosestTitlesFromSource() {
        MediaEntity source = m(1, "movie", "Source", 8.0, "2020", "Planned", 1);
        List<MediaEntity> items = new ArrayList<>();
        items.add(source);
        items.add(m(2, "movie", "Close", 8.1, "2020", "Planned", 2));
        items.add(m(3, "movie", "Far", 4.0, "1990", "Watched", 3));

        WatchPathRecommender.PathResult r =
                WatchPathRecommender.dijkstraSuggestions(items, source, 2);

        assertEquals(2, r.ordered.size());
        assertEquals("Close", r.ordered.get(0).title);
        assertTrue(r.totalCost > 0);
    }

    @Test
    public void primVisitsAllTitlesExactlyOnce() {
        MediaEntity source = m(1, "movie", "Source", 8.0, "2020", "Planned", 1);
        List<MediaEntity> items = Arrays.asList(
                source,
                m(2, "movie", "B", 7.5, "2019", "Planned", 2),
                m(3, "tv", "C", 6.0, "2010", "Watched", 3),
                m(4, "movie", "D", 8.5, "2021", "Watching", 4));

        WatchPathRecommender.PathResult r =
                WatchPathRecommender.primMarathonOrder(items, source);

        assertEquals(4, r.ordered.size());
        assertEquals("Source", r.ordered.get(0).title);
        assertTrue(r.totalCost > 0);
    }
}
