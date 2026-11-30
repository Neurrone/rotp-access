package rotpa.core.map;

import java.util.List;
import java.util.Objects;

/**
 * Where the scanner points (port of ES2 ScannerCursor): category,
 * subcategory, item, and the rules that make the keys predictable: skip a
 * scope with nothing in it, wrap at the ends, and say where you are before
 * moving the first time.
 *
 * <p>The lists are never held here: they are rebuilt and re-sorted on every
 * press, so what is kept between presses is a position plus the identities
 * that find it again: the id of the subcategory each category was left in,
 * and the key of the item the cursor stood on. Landing in a NEW scope resets
 * to the nearest item; staying in a scope re-seats on the item by key.</p>
 *
 * <p>Per-press protocol: {@link #settle}, build the current scope's key list,
 * {@link #reseat}, act ({@link #cycleCategory}, {@link #cycleSubcategory},
 * {@link #step} or {@link #hold}), rebuild the list if the scope changed,
 * then {@link #landed}.</p>
 */
public final class ScannerCursor {

    /** What a press turned out to be, and so which sentence it is said in. */
    public enum Answer {
        /** A scope was landed in or is reported from a standstill: name it, then its item. */
        SCOPE,
        /** One item in the scope the cursor is already in. */
        INSTANCE,
        /** The scope holds nothing (only by standing still while it emptied, or no scope at all). */
        EMPTY,
    }

    private int category;
    private int subcategory;
    private int index;
    private boolean armed;
    private Object resultKey;
    private int[] memory = new int[0];
    private Object[] named = new Object[0];

    public int category() {
        return category;
    }

    public int subcategory() {
        return subcategory;
    }

    public int index() {
        return index;
    }

    /** The key of the item last landed on, or null. */
    public Object resultKey() {
        return resultKey;
    }

    /**
     * True on the first scanner press since load or {@link #forget}: that
     * press says where the cursor already is instead of moving it.
     */
    public boolean arm() {
        if (armed) {
            return false;
        }
        armed = true;
        return true;
    }

    /** Makes the next press an arming press again, keeping the position. */
    public void disarm() {
        armed = false;
    }

    /** Where the cursor already is, for the arming press. */
    public Answer hold(ScannerTable counts) {
        settle(counts);
        return count(counts) == 0 ? Answer.EMPTY : Answer.SCOPE;
    }

    /**
     * Where the cursor is, for the arming press, but never an empty scope
     * while something can be scanned: the first subcategory of its category
     * that holds something, else the next category that does (a taxonomy
     * that changed under it, such as a screen's own first category).
     */
    public Answer holdOrFirst(ScannerTable counts) {
        Answer a = hold(counts);
        if (a != Answer.EMPTY || counts == null || counts.categories() == 0) {
            return a;
        }
        if (counts.holds(category)) {
            subcategory = counts.firstHolding(category);
            index = 0;
            remember(counts);
            return Answer.SCOPE;
        }
        return cycleCategory(1, counts);
    }

    /**
     * Puts the cursor in another category (the one it was in, found again by
     * id at another place), at its remembered or first holding subcategory.
     */
    public void seatCategory(int cat, ScannerTable counts) {
        settle(counts);
        if (cat < 0 || counts == null || cat >= counts.categories() || cat == category) {
            return;
        }
        category = cat;
        subcategory = remembered(counts, cat);
        index = 0;
        remember(counts);
    }

    /**
     * The next category with anything in it, wrapping. A category opens at the
     * subcategory it was last left in while that still holds something, else
     * its first that does.
     */
    public Answer cycleCategory(int delta, ScannerTable counts) {
        settle(counts);
        int rows = counts == null ? 0 : counts.categories();
        for (int s = 1; s <= rows; s++) {
            int at = Cycle.wrap(category + delta * s, rows);
            if (counts.holds(at)) {
                category = at;
                subcategory = remembered(counts, at);
                index = 0;
                remember(counts);
                return Answer.SCOPE;
            }
        }
        return stay(counts);
    }

    /** The next subcategory of this category with anything in it, wrapping. */
    public Answer cycleSubcategory(int delta, ScannerTable counts) {
        settle(counts);
        int w = counts == null ? 0 : counts.width(category);
        for (int s = 1; s <= w; s++) {
            int at = Cycle.wrap(subcategory + delta * s, w);
            if (counts.count(category, at) > 0) {
                subcategory = at;
                index = 0;
                remember(counts);
                return Answer.SCOPE;
            }
        }
        return stay(counts);
    }

    /** One item along the scope, wrapping past either end. */
    public Answer step(int delta, ScannerTable counts) {
        settle(counts);
        int c = count(counts);
        if (c == 0) {
            return Answer.EMPTY;
        }
        index = Cycle.wrap(index + delta, c);
        return Answer.INSTANCE;
    }

    /** How many items the current scope holds. */
    public int count(ScannerTable counts) {
        return counts == null ? 0 : counts.count(category, subcategory);
    }

    /**
     * Puts the cursor back on the item it last landed on in the rebuilt list;
     * where that item is gone, the settled index stands.
     */
    public void reseat(ScannerTable counts, List<?> keys) {
        settle(counts);
        if (resultKey == null || keys == null) {
            return;
        }
        for (int i = 0; i < keys.size(); i++) {
            if (Objects.equals(resultKey, keys.get(i))) {
                index = i;
                return;
            }
        }
    }

    /** Puts the cursor somewhere outright. */
    public void point(int category, int subcategory, int index, ScannerTable counts) {
        settle(counts);
        this.category = category;
        this.subcategory = subcategory;
        this.index = index;
        remember(counts);
    }

    /** Records the item the press ended on, from the list the announcement reads. */
    public void landed(List<?> keys) {
        resultKey = keys != null && index >= 0 && index < keys.size() ? keys.get(index) : null;
    }

    /** Back to the beginning, unarmed: the mod torn down or another game. */
    public void forget() {
        category = 0;
        subcategory = 0;
        index = 0;
        armed = false;
        memory = new int[0];
        named = new Object[0];
        resultKey = null;
    }

    /**
     * Brings the cursor inside a table that changed under it: a shrunk scope
     * leaves it on the nearest item, a vanished named scope on the category's
     * first that holds something.
     */
    public void settle(ScannerTable counts) {
        if (counts == null || counts.categories() == 0) {
            category = 0;
            subcategory = 0;
            index = 0;
            return;
        }
        if (memory.length != counts.categories()) {
            int[] grown = new int[counts.categories()];
            Object[] renamed = new Object[counts.categories()];
            for (int i = 0; i < memory.length && i < grown.length; i++) {
                grown[i] = memory[i];
                renamed[i] = i < named.length ? named[i] : null;
            }
            memory = grown;
            named = renamed;
        }
        if (category < 0 || category >= counts.categories()) {
            category = 0;
        }
        int w = counts.width(category);
        Object want = named[category];
        int found = counts.find(category, want);
        if (found >= 0) {
            subcategory = found;
        } else if (want != null) {
            subcategory = counts.firstHolding(category);
        } else if (subcategory < 0 || subcategory >= w) {
            subcategory = 0;
        }
        if (index < 0 || index >= counts.count(category, subcategory)) {
            index = 0;
        }
        remember(counts);
    }

    private void remember(ScannerTable counts) {
        if (category < 0 || category >= memory.length) {
            return;
        }
        memory[category] = subcategory;
        named[category] = counts.label(category, subcategory);
    }

    private int remembered(ScannerTable counts, int cat) {
        Object want = cat < named.length ? named[cat] : null;
        int found = counts.find(cat, want);
        if (found >= 0) {
            return counts.count(cat, found) > 0 ? found : counts.firstHolding(cat);
        }
        if (want != null) {
            return counts.firstHolding(cat);
        }
        int last = cat < memory.length ? memory[cat] : 0;
        return last >= 0 && last < counts.width(cat) && counts.count(cat, last) > 0
                ? last : counts.firstHolding(cat);
    }

    private Answer stay(ScannerTable counts) {
        index = 0;
        return count(counts) == 0 ? Answer.EMPTY : Answer.SCOPE;
    }
}
