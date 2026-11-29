package rotpa.core.map;

import rotpa.contracts.ModLog;

/**
 * Move to the next interesting cell in a straight line (port of ES2
 * CellSkip): the cursor stops at the first cell whose signature differs from
 * the ORIGIN's. Comparing against the origin, never the previous cell, makes a
 * run of empty cells one stretch however long it is, and lets a large cursor
 * step off the far side of a system it overlaps.
 *
 * <p>Running out of the galaxy lands on the last cell still on the map; the
 * skip refuses only when not even one step is possible. With stars at float
 * positions a straight row of 1-ly cells almost never passes through the next
 * star, so this skip is meant only for cell sizes above 1
 * ({@link #applies}); the sweep ({@link Sweep}) is the directional jump.</p>
 */
public final class CellSkip {
    private CellSkip() {
    }

    /** A cap on cells walked, far past any galaxy; reaching it is logged. */
    static final int MAX_STEPS = 100_000;

    /** Whether the straight-line skip is used at this cell size (sizes above 1). */
    public static boolean applies(int size) {
        return Grid.clamp(size) > 1;
    }

    /** Whether a cell centre is on the map. */
    @FunctionalInterface
    public interface CellTest {
        boolean test(int east, int north);
    }

    /** The signature of the cell at a centre. */
    @FunctionalInterface
    public interface Signatures {
        CellSignature at(int east, int north);
    }

    /**
     * Where a skip landed and how many matching cells it passed over.
     * {@code moved} is false when the first step is already off the map.
     */
    public record Skip(boolean moved, int toEast, int toNorth, int skipped) {
    }

    /**
     * The skip from (x, y) in direction (dx, dy), each -1, 0 or +1.
     */
    public static Skip find(int x, int y, int size, int dx, int dy, CellTest inBounds, Signatures signatures) {
        Skip none = new Skip(false, x, y, 0);
        if (inBounds == null || signatures == null || (dx == 0 && dy == 0)) {
            ModLog.error("CellSkip.find called without bounds, signatures or direction", null);
            return none;
        }
        CellSignature origin = signatures.at(x, y);
        int cx = Grid.step(x, size, dx);
        int cy = Grid.step(y, size, dy);
        int lastX = x;
        int lastY = y;
        int matching = 0;
        while (inBounds.test(cx, cy)) {
            if (matching >= MAX_STEPS) {
                ModLog.error("CellSkip walked " + MAX_STEPS + " cells without leaving the map; bounds test is wrong", null);
                break;
            }
            CellSignature here = signatures.at(cx, cy);
            if (!same(origin, here)) {
                return new Skip(true, cx, cy, matching);
            }
            matching++;
            lastX = cx;
            lastY = cy;
            cx = Grid.step(cx, size, dx);
            cy = Grid.step(cy, size, dy);
        }
        if (matching == 0) {
            return none;
        }
        // The map ran out with nothing different: the landing cell is not one skipped over.
        return new Skip(true, lastX, lastY, matching - 1);
    }

    private static boolean same(CellSignature a, CellSignature b) {
        return a == null ? b == null : a.equals(b);
    }
}
