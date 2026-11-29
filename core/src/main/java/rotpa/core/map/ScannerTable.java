package rotpa.core.map;

import java.util.Objects;

/**
 * What a scanner press is decided from (port of ES2 ScannerTable): how many
 * things each subcategory of each category holds, and what each subcategory
 * is called. A category whose subcategories are derived from the galaxy (one
 * per other empire) changes shape between presses, so the cursor remembers a
 * subcategory by its LABEL (an id), not its index. A null label means the
 * column has no name and is remembered by index.
 */
public final class ScannerTable {
    private final int[][] counts;
    private final Object[][] labels;

    public ScannerTable(int[][] counts, Object[][] labels) {
        this.counts = counts;
        this.labels = labels;
    }

    public int categories() {
        return counts == null ? 0 : counts.length;
    }

    /** How many subcategories a category has. */
    public int width(int category) {
        return category < 0 || category >= categories() || counts[category] == null ? 0 : counts[category].length;
    }

    public int count(int category, int subcategory) {
        return subcategory < 0 || subcategory >= width(category) ? 0 : counts[category][subcategory];
    }

    /** A subcategory's id, or null where it has none. */
    public Object label(int category, int subcategory) {
        if (labels == null || category < 0 || category >= labels.length) {
            return null;
        }
        Object[] row = labels[category];
        return row == null || subcategory < 0 || subcategory >= row.length ? null : row[subcategory];
    }

    /** Which column of a category carries this id, or -1. */
    public int find(int category, Object label) {
        if (label == null) {
            return -1;
        }
        int w = width(category);
        for (int i = 0; i < w; i++) {
            if (Objects.equals(label, label(category, i))) {
                return i;
            }
        }
        return -1;
    }

    /** Whether a category holds anything at all. */
    public boolean holds(int category) {
        int w = width(category);
        for (int i = 0; i < w; i++) {
            if (counts[category][i] > 0) {
                return true;
            }
        }
        return false;
    }

    /** The first subcategory of a category that holds something, else 0. */
    public int firstHolding(int category) {
        int w = width(category);
        for (int i = 0; i < w; i++) {
            if (counts[category][i] > 0) {
                return i;
            }
        }
        return 0;
    }
}
