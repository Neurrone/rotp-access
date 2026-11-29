package rotpa.core.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A one-key walk of a flat list (port of ES2 ScannerWalk), for quick keys
 * that walk a whole category without the scanner's scope tiers.
 *
 * <p>A walk KEEPS THE ORDER IT STARTED WITH: nearest-first from where the
 * player was when it began, then frozen, so press after press walks 1, 2, 3
 * ... n and wraps. Re-sorting from each landing would turn it into a
 * nearest-neighbour hop that circles a few entries. It RE-ANCHORS only when
 * the player moved somewhere other than the walk's own last landing.</p>
 */
public final class ScannerWalk {
    private boolean anchored;
    private int category = -1;
    private int east;
    private int north;
    private List<Object> order;

    /** Whether this press continues the walk: same category, from the last landing's cell. */
    public boolean sweeping(int category, int east, int north) {
        return anchored && this.category == category && this.east == east && this.north == north;
    }

    /** The frozen order, or null when there is no walk to continue. */
    public List<Object> order() {
        return order;
    }

    /** Records where this press is taking the player and the order it walks. */
    public void anchor(int category, int east, int north, List<?> order) {
        anchored = true;
        this.category = category;
        this.east = east;
        this.north = north;
        this.order = order == null ? null : Collections.unmodifiableList(new ArrayList<Object>(order));
    }

    public void forget() {
        anchored = false;
        category = -1;
        east = 0;
        north = 0;
        order = null;
    }

    /**
     * The walking order as positions in the nearest-first list: the frozen
     * order's survivors first, then newcomers in nearest-first order. Always a
     * permutation of the whole list.
     */
    public static int[] ordering(List<?> nearest, List<?> frozen) {
        int n = nearest == null ? 0 : nearest.size();
        int[] out = new int[n];
        if (n == 0) {
            return out;
        }
        if (frozen == null || frozen.isEmpty()) {
            for (int i = 0; i < n; i++) {
                out[i] = i;
            }
            return out;
        }
        boolean[] taken = new boolean[n];
        int at = 0;
        for (Object k : frozen) {
            int found = indexOf(nearest, k);
            if (found >= 0 && !taken[found]) {
                taken[found] = true;
                out[at++] = found;
            }
        }
        for (int i = 0; i < n; i++) {
            if (!taken[i]) {
                out[at++] = i;
            }
        }
        return out;
    }

    /**
     * Where the press lands as an index into {@code keys} (walking order), or
     * -1 for an empty list. A fresh walk starts at the nearest, stepping past
     * it when the player is parked on it; a walk whose entry vanished lands on
     * the end the press was heading for.
     */
    public static int land(int delta, List<?> keys, Object standing, boolean sweeping, boolean parked) {
        int n = keys == null ? 0 : keys.size();
        if (n == 0) {
            return -1;
        }
        if (!sweeping) {
            return parked && n > 1 ? Cycle.wrap(delta, n) : 0;
        }
        int at = indexOf(keys, standing);
        if (at < 0) {
            return delta < 0 ? n - 1 : 0;
        }
        return Cycle.wrap(at + delta, n);
    }

    private static int indexOf(List<?> keys, Object key) {
        for (int i = 0; key != null && i < keys.size(); i++) {
            if (Objects.equals(keys.get(i), key)) {
                return i;
            }
        }
        return -1;
    }
}
