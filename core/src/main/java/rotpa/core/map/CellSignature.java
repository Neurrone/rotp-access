package rotpa.core.map;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * What is in a cell, reduced to the one thing a skip compares: the unordered
 * set of identities its glance names (port of ES2 CellSignature).
 *
 * <p>Identities, not descriptions: two stars with the same name are two
 * stops, and one star heard from two neighbouring cells is one. Coordinates
 * are never part of it, or every cell would differ from its neighbour. Any
 * cell-wide state the skip must stop at (out of range, inside a nebula) is
 * one more token in the set, supplied by the module. Null tokens are dropped.
 * </p>
 */
public final class CellSignature {
    private final Set<Object> things;

    public CellSignature(Collection<?> things) {
        if (things == null || things.isEmpty()) {
            this.things = Collections.emptySet();
            return;
        }
        Set<Object> copy = new HashSet<Object>();
        for (Object t : things) {
            if (t != null) {
                copy.add(t);
            }
        }
        this.things = Collections.unmodifiableSet(copy);
    }

    public static final CellSignature EMPTY = new CellSignature(null);

    /** How many distinct things the cell names. */
    public int count() {
        return things.size();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CellSignature && things.equals(((CellSignature) o).things);
    }

    @Override
    public int hashCode() {
        return things.hashCode();
    }

    @Override
    public String toString() {
        return "CellSignature" + things;
    }
}
