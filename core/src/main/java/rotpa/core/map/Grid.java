package rotpa.core.map;

/**
 * The geometry of the map cursor's cell (port of ES2 InspectGrid): a square
 * of s light-years, centred on a whole-light-year pair in map coordinates
 * (east, north), moved one cell at a time.
 *
 * <ul>
 * <li>SIZES ARE ODD (1, 3, 5, 9): an odd square has a whole-unit centre, so
 * the pair the player hears is a whole pair like every other pair the mod
 * says, and a cell of size s is exactly the union of the s*s unit cells
 * around its centre.</li>
 * <li>THE CELL IS HALF-OPEN: the west/south edge belongs to the cell, the
 * east/north edge to the neighbour. With a move stepping by exactly s the
 * cells tile, so arrow presses neither skip a star nor report one twice.</li>
 * </ul>
 */
public final class Grid {
    private Grid() {
    }

    /** The cell-size ladder, smallest first. */
    private static final int[] SIZES = {1, 3, 5, 9};

    public static final int SMALLEST_SIZE = 1;
    public static final int LARGEST_SIZE = 9;
    public static final int DEFAULT_SIZE = SMALLEST_SIZE;

    /** The ladder sizes, smallest first (a copy). */
    public static int[] sizes() {
        return SIZES.clone();
    }

    /** Whether a size is on the ladder. */
    public static boolean isSize(int size) {
        for (int s : SIZES) {
            if (s == size) {
                return true;
            }
        }
        return false;
    }

    /** The largest ladder size not above {@code size}; the smallest for anything below it. */
    public static int clamp(int size) {
        int best = SMALLEST_SIZE;
        for (int s : SIZES) {
            if (s <= size) {
                best = s;
            }
        }
        return best;
    }

    /** The next size up, or the largest at the top of the ladder. */
    public static int grow(int size) {
        int c = clamp(size);
        for (int s : SIZES) {
            if (s > c) {
                return s;
            }
        }
        return LARGEST_SIZE;
    }

    /** The next size down, or the smallest at the bottom of the ladder. */
    public static int shrink(int size) {
        int c = clamp(size);
        int best = SMALLEST_SIZE;
        for (int s : SIZES) {
            if (s < c) {
                best = s;
            }
        }
        return best;
    }

    /** The cell's west/south edge, which belongs to the cell. */
    public static double low(int centre, int size) {
        return centre - clamp(size) / 2.0;
    }

    /** The cell's east/north edge, which belongs to the next cell. */
    public static double high(int centre, int size) {
        return centre + clamp(size) / 2.0;
    }

    /** Whether a map point is in the cell, on the half-open rule. */
    public static boolean holds(int centreEast, int centreNorth, int size, double east, double north) {
        return east >= low(centreEast, size) && east < high(centreEast, size)
                && north >= low(centreNorth, size) && north < high(centreNorth, size);
    }

    /** The centre one cell along: {@code direction} is -1, 0 or +1. */
    public static int step(int centre, int size, int direction) {
        return centre + direction * clamp(size);
    }

    /** Units the cell reaches either side of its centre (s = 2h + 1). */
    public static int halfWidth(int size) {
        return clamp(size) / 2;
    }

    /**
     * The centre of the unit (1-ly) cell holding a coordinate: the half-open
     * [k - 0.5, k + 0.5) rule, so 0.5 is in cell 1 and -0.5 in cell 0.
     */
    public static int unitCentre(double coord) {
        return (int) Math.floor(coord + 0.5);
    }

    /**
     * The centre of the cell holding a coordinate in the tiling that passes
     * through {@code anchorCentre} at this size: the cell an arrow walk from
     * the anchor would reach it in.
     */
    public static int tileCentre(int anchorCentre, int size, double coord) {
        int s = clamp(size);
        double fromLow = coord - low(anchorCentre, s);
        return anchorCentre + s * (int) Math.floor(fromLow / s);
    }
}
