package rotpa.core.map;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rotpa.contracts.ModLog;

/**
 * The map's entities at one moment, in map coordinates, bucketed by unit
 * cell. Built by the module from live game state (already filtered by the
 * player's fog) whenever a cheap game-state key changes; never per frame.
 *
 * <p>A cell of any ladder size is exactly the union of its s*s unit cells,
 * so "what is in this cell" reads at most 81 buckets. Sweeps, scanner and
 * surveyor scan the whole list linearly per keypress, which is fine at
 * 50,000 entities.</p>
 *
 * <p>An index may be layered over a base ({@link #MapIndex(MapIndex, List)}):
 * the things that never move (star systems, nebulae), bucketed once, under
 * the few that do (fleets, transports, monsters), bucketed per read. The
 * layers read as one index: the base's entities first, then the layer's.</p>
 *
 * <p>Entities with a null key or a non-finite position are left out of the
 * index and logged; a duplicate key is logged and {@link #indexOf} answers
 * the first.</p>
 */
public final class MapIndex {
    private final MapFrame frame;
    private final MapIndex base;
    private final int offset;
    private final List<MapEntity> own;
    private final List<MapEntity> entities;
    private final double[] east;
    private final double[] north;
    private final Map<Object, Integer> byKey;
    private final Map<Long, int[]> buckets;

    public MapIndex(MapFrame frame, List<? extends MapEntity> source) {
        this(frame, null, source);
    }

    /** The entities of source over those of base (same frame), read as one index. */
    public MapIndex(MapIndex base, List<? extends MapEntity> source) {
        this(base.frame, base, source);
    }

    private MapIndex(MapFrame frame, MapIndex base, List<? extends MapEntity> source) {
        if (frame == null) {
            throw new IllegalArgumentException("MapIndex needs a frame");
        }
        this.frame = frame;
        this.base = base;
        this.offset = base == null ? 0 : base.size();
        List<MapEntity> kept = new ArrayList<MapEntity>(source == null ? 0 : source.size());
        if (source != null) {
            for (MapEntity e : source) {
                if (e == null || e.key() == null) {
                    ModLog.error("map entity without a key left out of the index: " + e, null);
                    continue;
                }
                if (!Float.isFinite(e.gameX()) || !Float.isFinite(e.gameY())) {
                    ModLog.error("map entity with a non-finite position left out of the index: " + e, null);
                    continue;
                }
                kept.add(e);
            }
        }
        this.own = Collections.unmodifiableList(kept);
        this.entities = base == null ? own : new AbstractList<MapEntity>() {
            @Override
            public MapEntity get(int i) {
                return MapIndex.this.get(i);
            }

            @Override
            public int size() {
                return MapIndex.this.size();
            }
        };
        int n = kept.size();
        east = new double[n];
        north = new double[n];
        byKey = new HashMap<Object, Integer>(n * 2);
        Map<Long, Integer> counts = new HashMap<Long, Integer>();
        long[] cells = new long[n];
        for (int i = 0; i < n; i++) {
            MapEntity e = kept.get(i);
            east[i] = frame.east(e.gameX());
            north[i] = frame.north(e.gameY());
            if ((base != null && base.indexOf(e.key()) >= 0) || byKey.putIfAbsent(e.key(), i) != null) {
                ModLog.error("duplicate map entity key " + e.key() + "; the first is kept for lookups", null);
            }
            cells[i] = pack(Grid.unitCentre(east[i]), Grid.unitCentre(north[i]));
            counts.merge(cells[i], 1, Integer::sum);
        }
        buckets = new HashMap<Long, int[]>(counts.size() * 2);
        Map<Long, Integer> fill = new HashMap<Long, Integer>(counts.size() * 2);
        for (int i = 0; i < n; i++) {
            int[] b = buckets.computeIfAbsent(cells[i], c -> new int[counts.get(c)]);
            int at = fill.merge(cells[i], 1, Integer::sum) - 1;
            b[at] = offset + i;
        }
    }

    private static long pack(int x, int y) {
        return ((long) x << 32) | (y & 0xffffffffL);
    }

    public MapFrame frame() {
        return frame;
    }

    public int size() {
        return offset + own.size();
    }

    public MapEntity get(int i) {
        return i < offset ? base.get(i) : own.get(i - offset);
    }

    /** All indexed entities, in build order (the base's first). */
    public List<MapEntity> entities() {
        return entities;
    }

    /** Light-years east of the origin of entity i. */
    public double east(int i) {
        return i < offset ? base.east(i) : east[i - offset];
    }

    /** Light-years north of the origin of entity i. */
    public double north(int i) {
        return i < offset ? base.north(i) : north[i - offset];
    }

    /** The index of the entity with this key, or -1. */
    public int indexOf(Object key) {
        if (key == null) {
            return -1;
        }
        int b = base == null ? -1 : base.indexOf(key);
        if (b >= 0) {
            return b;
        }
        Integer i = byKey.get(key);
        return i == null ? -1 : offset + i;
    }

    /** The entity with this key, or null. */
    public MapEntity byKey(Object key) {
        int i = indexOf(key);
        return i < 0 ? null : get(i);
    }

    // This layer's and the base's bucket at one unit cell, or null for none.
    private void bucketsAt(long cell, List<int[]> found) {
        if (base != null) {
            base.bucketsAt(cell, found);
        }
        int[] b = buckets.get(cell);
        if (b != null) {
            found.add(b);
        }
    }

    /** Indices of the entities in a cell, in build order. */
    public int[] indicesIn(int centreEast, int centreNorth, int size) {
        int h = Grid.halfWidth(size);
        int total = 0;
        List<int[]> found = new ArrayList<int[]>();
        for (int x = centreEast - h; x <= centreEast + h; x++) {
            for (int y = centreNorth - h; y <= centreNorth + h; y++) {
                bucketsAt(pack(x, y), found);
            }
        }
        for (int[] b : found) {
            total += b.length;
        }
        int[] out = new int[total];
        int at = 0;
        for (int[] b : found) {
            System.arraycopy(b, 0, out, at, b.length);
            at += b.length;
        }
        Arrays.sort(out);
        return out;
    }

    /** The entities in a cell, in build order. */
    public List<MapEntity> in(int centreEast, int centreNorth, int size) {
        int[] idx = indicesIn(centreEast, centreNorth, size);
        List<MapEntity> out = new ArrayList<MapEntity>(idx.length);
        for (int i : idx) {
            out.add(get(i));
        }
        return out;
    }

    /** How many entities a cell holds. */
    public int countIn(int centreEast, int centreNorth, int size) {
        int h = Grid.halfWidth(size);
        int total = 0;
        List<int[]> found = new ArrayList<int[]>();
        for (int x = centreEast - h; x <= centreEast + h; x++) {
            for (int y = centreNorth - h; y <= centreNorth + h; y++) {
                found.clear();
                bucketsAt(pack(x, y), found);
                for (int[] b : found) {
                    total += b.length;
                }
            }
        }
        return total;
    }
}
