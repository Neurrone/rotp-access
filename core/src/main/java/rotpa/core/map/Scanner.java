package rotpa.core.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

import rotpa.core.loc.Loc;

/**
 * The scanner: category / subcategory / item over a module-supplied taxonomy,
 * rebuilt from the live index on every press and re-seated by key.
 *
 * <p>Items in a scope are ordered by the category's {@code sortKey} when it
 * has one (ascending; NaN last), then by distance from the cursor cell's
 * centre, then by index order. The first press of any scanner key (and
 * {@link #current}) says where the cursor already is without moving it.</p>
 */
public final class Scanner {

    /** What one press reads: the taxonomy, the index and the cursor cell. */
    public record Query(List<ScannerCategory> taxonomy, MapIndex map, int fromEast, int fromNorth) {
        public Query {
            taxonomy = taxonomy == null ? Collections.<ScannerCategory>emptyList() : taxonomy;
        }
    }

    /**
     * One item of a scope: the entity, its distance from the cursor cell's
     * centre, and its offset from the cursor cell in whole cells (unit-cell
     * rounding, as coordinates are spoken).
     */
    public record Item(MapEntity entity, double distance, int offsetEast, int offsetNorth) {
        /** The offset in words, "3 east, 2 north" (short form "3e, 2n"). */
        public String offsetText(boolean shortened) {
            return Compass.offsets(offsetEast, offsetNorth, shortened);
        }
    }

    /**
     * What a press landed on. {@code category} / {@code subcategory} are null
     * only when the taxonomy is empty; {@code item} is null when the scope is
     * empty. {@code index} is 0-based within {@code count}.
     */
    public record Result(ScannerCursor.Answer answer, ScannerCategory category, ScannerCategory.Sub subcategory,
            Item item, int index, int count) {
    }

    private final ScannerCursor cursor = new ScannerCursor();

    /** Ctrl+PgUp / Ctrl+PgDn. */
    public Result category(int delta, Query q) {
        return press(Move.CATEGORY, delta, q);
    }

    /** Ctrl+Shift+PgUp / Ctrl+Shift+PgDn. */
    public Result subcategory(int delta, Query q) {
        return press(Move.SUBCATEGORY, delta, q);
    }

    /** Alt+PgUp / Alt+PgDn. */
    public Result item(int delta, Query q) {
        return press(Move.ITEM, delta, q);
    }

    /** The item the scanner stands on, re-seated, without moving (Alt+Home, Alt+End). */
    public Result current(Query q) {
        return press(Move.NONE, 0, q);
    }

    /**
     * Points the scanner at a category (and its first holding subcategory) by
     * id, e.g. "valid destinations" on entering targeting mode. The next
     * scanner press then says where it stands instead of moving. False when
     * the taxonomy has no such category.
     */
    public boolean open(Object categoryId, Query q) {
        for (int c = 0; c < q.taxonomy().size(); c++) {
            if (q.taxonomy().get(c).id().equals(categoryId)) {
                ScannerTable t = table(q);
                cursor.point(c, t.firstHolding(c), 0, t);
                this.categoryId = categoryId;
                cursor.landed(null);
                cursor.disarm();
                return true;
            }
        }
        return false;
    }

    /** Forgets the position and disarms: another game, or the mod torn down. */
    public void forget() {
        cursor.forget();
        categoryId = null;
    }

    private enum Move {
        NONE, CATEGORY, SUBCATEGORY, ITEM
    }

    // The id of the category the cursor was last in: a taxonomy that gained or
    // lost a category before it (a screen's own first category) finds it again.
    private Object categoryId;

    private Result press(Move move, int delta, Query q) {
        ScannerTable table = table(q);
        if (categoryId != null) {
            for (int c = 0; c < q.taxonomy().size(); c++) {
                if (q.taxonomy().get(c).id().equals(categoryId)) {
                    cursor.seatCategory(c, table);
                    break;
                }
            }
        }
        ScannerCursor.Answer answer;
        boolean arming = cursor.arm();
        if (arming || move == Move.NONE) {
            answer = arming ? cursor.holdOrFirst(table) : cursor.hold(table);
            List<Item> items = scope(q, cursor.category(), cursor.subcategory());
            cursor.reseat(table, keys(items));
            if (move == Move.NONE && answer == ScannerCursor.Answer.SCOPE) {
                answer = ScannerCursor.Answer.INSTANCE;
            }
            return finish(answer, q, items);
        }
        cursor.settle(table);
        int cat = cursor.category();
        int sub = cursor.subcategory();
        List<Item> items = scope(q, cat, sub);
        cursor.reseat(table, keys(items));
        switch (move) {
            case CATEGORY:
                answer = cursor.cycleCategory(delta, table);
                break;
            case SUBCATEGORY:
                answer = cursor.cycleSubcategory(delta, table);
                break;
            default:
                answer = cursor.step(delta, table);
                break;
        }
        if (cursor.category() != cat || cursor.subcategory() != sub) {
            items = scope(q, cursor.category(), cursor.subcategory());
        }
        return finish(answer, q, items);
    }

    private Result finish(ScannerCursor.Answer answer, Query q, List<Item> items) {
        cursor.landed(keys(items));
        ScannerCategory cat = cursor.category() < q.taxonomy().size() ? q.taxonomy().get(cursor.category()) : null;
        categoryId = cat == null ? null : cat.id();
        ScannerCategory.Sub sub = cat != null && cursor.subcategory() < cat.subcategories().size()
                ? cat.subcategories().get(cursor.subcategory()) : null;
        Item item = cursor.index() < items.size() ? items.get(cursor.index()) : null;
        if (item == null) {
            answer = ScannerCursor.Answer.EMPTY;
        }
        return new Result(answer, cat, sub, item, cursor.index(), items.size());
    }

    private static List<Object> keys(List<Item> items) {
        List<Object> keys = new ArrayList<Object>(items.size());
        for (Item i : items) {
            keys.add(i.entity().key());
        }
        return keys;
    }

    /** The counts table for a query: one row per category, one column per subcategory. */
    public static ScannerTable table(Query q) {
        List<ScannerCategory> tax = q.taxonomy();
        int[][] counts = new int[tax.size()][];
        Object[][] labels = new Object[tax.size()][];
        MapIndex map = q.map();
        int n = map == null ? 0 : map.size();
        for (int c = 0; c < tax.size(); c++) {
            List<ScannerCategory.Sub> subs = tax.get(c).subcategories();
            counts[c] = new int[subs.size()];
            labels[c] = new Object[subs.size()];
            for (int s = 0; s < subs.size(); s++) {
                labels[c][s] = subs.get(s).id();
                int count = 0;
                for (int i = 0; i < n; i++) {
                    if (subs.get(s).filter().test(map.get(i))) {
                        count++;
                    }
                }
                counts[c][s] = count;
            }
        }
        return new ScannerTable(counts, labels);
    }

    /** One scope's items, in the order the scanner walks them. */
    public static List<Item> scope(Query q, int category, int subcategory) {
        MapIndex map = q.map();
        if (map == null || category < 0 || category >= q.taxonomy().size()) {
            return Collections.emptyList();
        }
        ScannerCategory cat = q.taxonomy().get(category);
        if (subcategory < 0 || subcategory >= cat.subcategories().size()) {
            return Collections.emptyList();
        }
        ScannerCategory.Sub sub = cat.subcategories().get(subcategory);
        List<Ranked> ranked = new ArrayList<Ranked>();
        ToDoubleFunction<MapEntity> sortKey = cat.sortKey();
        for (int i = 0; i < map.size(); i++) {
            MapEntity e = map.get(i);
            if (!sub.filter().test(e)) {
                continue;
            }
            double d = Compass.distance(q.fromEast(), q.fromNorth(), map.east(i), map.north(i));
            double primary = sortKey == null ? 0.0 : sortKey.applyAsDouble(e);
            ranked.add(new Ranked(i, primary, d));
        }
        ranked.sort(Comparator.comparingDouble(Ranked::primary)
                .thenComparingDouble(Ranked::distance)
                .thenComparingInt(Ranked::index));
        List<Item> items = new ArrayList<Item>(ranked.size());
        for (Ranked r : ranked) {
            items.add(new Item(map.get(r.index()), r.distance(),
                    Grid.unitCentre(map.east(r.index())) - q.fromEast(),
                    Grid.unitCentre(map.north(r.index())) - q.fromNorth()));
        }
        return items;
    }

    private record Ranked(int index, double primary, double distance) {
    }

    /** "Nothing to scan": the scope or the whole taxonomy is empty. */
    public static String emptyText() {
        return Loc.get(Compass.TABLE, "map.scanner.empty");
    }
}
