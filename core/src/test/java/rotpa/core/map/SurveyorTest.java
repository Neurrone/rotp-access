package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// The surveyor: radius ladder, the inclusive circle, counts, groups and nearest hits.
class SurveyorTest {

    @BeforeEach
    void words() {
        MapWords.install();
    }

    @Test
    void radiusStepsWithinBounds() {
        Surveyor s = new Surveyor();
        assertEquals(10, s.radius());
        assertTrue(s.shrink());
        assertEquals(5, s.radius());
        assertFalse(s.shrink());
        assertEquals(5, s.radius());
        for (int i = 0; i < 5; i++) {
            assertTrue(s.grow());
        }
        assertEquals(30, s.radius());
        assertFalse(s.grow());
        s.reset();
        assertEquals(10, s.radius());
        assertEquals("Radius 10 light years", Surveyor.radiusText(s.radius()));
        assertEquals("Nothing within 5 light years", Surveyor.noneText(5));
    }

    private static MapIndex systems() {
        return MapWords.index(
                MapWords.at("a1", "alkari", 3, 4), // 5
                MapWords.at("h1", "human", 0, 10), // 10, on the edge
                MapWords.at("h2", "human", -2, 0), // 2
                MapWords.at("a2", "alkari", 6, 8), // 10, on the edge
                MapWords.at("far", "human", 10.01, 0),
                MapWords.at("fleet", "fleet", 1, 1));
    }

    @Test
    void circleIsInclusiveAndNearestFirst() {
        Surveyor s = new Surveyor();
        Surveyor.Survey r = s.survey(systems(), 0, 0, e -> !"fleet".equals(e.kind()), null, 10);
        assertEquals(10, r.radius());
        assertEquals(4, r.total());
        List<Object> keys = new ArrayList<Object>();
        for (Surveyor.Hit h : r.nearest()) {
            keys.add(h.entity().key());
        }
        // Ties at 10 keep index order.
        assertEquals(List.of("h2", "a1", "h1", "a2"), keys);
        assertEquals("2 west", r.nearest().get(0).offsetText(false));
        assertEquals("3e, 4n", r.nearest().get(1).offsetText(true));
        assertTrue(r.groups().isEmpty());
    }

    @Test
    void groupsByMostThenNearest() {
        Surveyor s = new Surveyor();
        MapIndex m = MapWords.index(
                MapWords.at("a1", "alkari", 3, 4),
                MapWords.at("h1", "human", 0, 9),
                MapWords.at("b1", "bulrathi", 1, 0),
                MapWords.at("a2", "alkari", 6, 7),
                MapWords.at("h2", "human", -2, 0));
        Surveyor.Survey r = s.survey(m, 0, 0, null, MapEntity::kind, 2);
        assertEquals(5, r.total());
        assertEquals(2, r.nearest().size());
        assertEquals(3, r.groups().size());
        // alkari (2, nearest 5) and human (2, nearest 2) tie on count: nearer first.
        assertEquals("human", r.groups().get(0).group());
        assertEquals(2, r.groups().get(0).count());
        assertEquals("h2", r.groups().get(0).nearest().entity().key());
        assertEquals("alkari", r.groups().get(1).group());
        assertEquals("bulrathi", r.groups().get(2).group());
        assertEquals(1, r.groups().get(2).count());
    }

    @Test
    void emptyAndMovedCursor() {
        Surveyor s = new Surveyor();
        s.shrink();
        Surveyor.Survey r = s.survey(systems(), 100, 100, null, null, 3);
        assertEquals(0, r.total());
        assertTrue(r.nearest().isEmpty());
        r = s.survey(systems(), 10, 0, null, null, 0);
        assertEquals(1, r.total());
        assertTrue(r.nearest().isEmpty());
        assertEquals(0, s.survey(null, 0, 0, null, null, 3).total());
    }
}
