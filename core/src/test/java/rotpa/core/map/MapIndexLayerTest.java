package rotpa.core.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

// A layered index (fixed systems under moving fleets) reads exactly as one
// index built from both lists, base first.
class MapIndexLayerTest {
    private final MapFrame frame = new MapFrame(10, 10);
    private final List<MapEntity> systems = Arrays.asList(
            MapEntity.of("s0", "system", 10, 10), MapEntity.of("s1", "system", 13, 10),
            MapEntity.of("s2", "system", 10, 14));
    private final List<MapEntity> fleets = Arrays.asList(
            MapEntity.of("f0", "fleet", 10.2f, 10.1f), MapEntity.of("f1", "fleet", 13, 9.6f));

    @Test
    void readsAsOneIndex() {
        MapIndex flat = new MapIndex(frame, concat());
        MapIndex layered = new MapIndex(new MapIndex(frame, systems), fleets);
        assertEquals(flat.size(), layered.size());
        for (int i = 0; i < flat.size(); i++) {
            assertSame(flat.get(i), layered.get(i));
            assertEquals(flat.east(i), layered.east(i));
            assertEquals(flat.north(i), layered.north(i));
            assertEquals(i, layered.indexOf(flat.get(i).key()));
        }
        assertEquals(flat.entities(), layered.entities());
        for (int size : new int[] {1, 3, 5, 9}) {
            for (int e = -6; e <= 6; e++) {
                for (int n = -6; n <= 6; n++) {
                    assertArrayEquals(flat.indicesIn(e, n, size), layered.indicesIn(e, n, size),
                            "cell " + e + "," + n + " size " + size);
                    assertEquals(flat.in(e, n, size), layered.in(e, n, size));
                    assertEquals(flat.countIn(e, n, size), layered.countIn(e, n, size));
                }
            }
        }
        assertEquals(-1, layered.indexOf("nothing"));
        assertSame(fleets.get(1), layered.byKey("f1"));
    }

    private List<MapEntity> concat() {
        List<MapEntity> all = new java.util.ArrayList<MapEntity>(systems);
        all.addAll(fleets);
        return all;
    }
}
