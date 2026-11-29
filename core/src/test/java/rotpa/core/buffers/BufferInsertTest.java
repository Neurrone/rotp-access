package rotpa.core.buffers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

// A buffer inserted mid-roster takes its place in the cycling order, and
// review stays on the buffer it was on.
class BufferInsertTest {
    private static Buffer buffer(String key, String... lines) {
        return new Buffer(key, () -> key).source(() -> Arrays.asList(lines));
    }

    @Test
    void insertedBufferTakesItsPlaceAndReviewStays() {
        BufferManager m = new BufferManager();
        m.add(buffer("control", "a"));
        m.add(buffer("log", "b"));
        m.setCurrent("log");
        m.add(1, buffer("combat", "c"));
        assertEquals(Arrays.asList("control", "combat", "log"),
                Arrays.asList(m.buffers().get(0).key, m.buffers().get(1).key, m.buffers().get(2).key));
        assertEquals("log", m.current().key);
        m.moveBuffer(-1);
        assertEquals("combat", m.current().key);
    }

    @Test
    void anEmptyInsertedBufferIsSkipped() {
        BufferManager m = new BufferManager();
        m.add(buffer("control", "a"));
        m.add(buffer("log", "b"));
        m.add(1, buffer("combat"));
        m.setCurrent("control");
        m.moveBuffer(1);
        assertEquals("log", m.current().key);
    }
}
