package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

// Coordinates, the cell ladder, half-open tiling and the cell index.
class GridTest {

    @Test
    void frameConvertsGameToMapAndBack() {
        MapFrame f = new MapFrame(100, 50);
        assertEquals(0, f.east(100));
        assertEquals(0, f.north(50));
        assertEquals(3, f.east(103));
        // Game y grows downward: 2 ly up the screen is 2 north.
        assertEquals(2, f.north(48));
        assertEquals(-2, f.north(52));
        assertEquals(103, f.gameX(3));
        assertEquals(48, f.gameY(2));
        assertEquals(77.25, f.gameX(f.east(77.25)));
        assertEquals(12.5, f.gameY(f.north(12.5)));
    }

    @Test
    void ladderGrowsAndShrinksWithinBounds() {
        assertArrayEquals(new int[] {1, 3, 5, 9}, Grid.sizes());
        assertEquals(3, Grid.grow(1));
        assertEquals(5, Grid.grow(3));
        assertEquals(9, Grid.grow(5));
        assertEquals(9, Grid.grow(9));
        assertEquals(5, Grid.shrink(9));
        assertEquals(1, Grid.shrink(3));
        assertEquals(1, Grid.shrink(1));
        assertEquals(5, Grid.clamp(7));
        assertEquals(1, Grid.clamp(-4));
        assertEquals(9, Grid.clamp(40));
        assertTrue(Grid.isSize(5));
        assertFalse(Grid.isSize(7));
        assertEquals(1, Grid.DEFAULT_SIZE);
    }

    @Test
    void cellIsHalfOpenLowEdgeIn() {
        assertTrue(Grid.holds(0, 0, 1, -0.5, -0.5));
        assertFalse(Grid.holds(0, 0, 1, 0.5, 0));
        assertFalse(Grid.holds(0, 0, 1, 0, 0.5));
        assertTrue(Grid.holds(0, 0, 3, 1.49, -1.5));
        assertFalse(Grid.holds(0, 0, 3, 1.5, 0));
        assertEquals(-4.5, Grid.low(0, 9));
        assertEquals(4.5, Grid.high(0, 9));
    }

    @Test
    void cellsTileAtEverySize() {
        Random r = new Random(7);
        for (int size : Grid.sizes()) {
            for (int t = 0; t < 2000; t++) {
                double e = (r.nextDouble() - 0.5) * 60;
                double n = (r.nextDouble() - 0.5) * 60;
                int holders = 0;
                // Centres reachable from the origin by arrow steps of this size.
                for (int cx = -45; cx <= 45; cx++) {
                    for (int cy = -45; cy <= 45; cy++) {
                        if (cx % size == 0 && cy % size == 0 && Grid.holds(cx, cy, size, e, n)) {
                            holders++;
                        }
                    }
                }
                assertEquals(1, holders, "size " + size + " point " + e + "," + n);
            }
        }
    }

    @Test
    void edgePointsBelongToExactlyOneCell() {
        for (int size : Grid.sizes()) {
            double edge = Grid.high(0, size);
            assertFalse(Grid.holds(0, 0, size, edge, 0));
            assertTrue(Grid.holds(Grid.step(0, size, 1), 0, size, edge, 0));
        }
    }

    @Test
    void unitAndTileCentres() {
        assertEquals(0, Grid.unitCentre(0.49));
        assertEquals(1, Grid.unitCentre(0.5));
        assertEquals(0, Grid.unitCentre(-0.5));
        assertEquals(-1, Grid.unitCentre(-0.51));
        assertEquals(3, Grid.tileCentre(0, 3, 1.5));
        assertEquals(0, Grid.tileCentre(0, 3, 1.49));
        assertEquals(-3, Grid.tileCentre(0, 3, -1.51));
        assertEquals(10, Grid.tileCentre(1, 9, 9.0));
        for (int size : Grid.sizes()) {
            for (double v = -20; v < 20; v += 0.37) {
                int c = Grid.tileCentre(2, size, v);
                assertTrue(Grid.holds(c, 0, size, v, 0));
                assertEquals(0, Math.floorMod(c - 2, size));
            }
        }
    }

    @Test
    void stepMovesOneCell() {
        assertEquals(9, Grid.step(0, 9, 1));
        assertEquals(-3, Grid.step(0, 3, -1));
        assertEquals(4, Grid.step(4, 5, 0));
        assertEquals(4, Grid.halfWidth(9));
    }

    @Test
    void extentTestsTheCellSpan() {
        // A galaxy game box 0..20 x 0..10 with origin at game (5, 5).
        MapExtent x = MapExtent.ofGame(new MapFrame(5, 5), 0, 0, 20, 10);
        assertEquals(-5, x.lowEast());
        assertEquals(15, x.highEast());
        assertEquals(-5, x.lowNorth());
        assertEquals(5, x.highNorth());
        assertTrue(x.touches(15, 0, 1));
        assertTrue(x.touches(-5, 0, 1));
        assertFalse(x.touches(-6, 0, 1));
        assertFalse(x.touches(16, 0, 1));
        assertTrue(x.touches(0, 5, 1));
        assertFalse(x.touches(0, 6, 1));
        // A big cell reaches further.
        assertTrue(x.touches(19, 0, 9));
        assertFalse(x.touches(20, 0, 9));
    }

    @Test
    void indexBucketsByCellAtEverySize() {
        MapIndex m = MapWords.index(
                MapWords.at("a", 0.2, 0.1),
                MapWords.at("b", 0.49, -0.5),
                MapWords.at("c", 0.5, 0),
                MapWords.at("d", -4.5, 4.4),
                MapWords.at("e", 4.5, 0));
        assertEquals(List.of("a", "b"), keys(m.in(0, 0, 1)));
        assertEquals(List.of("c"), keys(m.in(1, 0, 1)));
        assertEquals(List.of("a", "b", "c"), keys(m.in(0, 0, 3)));
        assertEquals(List.of("a", "b", "c", "d"), keys(m.in(0, 0, 9)));
        assertEquals(4, m.countIn(0, 0, 9));
        assertEquals(0, m.countIn(50, 50, 9));
        assertEquals(List.of("e"), keys(m.in(9, 0, 9)));
        assertEquals(2, m.indexOf("c"));
        assertEquals("d", m.byKey("d").key());
        assertEquals(-1, m.indexOf("zz"));
    }

    @Test
    void indexBucketsAgreeWithHolds() {
        Random r = new Random(3);
        List<MapEntity> es = new ArrayList<MapEntity>();
        for (int i = 0; i < 3000; i++) {
            es.add(MapWords.at(i, (r.nextDouble() - 0.5) * 40, (r.nextDouble() - 0.5) * 40));
        }
        MapIndex m = new MapIndex(MapWords.ORIGIN, es);
        for (int size : Grid.sizes()) {
            for (int cx = -10; cx <= 10; cx += 3) {
                for (int cy = -10; cy <= 10; cy += 4) {
                    List<Object> want = new ArrayList<Object>();
                    for (int i = 0; i < m.size(); i++) {
                        if (Grid.holds(cx, cy, size, m.east(i), m.north(i))) {
                            want.add(m.get(i).key());
                        }
                    }
                    assertEquals(want, keys(m.in(cx, cy, size)));
                }
            }
        }
    }

    @Test
    void indexLeavesOutBadEntitiesAndKeepsFirstDuplicate() {
        MapIndex m = new MapIndex(MapWords.ORIGIN, java.util.Arrays.asList(
                MapWords.at("a", 1, 1),
                MapEntity.of(null, "x", 0, 0),
                MapEntity.of("nan", "x", Float.NaN, 0),
                null,
                MapWords.at("a", 5, 5)));
        assertEquals(2, m.size());
        assertEquals(0, m.indexOf("a"));
        assertEquals(1.0, m.east(0));
        assertEquals(1.0, m.north(0));
    }

    static List<Object> keys(List<MapEntity> es) {
        List<Object> out = new ArrayList<Object>();
        for (MapEntity e : es) {
            out.add(e.key());
        }
        return out;
    }
}
