package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rotpa.core.map.Sweep.Outcome;
import rotpa.core.map.Sweep.Result;
import rotpa.core.map.Sweep.Stop;

// The Shift+arrow sweep: fan membership, ranking, and the press state machine.
class SweepTest {

    @BeforeEach
    void words() {
        MapWords.install();
    }

    private static List<Object> leads(List<Stop> stops) {
        List<Object> out = new ArrayList<Object>();
        for (Stop s : stops) {
            out.add(s.lead().key());
        }
        return out;
    }

    @Test
    void fanIsTheQuadrantAroundTheHeading() {
        MapIndex m = MapWords.index(
                MapWords.at("n", 0, 5),
                MapWords.at("e", 5, 0),
                MapWords.at("s", 0, -5),
                MapWords.at("w", -5, 0),
                MapWords.at("ne", 4, 4),
                MapWords.at("nne", 2, 6));
        assertEquals(List.of("n", "ne", "nne"), sortedKeys(Sweep.fan(Heading.NORTH, 0, 0, 1, m, null)));
        assertEquals(List.of("e", "ne"), sortedKeys(Sweep.fan(Heading.EAST, 0, 0, 1, m, null)));
        assertEquals(List.of("s"), leads(Sweep.fan(Heading.SOUTH, 0, 0, 1, m, null)));
        assertEquals(List.of("w"), leads(Sweep.fan(Heading.WEST, 0, 0, 1, m, null)));
    }

    private static List<Object> sortedKeys(List<Stop> stops) {
        List<Object> out = leads(stops);
        out.sort((a, b) -> a.toString().compareTo(b.toString()));
        return out;
    }

    @Test
    void fanRanksByDistanceThenAngleThenClockwise() {
        MapIndex m = MapWords.index(
                MapWords.at("far", 0, 9),
                MapWords.at("off", 3, 4), // distance 5, off-axis
                MapWords.at("on", 0, 5), // distance 5, on-axis
                MapWords.at("ccw", -3, 4), // distance 5, as far off-axis anticlockwise
                MapWords.at("near", 1, 2));
        assertEquals(List.of("near", "on", "off", "ccw", "far"), leads(Sweep.fan(Heading.NORTH, 0, 0, 1, m, null)));
    }

    @Test
    void fanLeavesOutTheAnchorCellAndFilters() {
        MapIndex m = MapWords.index(
                MapWords.at("here", 0.2, 0.3),
                MapWords.at("inBig", 0, 1.2),
                MapWords.at("star", "star", 0, 3),
                MapWords.at("fleet", "fleet", 0, 4));
        assertEquals(List.of("inBig", "star", "fleet"), leads(Sweep.fan(Heading.NORTH, 0, 0, 1, m, null)));
        assertEquals(List.of("star", "fleet"), leads(Sweep.fan(Heading.NORTH, 0, 0, 3, m, null)));
        assertEquals(List.of("star"), leads(Sweep.fan(Heading.NORTH, 0, 0, 1, m, e -> "star".equals(e.kind()))));
    }

    @Test
    void fanGroupsThingsInOneCellIntoOneStop() {
        MapIndex m = MapWords.index(
                MapWords.at("fleet", 0.1, 4.1),
                MapWords.at("star", 0, 4),
                MapWords.at("next", 0, 7));
        List<Stop> stops = Sweep.fan(Heading.NORTH, 0, 0, 1, m, null);
        assertEquals(2, stops.size());
        assertEquals("star", stops.get(0).lead().key());
        assertEquals(0, stops.get(0).cellEast());
        assertEquals(4, stops.get(0).cellNorth());
        assertEquals(4.0, stops.get(0).distance(), 1e-6);
    }

    @Test
    void emptyFanSaysNothingAndDoesNotStart() {
        Sweep s = new Sweep();
        Result r = s.press(Heading.NORTH, 0, 0, 1, MapWords.index(MapWords.at("s", 0, -4)));
        assertEquals(Outcome.NOTHING, r.outcome());
        assertFalse(r.moved());
        assertNull(r.stop());
        assertFalse(s.active());
        assertEquals("Nothing north", Sweep.nothingText(r.heading()));
        assertEquals(Outcome.NOTHING, s.press(Heading.EAST, 0, 0, 1, MapWords.index()).outcome());
    }

    private static MapIndex column() {
        return MapWords.index(
                MapWords.at("a", 0, 2),
                MapWords.at("b", 0, 4),
                MapWords.at("c", 0, 6));
    }

    @Test
    void startStepBackAndFirst() {
        MapIndex m = column();
        Sweep s = new Sweep();
        Result r = s.press(Heading.NORTH, 0, 0, 1, m);
        assertEquals(Outcome.STARTED, r.outcome());
        assertFalse(r.endedPrevious());
        assertEquals("a", r.stop().lead().key());
        assertEquals(0, r.index());
        assertEquals(3, r.count());
        assertEquals("Sweep north from Sol, 3 objects", Sweep.startText(r, "Sol"));
        assertEquals("Sweep north, 3 objects", Sweep.startText(r, null));
        assertEquals("1 of 3", Sweep.stepText(r));

        r = s.press(Heading.NORTH, 0, 2, 1, m);
        assertEquals(Outcome.STEPPED, r.outcome());
        assertEquals("b", r.stop().lead().key());
        assertEquals("2 of 3", Sweep.stepText(r));
        assertEquals(0, r.anchorEast());
        assertEquals(0, r.anchorNorth());

        r = s.press(Heading.SOUTH, 0, 4, 1, m);
        assertEquals(Outcome.STEPPED, r.outcome());
        assertEquals("a", r.stop().lead().key());

        r = s.press(Heading.SOUTH, 0, 2, 1, m);
        assertEquals(Outcome.AT_FIRST, r.outcome());
        assertFalse(r.moved());
        assertEquals("a", r.stop().lead().key());
        assertTrue(s.active());
        assertEquals("Start of sweep", Sweep.atFirstText());
    }

    @Test
    void sameKeyAtTheLastStopStartsANewSweepFromThere() {
        MapIndex m = MapWords.index(
                MapWords.at("a", 0, 2),
                MapWords.at("b", 0, 4),
                MapWords.at("beyond", 0, 6));
        Sweep s = new Sweep();
        s.press(Heading.NORTH, 0, 0, 1, m);
        s.press(Heading.NORTH, 0, 2, 1, m);
        Result r = s.press(Heading.NORTH, 0, 4, 1, m);
        assertEquals(Outcome.STEPPED, r.outcome());
        assertEquals(2, r.index());
        r = s.press(Heading.NORTH, 0, 6, 1, m);
        // Nothing north of the last stop: no move, the sweep is kept.
        assertEquals(Outcome.NOTHING, r.outcome());
        assertTrue(s.active());
        assertEquals("beyond", s.current().lead().key());

        MapIndex more = MapWords.index(
                MapWords.at("a", 0, 2),
                MapWords.at("b", 0, 4),
                MapWords.at("beyond", 0, 6),
                MapWords.at("x", 0, 10),
                MapWords.at("y", 0, 12));
        r = s.press(Heading.NORTH, 0, 6, 1, more);
        // The index grew while parked at the last stop: re-ranked from the same anchor
        // the sweep now has more, so this is an ordinary step.
        assertEquals(Outcome.STEPPED, r.outcome());
        assertEquals("x", r.stop().lead().key());
        r = s.press(Heading.NORTH, 0, 10, 1, more);
        assertEquals("y", r.stop().lead().key());
        assertEquals(4, r.index());
        assertEquals(5, r.count());
    }

    @Test
    void sweepOfOneInAStillWorldSaysNothingAtTheEnd() {
        // A fan from inside a fan lies inside it (the quadrant is a convex cone), so in an
        // unchanged world the new sweep from the last stop finds nothing.
        MapIndex lone = MapWords.index(MapWords.at("a", 0, 3));
        Sweep s = new Sweep();
        Result r = s.press(Heading.NORTH, 0, 0, 1, lone);
        assertEquals(1, r.count());
        r = s.press(Heading.NORTH, 0, 3, 1, lone);
        assertEquals(Outcome.NOTHING, r.outcome());
        assertTrue(s.active());
        assertEquals(0, s.anchorNorth());
        assertEquals("a", s.current().lead().key());
    }

    @Test
    void fanEdgeIsFortyFiveDegrees() {
        MapIndex m = MapWords.index(MapWords.at("w", -6, 9));
        // From (6, 3): across 12 > along 6, outside. From (0, 0): across 6 <= along 9, inside.
        assertEquals(0, Sweep.fan(Heading.NORTH, 6, 3, 1, m, null).size());
        assertEquals(1, Sweep.fan(Heading.NORTH, 0, 0, 1, m, null).size());
    }

    @Test
    void restartAtTheEndOfTheFan() {
        // The stop at cell (0, 2) is a thing at (0.49, 2.49). It vanishes and a thing at
        // (0, 2.5) appears: nearer the anchor than the old stop, so the old stop counts as
        // the last, and the new sweep from (0, 2) finds the newcomer.
        Sweep s = new Sweep();
        Result r = s.press(Heading.NORTH, 0, 0, 1, MapWords.index(MapWords.at("old", 0.49, 2.49)));
        assertEquals(0, r.stop().cellEast());
        assertEquals(2, r.stop().cellNorth());
        r = s.press(Heading.NORTH, 0, 2, 1, MapWords.index(MapWords.at("b", 0, 2.5)));
        assertEquals(Outcome.RESTARTED, r.outcome());
        assertFalse(r.endedPrevious());
        assertEquals("b", r.stop().lead().key());
        assertEquals(0, r.anchorEast());
        assertEquals(2, r.anchorNorth());
        assertEquals("New sweep north from Sol, 1 object", Sweep.startText(r, "Sol"));
        assertEquals("New sweep north, 1 object", Sweep.startText(r, ""));
    }

    @Test
    void perpendicularEndsAndStartsAnother() {
        MapIndex m = MapWords.index(MapWords.at("a", 0, 3), MapWords.at("e", 5, 3));
        Sweep s = new Sweep();
        s.press(Heading.NORTH, 0, 0, 1, m);
        Result r = s.press(Heading.EAST, 0, 3, 1, m);
        assertEquals(Outcome.STARTED, r.outcome());
        assertTrue(r.endedPrevious());
        assertEquals("e", r.stop().lead().key());
        assertEquals(Heading.EAST, s.heading());
        // An empty perpendicular fan keeps the sweep.
        r = s.press(Heading.NORTH, 5, 3, 1, m);
        assertEquals(Outcome.NOTHING, r.outcome());
        assertFalse(r.endedPrevious());
        assertEquals(Heading.EAST, s.heading());
    }

    @Test
    void endAndCursorMovedStartFresh() {
        MapIndex m = column();
        Sweep s = new Sweep();
        s.press(Heading.NORTH, 0, 0, 1, m);
        assertTrue(s.end());
        assertFalse(s.end());
        assertFalse(s.active());
        assertNull(s.heading());
        assertEquals("Sweep ended", Sweep.endedText());

        s.press(Heading.NORTH, 0, 0, 1, m);
        // The cursor was moved off the sweep's stop without end(): a fresh sweep.
        Result r = s.press(Heading.NORTH, 0, 3, 1, m);
        assertEquals(Outcome.STARTED, r.outcome());
        assertTrue(r.endedPrevious());
        assertEquals("b", r.stop().lead().key());
        assertEquals(3, r.anchorNorth());
    }

    @Test
    void reseatsAfterARebuild() {
        Sweep s = new Sweep();
        MapIndex m = MapWords.index(
                MapWords.at("a", 0, 2),
                MapWords.at("b", 0, 4),
                MapWords.at("c", 0, 6),
                MapWords.at("d", 0, 8));
        s.press(Heading.NORTH, 0, 0, 1, m);
        s.press(Heading.NORTH, 0, 2, 1, m);
        // Standing on b. "a" vanishes and a new nearer "z" appears: b is still a stop.
        MapIndex rebuilt = MapWords.index(
                MapWords.at("z", 0, 1),
                MapWords.at("b", 0, 4),
                MapWords.at("c", 0, 6),
                MapWords.at("d", 0, 8));
        Result r = s.press(Heading.NORTH, 0, 4, 1, rebuilt);
        assertEquals("c", r.stop().lead().key());
        assertEquals(2, r.index());

        // Standing on c; c vanishes: forward goes to the first stop beyond it, back to the one before.
        MapIndex gone = MapWords.index(
                MapWords.at("z", 0, 1),
                MapWords.at("b", 0, 4),
                MapWords.at("d", 0, 8));
        Sweep t = new Sweep();
        t.press(Heading.NORTH, 0, 0, 1, m);
        t.press(Heading.NORTH, 0, 2, 1, m);
        t.press(Heading.NORTH, 0, 4, 1, m);
        r = t.press(Heading.NORTH, 0, 6, 1, gone);
        assertEquals("d", r.stop().lead().key());

        Sweep u = new Sweep();
        u.press(Heading.NORTH, 0, 0, 1, m);
        u.press(Heading.NORTH, 0, 2, 1, m);
        u.press(Heading.NORTH, 0, 4, 1, m);
        r = u.press(Heading.SOUTH, 0, 6, 1, gone);
        assertEquals("b", r.stop().lead().key());
    }

    @Test
    void fiftyThousandEntities() {
        Random r = new Random(11);
        List<MapEntity> es = new ArrayList<MapEntity>();
        for (int i = 0; i < 50_000; i++) {
            es.add(MapWords.at(i, (r.nextDouble() - 0.5) * 1000, (r.nextDouble() - 0.5) * 1000));
        }
        MapIndex m = new MapIndex(MapWords.ORIGIN, es);
        Sweep s = new Sweep();
        Result first = s.press(Heading.EAST, 0, 0, 1, m);
        assertEquals(Outcome.STARTED, first.outcome());
        Result next = s.press(Heading.EAST, first.stop().cellEast(), first.stop().cellNorth(), 1, m);
        assertEquals(1, next.index());
        assertTrue(next.stop().distance() >= first.stop().distance());
    }
}
