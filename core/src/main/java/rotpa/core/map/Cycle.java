package rotpa.core.map;

/** Index wrapping for the scanner's lists and the compass arcs. */
final class Cycle {
    private Cycle() {
    }

    /** {@code i} wrapped into [0, n); 0 when n is not positive. */
    static int wrap(int i, int n) {
        if (n <= 0) {
            return 0;
        }
        int r = i % n;
        return r < 0 ? r + n : r;
    }
}
