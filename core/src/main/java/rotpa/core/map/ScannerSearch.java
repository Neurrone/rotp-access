package rotpa.core.map;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import rotpa.core.search.TypeAheadSearch;

/**
 * Find on a map (after Civ V Access's scanner search): the scanner items
 * whose name matches a query, as one extra scanner category the scanner keys
 * walk like any other. Its subcategories are the taxonomy's categories, each
 * thing under the first category that holds it (so it is listed once), and
 * its items are ordered by how well the name matches (a name starting with
 * the query first), then nearest first. The module puts it last in the
 * taxonomy so the other categories keep their places.
 */
public final class ScannerSearch {
    private ScannerSearch() {
    }

    /** The id of the search results category. */
    public static final Object ID = "search";

    /**
     * The results category for query over the taxonomy, or null for a blank
     * query. name gives a thing's name as the player hears it.
     */
    public static ScannerCategory category(List<ScannerCategory> taxonomy, final String query,
            final Function<MapEntity, String> name, Supplier<String> label) {
        if (query == null || query.trim().isEmpty()) {
            return null;
        }
        final Predicate<MapEntity> matches = e -> TypeAheadSearch.tier(name.apply(e), query) >= 0;
        List<ScannerCategory.Sub> subs = new ArrayList<ScannerCategory.Sub>();
        final List<Predicate<MapEntity>> earlier = new ArrayList<Predicate<MapEntity>>();
        int order = 0;
        for (final ScannerCategory c : taxonomy) {
            final Predicate<MapEntity> inThis = e -> {
                for (ScannerCategory.Sub s : c.subcategories()) {
                    if (s.filter().test(e)) {
                        return true;
                    }
                }
                return false;
            };
            final List<Predicate<MapEntity>> before = new ArrayList<Predicate<MapEntity>>(earlier);
            subs.add(new ScannerCategory.Sub("search." + c.id(), c::labelText, order++, e -> {
                if (!matches.test(e) || !inThis.test(e)) {
                    return false;
                }
                for (Predicate<MapEntity> p : before) {
                    if (p.test(e)) {
                        return false;
                    }
                }
                return true;
            }));
            earlier.add(inThis);
        }
        return new ScannerCategory(ID, label, subs, e -> TypeAheadSearch.tier(name.apply(e), query));
    }
}
