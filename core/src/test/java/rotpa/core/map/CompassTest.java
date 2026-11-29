package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// Compass words, offsets as words, headings and the straight-line skip.
class CompassTest {

    @BeforeEach
    void words() {
        MapWords.install();
    }

    @Test
    void bearingsAreClockwiseFromNorth() {
        assertEquals(0, Compass.bearing(0, 1), 1e-9);
        assertEquals(90, Compass.bearing(1, 0), 1e-9);
        assertEquals(180, Compass.bearing(0, -1), 1e-9);
        assertEquals(270, Compass.bearing(-1, 0), 1e-9);
        assertEquals(45, Compass.bearing(1, 1), 1e-9);
    }

    @Test
    void arcsAreCentredOnTheCompassPoints() {
        assertEquals("map.dir.north", Compass.keyForBearing(0));
        assertEquals("map.dir.north", Compass.keyForBearing(22.49));
        assertEquals("map.dir.northeast", Compass.keyForBearing(22.5));
        assertEquals("map.dir.north", Compass.keyForBearing(337.5));
        assertEquals("map.dir.northwest", Compass.keyForBearing(337.49));
        assertEquals("map.dir.south", Compass.keyForBearing(180));
        assertEquals("map.dir.north", Compass.keyForBearing16(11.24));
        assertEquals("map.dir.north_northeast", Compass.keyForBearing16(11.25));
        assertEquals("map.dir.north_northwest", Compass.keyForBearing16(348.74));
        assertEquals("map.dir.north", Compass.keyForBearing16(348.75));
        assertEquals("southwest", Compass.direction(-3, -3));
        assertEquals("east-northeast", Compass.direction16(5, 2));
    }

    @Test
    void offsetsAreEastWestFirstAndDropZeros() {
        assertEquals("3 east, 2 north", Compass.offsets(3, 2));
        assertEquals("1 west, 23 south", Compass.offsets(-1, -23));
        assertEquals("23 south", Compass.offsets(0, -23));
        assertEquals("4 west", Compass.offsets(-4, 0));
        assertEquals("here", Compass.offsets(0, 0));
        assertEquals("3e, 2n", Compass.offsets(3, 2, true));
        assertEquals("1w, 23s", Compass.offsets(-1, -23, true));
        assertEquals("here", Compass.offsets(0, 0, true));
    }

    @Test
    void offsetsBetweenRoundEachEndFirst() {
        // 0.4 rounds to 0 and 2.6 to 3: 3 east, not round(2.2) = 2.
        assertEquals("3 east", Compass.offsetsBetween(0.4, 0, 2.6, 0.2, false));
        assertEquals("here", Compass.offsetsBetween(0.1, 0.1, 0.4, -0.4, false));
        assertEquals(5.0, Compass.distance(0, 0, 3, 4), 1e-9);
        assertEquals("1 light year", Compass.distanceText(1.2));
        assertEquals("5 light years", Compass.distanceText(4.6));
        assertEquals("0 light years", Compass.distanceText(0.2));
    }

    @Test
    void headings() {
        assertEquals(Heading.SOUTH, Heading.NORTH.opposite());
        assertEquals(Heading.WEST, Heading.EAST.opposite());
        assertTrue(Heading.NORTH.isPerpendicular(Heading.EAST));
        assertFalse(Heading.NORTH.isPerpendicular(Heading.SOUTH));
        assertFalse(Heading.NORTH.isPerpendicular(Heading.NORTH));
        assertEquals("west", Heading.WEST.word());
        // Clockwise of north is east; clockwise of east is south.
        assertEquals(2, Heading.NORTH.across(2, 5));
        assertEquals(5, Heading.NORTH.along(2, 5));
        assertEquals(-5, Heading.EAST.across(2, 5));
        assertEquals(-2, Heading.SOUTH.across(2, 5));
        assertEquals(-2, Heading.WEST.along(2, 5));
    }

    @Test
    void signatureIsAnUnorderedSet() {
        assertEquals(new CellSignature(List.of("a", "b")), new CellSignature(List.of("b", "a", "a")));
        assertEquals(CellSignature.EMPTY, new CellSignature(java.util.Arrays.asList((Object) null)));
        assertFalse(new CellSignature(List.of("a")).equals(new CellSignature(List.of("a", "b"))));
        assertEquals(2, new CellSignature(List.of("b", "a", "a")).count());
    }

    @Test
    void skipStopsAtTheFirstCellUnlikeTheOrigin() {
        Map<Integer, CellSignature> row = new HashMap<Integer, CellSignature>();
        row.put(0, new CellSignature(List.of("star")));
        row.put(3, new CellSignature(List.of("star")));
        row.put(12, new CellSignature(List.of("other")));
        CellSkip.Signatures sig = (x, y) -> row.getOrDefault(x, CellSignature.EMPTY);
        CellSkip.CellTest bounds = (x, y) -> x >= -30 && x <= 30;
        // From x=0 at size 3, the next cell (3) holds the same star: skipped; 6 is empty: stop.
        CellSkip.Skip s = CellSkip.find(0, 0, 3, 1, 0, bounds, sig);
        assertTrue(s.moved());
        assertEquals(6, s.toEast());
        assertEquals(1, s.skipped());
        // From an empty cell the run of empties is one stretch.
        s = CellSkip.find(6, 0, 3, 1, 0, bounds, sig);
        assertEquals(12, s.toEast());
        assertEquals(1, s.skipped());
    }

    @Test
    void skipRunsToTheEdgeAndRefusesOffIt() {
        CellSkip.Signatures sig = (x, y) -> CellSignature.EMPTY;
        CellSkip.CellTest bounds = (x, y) -> y >= -9 && y <= 9;
        CellSkip.Skip s = CellSkip.find(0, 0, 3, 0, 1, bounds, sig);
        assertTrue(s.moved());
        assertEquals(9, s.toNorth());
        assertEquals(2, s.skipped());
        s = CellSkip.find(0, 9, 3, 0, 1, bounds, sig);
        assertFalse(s.moved());
        assertEquals(9, s.toNorth());
        assertFalse(CellSkip.find(0, 0, 3, 0, 0, bounds, sig).moved());
        assertFalse(CellSkip.applies(1));
        assertTrue(CellSkip.applies(3));
    }

    @Test
    void skipGivesUpOnABoundlessMap() {
        CellSkip.Skip s = CellSkip.find(0, 0, 3, 1, 0, (x, y) -> true, (x, y) -> CellSignature.EMPTY);
        assertTrue(s.moved());
        assertEquals(CellSkip.MAX_STEPS * 3, s.toEast());
    }
}
