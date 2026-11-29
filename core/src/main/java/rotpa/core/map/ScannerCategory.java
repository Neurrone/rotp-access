package rotpa.core.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * One scanner category of the module's taxonomy: an id, a label read when
 * spoken, its subcategories, and an optional primary sort.
 *
 * <p>Subcategories are ordered by {@link Sub#order} (stable, so equal orders
 * keep list order); the module gives the per-empire subcategories a high
 * order so they always come last. {@code sortKey}, when set, orders items
 * ascending before distance (travel turns in targeting mode); null means
 * nearest first.</p>
 */
public record ScannerCategory(Object id, Supplier<String> label, List<Sub> subcategories,
        ToDoubleFunction<MapEntity> sortKey) {

    /** A subcategory: an id remembered across rebuilds, a label, an order and a filter. */
    public record Sub(Object id, Supplier<String> label, int order, Predicate<MapEntity> filter) {
        /** The label text, or the id when no label is supplied. */
        public String labelText() {
            return label != null ? label.get() : String.valueOf(id);
        }

        public Sub {
            if (id == null || filter == null) {
                throw new IllegalArgumentException("scanner subcategory needs an id and a filter");
            }
        }
    }

    public ScannerCategory {
        if (id == null) {
            throw new IllegalArgumentException("scanner category needs an id");
        }
        List<Sub> sorted = new ArrayList<Sub>(subcategories == null ? Collections.<Sub>emptyList() : subcategories);
        sorted.sort(Comparator.comparingInt(Sub::order));
        subcategories = Collections.unmodifiableList(sorted);
    }

    /** A category sorted nearest first. */
    public static ScannerCategory of(Object id, Supplier<String> label, List<Sub> subs) {
        return new ScannerCategory(id, label, subs, null);
    }

    /** The label text, or the id when no label is supplied. */
    public String labelText() {
        return label != null ? label.get() : String.valueOf(id);
    }
}
