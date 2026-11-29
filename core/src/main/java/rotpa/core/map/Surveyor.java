package rotpa.core.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import rotpa.core.loc.Loc;

/**
 * "What is within R light-years of the cursor": a Euclidean circle around
 * the cursor cell's centre (inclusive), answering counts plus the nearest
 * items with their offsets. The radius is the surveyor's only state: default
 * 10 ly, steps of 5, from 5 to 30.
 */
public final class Surveyor {
    public static final int DEFAULT_RADIUS = 10;
    public static final int STEP = 5;
    public static final int MIN_RADIUS = 5;
    public static final int MAX_RADIUS = 30;

    private int radius = DEFAULT_RADIUS;

    public int radius() {
        return radius;
    }

    /** Widens by one step; false (unchanged) at the maximum. */
    public boolean grow() {
        if (radius >= MAX_RADIUS) {
            return false;
        }
        radius = Math.min(MAX_RADIUS, radius + STEP);
        return true;
    }

    /** Narrows by one step; false (unchanged) at the minimum. */
    public boolean shrink() {
        if (radius <= MIN_RADIUS) {
            return false;
        }
        radius = Math.max(MIN_RADIUS, radius - STEP);
        return true;
    }

    public void reset() {
        radius = DEFAULT_RADIUS;
    }

    /** One thing inside the circle, with its offset from the cursor cell in whole cells. */
    public record Hit(MapEntity entity, double distance, int offsetEast, int offsetNorth) {
        public String offsetText(boolean shortened) {
            return Compass.offsets(offsetEast, offsetNorth, shortened);
        }
    }

    /** All the hits that share a group value, with the nearest of them. */
    public record Group(Object group, int count, Hit nearest) {
    }

    /**
     * A survey's answer: the radius used, how many matched, the groups (most
     * members first, then nearest; empty when no grouping was asked) and up to
     * the requested number of nearest hits.
     */
    public record Survey(int radius, int total, List<Group> groups, List<Hit> nearest) {
    }

    /**
     * Surveys around the cursor cell. {@code include} (null for all) picks the
     * entities, {@code groupBy} (null for none) names each hit's group, e.g.
     * a system's owner; {@code nearestLimit} caps the nearest list.
     */
    public Survey survey(MapIndex map, int cursorEast, int cursorNorth, Predicate<MapEntity> include,
            Function<MapEntity, Object> groupBy, int nearestLimit) {
        List<Hit> hits = new ArrayList<Hit>();
        int n = map == null ? 0 : map.size();
        for (int i = 0; i < n; i++) {
            double d = Compass.distance(cursorEast, cursorNorth, map.east(i), map.north(i));
            if (d > radius) {
                continue;
            }
            MapEntity e = map.get(i);
            if (include != null && !include.test(e)) {
                continue;
            }
            hits.add(new Hit(e, d, Grid.unitCentre(map.east(i)) - cursorEast,
                    Grid.unitCentre(map.north(i)) - cursorNorth));
        }
        // Nearest first, ties in index order (the hits were gathered in index order; sort is stable).
        hits.sort(Comparator.comparingDouble(Hit::distance));

        List<Group> groups = new ArrayList<Group>();
        if (groupBy != null) {
            Map<Object, int[]> counts = new LinkedHashMap<Object, int[]>();
            Map<Object, Hit> nearest = new LinkedHashMap<Object, Hit>();
            for (Hit h : hits) {
                Object g = groupBy.apply(h.entity());
                counts.computeIfAbsent(g, k -> new int[1])[0]++;
                nearest.putIfAbsent(g, h);
            }
            for (Map.Entry<Object, int[]> en : counts.entrySet()) {
                groups.add(new Group(en.getKey(), en.getValue()[0], nearest.get(en.getKey())));
            }
            // Most members first; ties by nearest member (insertion order is nearest-first already).
            groups.sort(Comparator.comparingInt((Group g) -> -g.count()));
        }
        int limit = Math.max(0, Math.min(nearestLimit, hits.size()));
        return new Survey(radius, hits.size(), groups, new ArrayList<Hit>(hits.subList(0, limit)));
    }

    /** "Radius 10 light years". */
    public static String radiusText(int radius) {
        return Loc.get(Compass.TABLE, "map.survey.radius", "radius", radius);
    }

    /** "Nothing within 10 light years". */
    public static String noneText(int radius) {
        return Loc.get(Compass.TABLE, "map.survey.none", "radius", radius);
    }
}
