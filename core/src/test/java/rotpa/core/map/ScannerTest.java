package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rotpa.core.map.ScannerCursor.Answer;

// The scanner: skipping empty scopes, wrapping, arming, ordering and re-seating.
class ScannerTest {

    @BeforeEach
    void words() {
        MapWords.install();
    }

    private static ScannerCategory.Sub sub(Object id, int order, Object kind) {
        return new ScannerCategory.Sub(id, () -> String.valueOf(id), order, e -> kind.equals(e.kind()));
    }

    private static ScannerCategory.Sub all(Object id) {
        return new ScannerCategory.Sub(id, () -> String.valueOf(id), 0, e -> true);
    }

    /** Systems (all, star, colony), Nebulae (empty), Fleets (all, fleet). */
    private static List<ScannerCategory> taxonomy() {
        return List.of(
                ScannerCategory.of("systems", () -> "Systems", List.of(
                        all("systems.all"), sub("systems.stars", 1, "star"), sub("systems.colonies", 2, "colony"))),
                ScannerCategory.of("nebulae", () -> "Nebulae", List.of(sub("nebulae.all", 0, "nebula"))),
                ScannerCategory.of("fleets", () -> "Fleets", List.of(sub("fleets.all", 0, "fleet"))));
    }

    private static MapIndex galaxy() {
        return MapWords.index(
                MapWords.at("sol", "star", 0, 0),
                MapWords.at("far", "star", 0, 20),
                MapWords.at("col", "colony", 5, 0),
                MapWords.at("f1", "fleet", -3, 0),
                MapWords.at("f2", "fleet", 0, -8));
    }

    private static Scanner.Query q(MapIndex m, int e, int n) {
        return new Scanner.Query(taxonomy(), m, e, n);
    }

    @Test
    void firstPressHoldsThenMoves() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        Scanner.Result r = s.item(1, q(m, 0, 0));
        assertEquals(Answer.SCOPE, r.answer());
        assertEquals("systems", r.category().id());
        assertEquals("systems.all", r.subcategory().id());
        assertEquals("sol", r.item().entity().key());
        assertEquals(0, r.index());
        assertEquals(5, r.count());
        r = s.item(1, q(m, 0, 0));
        assertEquals(Answer.INSTANCE, r.answer());
        assertEquals("f1", r.item().entity().key());
        assertEquals("3 west", r.item().offsetText(false));
        assertEquals(3.0, r.item().distance(), 1e-6);
    }

    @Test
    void itemsAreNearestFirstAndWrap() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        s.current(q(m, 0, 0));
        List<Object> seen = new ArrayList<Object>();
        for (int i = 0; i < 5; i++) {
            seen.add(s.item(1, q(m, 0, 0)).item().entity().key());
        }
        assertEquals(List.of("f1", "col", "f2", "far", "sol"), seen);
        assertEquals("far", s.item(-1, q(m, 0, 0)).item().entity().key());
    }

    @Test
    void categoriesSkipEmptyAndWrap() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        s.current(q(m, 0, 0));
        Scanner.Result r = s.category(1, q(m, 0, 0));
        assertEquals("fleets", r.category().id());
        assertEquals(Answer.SCOPE, r.answer());
        assertEquals("f1", r.item().entity().key());
        r = s.category(1, q(m, 0, 0));
        assertEquals("systems", r.category().id());
        r = s.category(-1, q(m, 0, 0));
        assertEquals("fleets", r.category().id());
    }

    @Test
    void subcategoriesSkipEmptyWrapAndAreRemembered() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        s.current(q(m, 0, 0));
        Scanner.Result r = s.subcategory(1, q(m, 0, 0));
        assertEquals("systems.stars", r.subcategory().id());
        assertEquals(2, r.count());
        r = s.subcategory(1, q(m, 0, 0));
        assertEquals("systems.colonies", r.subcategory().id());
        r = s.subcategory(1, q(m, 0, 0));
        assertEquals("systems.all", r.subcategory().id());
        s.subcategory(-1, q(m, 0, 0));
        // Away to fleets and back: systems reopens at colonies.
        s.category(1, q(m, 0, 0));
        r = s.category(1, q(m, 0, 0));
        assertEquals("systems.colonies", r.subcategory().id());
        assertEquals("col", r.item().entity().key());
        // Colonies emptied: systems reopens at its first holding subcategory.
        MapIndex noColony = MapWords.index(MapWords.at("sol", "star", 0, 0), MapWords.at("f1", "fleet", -3, 0));
        s.category(1, q(noColony, 0, 0));
        r = s.category(1, q(noColony, 0, 0));
        assertEquals("systems.all", r.subcategory().id());
    }

    @Test
    void reseatsByKeyAfterTheCursorMoves() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        s.current(q(m, 0, 0));
        s.item(1, q(m, 0, 0)); // f1
        Scanner.Result r = s.item(1, q(m, 0, 0)); // col
        assertEquals("col", r.item().entity().key());
        // The player walks to (0, 19): the list re-sorts (far, sol, ...), but the scanner
        // still stands on col and steps on from it.
        Scanner.Result here = s.current(q(m, 0, 19));
        assertEquals("col", here.item().entity().key());
        assertEquals(Answer.INSTANCE, here.answer());
        List<Object> order = keys(Scanner.scope(q(m, 0, 19), 0, 0));
        int at = order.indexOf("col");
        r = s.item(1, q(m, 0, 19));
        assertEquals(order.get((at + 1) % order.size()), r.item().entity().key());
    }

    @Test
    void reseatsAfterARebuildAndFallsBackWhenGone() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        s.current(q(m, 0, 0));
        s.item(1, q(m, 0, 0)); // f1, index 1
        s.item(1, q(m, 0, 0)); // col, index 2
        // Rebuilt with a new nearer thing: col moved to index 3, and the step goes on from it.
        MapIndex grown = MapWords.index(
                MapWords.at("new", "star", 1, 0),
                MapWords.at("sol", "star", 0, 0),
                MapWords.at("far", "star", 0, 20),
                MapWords.at("col", "colony", 5, 0),
                MapWords.at("f1", "fleet", -3, 0),
                MapWords.at("f2", "fleet", 0, -8));
        Scanner.Result r = s.item(1, q(grown, 0, 0));
        assertEquals("f2", r.item().entity().key());
        assertEquals(4, r.index());
        // f2 vanishes: the settled index stands (clamped to the scope).
        MapIndex shrunk = MapWords.index(MapWords.at("sol", "star", 0, 0), MapWords.at("x", "star", 0, 2));
        r = s.current(q(shrunk, 0, 0));
        assertEquals("sol", r.item().entity().key());
    }

    @Test
    void alternativeSortKeyOrdersFirst() {
        // Valid destinations by travel turns (supplied), ties by distance.
        Map<Object, Double> turns = Map.of("sol", 3.0, "far", 1.0, "col", 3.0);
        ScannerCategory dest = new ScannerCategory("dest", () -> "Valid destinations",
                List.of(new ScannerCategory.Sub("dest.all", null, 0, e -> turns.containsKey(e.key()))),
                e -> turns.get(e.key()));
        Scanner.Query query = new Scanner.Query(List.of(dest), galaxy(), 0, 0);
        assertEquals(List.of("far", "sol", "col"), keys(Scanner.scope(query, 0, 0)));
        Scanner s = new Scanner();
        assertTrue(s.open("dest", query));
        assertFalse(s.open("nope", query));
        // The press after open() says where it stands.
        Scanner.Result r = s.item(1, query);
        assertEquals(Answer.SCOPE, r.answer());
        assertEquals("far", r.item().entity().key());
        assertEquals("Valid destinations", r.category().labelText());
        assertEquals("sol", s.item(1, query).item().entity().key());
    }

    @Test
    void subcategoriesFollowExplicitOrder() {
        ScannerCategory c = ScannerCategory.of("systems", null, List.of(
                sub("empire.b", 1000, "star"), sub("yours", 0, "colony"), sub("empire.a", 1000, "star"),
                all("all")));
        List<Object> ids = new ArrayList<Object>();
        for (ScannerCategory.Sub s : c.subcategories()) {
            ids.add(s.id());
        }
        // Stable: equal orders keep list order; the per-empire ones last.
        assertEquals(List.of("yours", "all", "empire.b", "empire.a"), ids);
        assertEquals("systems", c.labelText());
        assertThrows(IllegalArgumentException.class, () -> new ScannerCategory.Sub(null, null, 0, e -> true));
    }

    @Test
    void emptyTaxonomyAndEmptyGalaxy() {
        Scanner s = new Scanner();
        Scanner.Result r = s.item(1, new Scanner.Query(null, galaxy(), 0, 0));
        assertEquals(Answer.EMPTY, r.answer());
        assertNull(r.category());
        assertNull(r.item());
        r = s.category(1, new Scanner.Query(taxonomy(), MapWords.index(), 0, 0));
        assertEquals(Answer.EMPTY, r.answer());
        assertEquals("systems", r.category().id());
        assertEquals(0, r.count());
        assertEquals("Nothing to scan", Scanner.emptyText());
    }

    @Test
    void firstPressSkipsAnEmptyScopeAndCategoriesAreFoundById() {
        Scanner s = new Scanner();
        MapIndex m = galaxy();
        // A screen's own category first, whose first subcategory is empty.
        List<ScannerCategory> withTab = new ArrayList<ScannerCategory>();
        withTab.add(ScannerCategory.of("tab", () -> "Tab", List.of(sub("tab.none", 0, "nothing"),
                sub("tab.colonies", 1, "colony"))));
        withTab.addAll(taxonomy());
        Scanner.Result r = s.category(1, new Scanner.Query(withTab, m, 0, 0));
        assertEquals(Answer.SCOPE, r.answer());
        assertEquals("tab.colonies", r.subcategory().id());
        r = s.category(1, new Scanner.Query(withTab, m, 0, 0));
        assertEquals("systems", r.category().id());
        // The tab's category goes (back to the main map): still in Systems.
        r = s.item(1, q(m, 0, 0));
        assertEquals("systems", r.category().id());
        r = s.category(1, q(m, 0, 0));
        assertEquals("fleets", r.category().id());
        // A fresh scanner whose first scope and category are empty moves on to one that holds something.
        Scanner fresh = new Scanner();
        List<ScannerCategory> emptyFirst = new ArrayList<ScannerCategory>();
        emptyFirst.add(ScannerCategory.of("tab", () -> "Tab", List.of(sub("tab.none", 0, "nothing"))));
        emptyFirst.addAll(taxonomy());
        r = fresh.current(new Scanner.Query(emptyFirst, m, 0, 0));
        assertEquals(Answer.INSTANCE, r.answer());
        assertEquals("systems", r.category().id());
    }

    @Test
    void scopeEmptiedUnderTheCursor() {
        Scanner s = new Scanner();
        s.current(q(galaxy(), 0, 0));
        s.category(1, q(galaxy(), 0, 0)); // fleets
        Scanner.Result r = s.item(1, q(MapWords.index(MapWords.at("sol", "star", 0, 0)), 0, 0));
        assertEquals(Answer.EMPTY, r.answer());
        assertEquals("fleets", r.category().id());
        // Cycling leaves the empty scope.
        r = s.category(1, q(MapWords.index(MapWords.at("sol", "star", 0, 0)), 0, 0));
        assertEquals("systems", r.category().id());
    }

    @Test
    void cursorAndTableDirectly() {
        ScannerTable t = new ScannerTable(new int[][] {{0, 2}, {0}, {3, 0, 1}}, null);
        ScannerCursor c = new ScannerCursor();
        assertTrue(c.arm());
        assertFalse(c.arm());
        assertEquals(Answer.SCOPE, c.cycleCategory(1, t));
        assertEquals(2, c.category());
        assertEquals(0, c.subcategory());
        assertEquals(Answer.SCOPE, c.cycleSubcategory(1, t));
        assertEquals(2, c.subcategory());
        assertEquals(Answer.SCOPE, c.cycleCategory(1, t));
        assertEquals(0, c.category());
        assertEquals(1, c.subcategory());
        // Back to category 2 remembers subcategory 2 by index (unnamed columns).
        c.cycleCategory(-1, t);
        assertEquals(2, c.subcategory());
        assertEquals(Answer.INSTANCE, c.step(-1, t));
        assertEquals(0, c.index());
        c.forget();
        assertTrue(c.arm());
        assertEquals(Answer.EMPTY, new ScannerCursor().hold(new ScannerTable(null, null)));
    }

    @Test
    void searchResultsListEachMatchOnceBestMatchFirst() {
        MapIndex m = MapWords.index(
                MapWords.at("Solaris", "star", 0, 1),
                MapWords.at("Asol", "star", 0, 30),
                MapWords.at("Sol", "colony", 0, 40),
                MapWords.at("Sol fleet", "fleet", 0, 2),
                MapWords.at("Vega", "star", 0, 3));
        List<ScannerCategory> tax = new ArrayList<ScannerCategory>(taxonomy());
        ScannerCategory results = ScannerSearch.category(tax, "sol", e -> String.valueOf(e.key()), () -> "Results");
        tax.add(results);
        Scanner.Query query = new Scanner.Query(tax, m, 0, 0);
        int last = tax.size() - 1;
        // Under Systems (its "all" holds everything), each match once, by match then distance:
        // whole-word starts (the fleet nearer than Sol), then a prefix, then mid-word.
        List<Scanner.Item> systems = Scanner.scope(query, last, 0);
        assertEquals(List.of("Sol fleet", "Sol", "Solaris", "Asol"),
                systems.stream().map(i -> i.entity().key()).toList());
        assertTrue(Scanner.scope(query, last, 2).isEmpty()); // the fleet was listed under Systems already
        assertTrue(Scanner.scope(query, last, 1).isEmpty());
        assertNull(ScannerSearch.category(tax, "  ", e -> "", () -> ""));
        Scanner s = new Scanner();
        assertTrue(s.open(ScannerSearch.ID, query));
        assertEquals("Sol fleet", s.current(query).item().entity().key());
    }

    @Test
    void fiftyThousandEntities() {
        Random r = new Random(5);
        List<MapEntity> es = new ArrayList<MapEntity>();
        String[] kinds = {"star", "colony", "fleet", "nebula"};
        for (int i = 0; i < 50_000; i++) {
            es.add(MapWords.at(i, kinds[i % 4], (r.nextDouble() - 0.5) * 1000, (r.nextDouble() - 0.5) * 1000));
        }
        MapIndex m = new MapIndex(MapWords.ORIGIN, es);
        Scanner s = new Scanner();
        Scanner.Result first = s.current(q(m, 0, 0));
        Scanner.Result next = s.item(1, q(m, 0, 0));
        assertEquals(50_000, next.count());
        assertTrue(next.item().distance() >= first.item().distance());
    }

    @Test
    void walkKeepsItsOrder() {
        List<Object> nearest = List.of("c", "a", "d");
        assertArrayEquals(new int[] {1, 0, 2}, ScannerWalk.ordering(nearest, List.of("a", "gone", "c")));
        assertArrayEquals(new int[] {0, 1, 2}, ScannerWalk.ordering(nearest, null));
        assertArrayEquals(new int[0], ScannerWalk.ordering(List.of(), List.of("a")));
        List<Object> keys = List.of("a", "b", "c");
        assertEquals(0, ScannerWalk.land(1, keys, null, false, false));
        assertEquals(1, ScannerWalk.land(1, keys, "a", false, true));
        assertEquals(2, ScannerWalk.land(-1, keys, "a", false, true));
        assertEquals(0, ScannerWalk.land(1, keys, "c", true, false));
        assertEquals(2, ScannerWalk.land(-1, keys, "gone", true, false));
        assertEquals(0, ScannerWalk.land(1, keys, "gone", true, false));
        assertEquals(-1, ScannerWalk.land(1, List.of(), "a", true, false));
        ScannerWalk w = new ScannerWalk();
        assertFalse(w.sweeping(0, 1, 2));
        w.anchor(0, 1, 2, keys);
        assertTrue(w.sweeping(0, 1, 2));
        assertFalse(w.sweeping(0, 1, 3));
        assertFalse(w.sweeping(1, 1, 2));
        assertEquals(keys, w.order());
        w.forget();
        assertNull(w.order());
    }

    private static List<Object> keys(List<Scanner.Item> items) {
        List<Object> out = new ArrayList<Object>();
        for (Scanner.Item i : items) {
            out.add(i.entity().key());
        }
        return out;
    }
}
