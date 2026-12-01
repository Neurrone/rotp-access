package rotpa.module.diplo;

import java.util.List;
import java.util.function.Supplier;

import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;

/**
 * Declaration shorthands for the Races tabs: a titled section (a region the
 * group keys jump between, read as its title when focus enters it), and a run
 * of read-only lines from a list read live (line n says whatever the list's
 * n-th entry is when it is spoken).
 */
final class Decl {
    private Decl() {
    }

    static void section(GraphBuilder b, Object key, Supplier<String> title) {
        b.setRegion(key);
        b.pushContext(key, title);
    }

    static void end(GraphBuilder b) {
        b.popContext();
    }

    static void lines(GraphBuilder b, Object prefix, Supplier<List<String>> source) {
        lines(b, prefix, source, null);
    }

    /** Lines of a list the game scrolls: focusing line n scrolls it into the game's view. */
    static void lines(GraphBuilder b, Object prefix, Supplier<List<String>> source, Scroll.To scroll) {
        lines(b, prefix, source, scroll, null, null);
    }

    /**
     * As above; each line's hotspot is the game's list box (owner's field
     * areaField), where the game draws the list.
     */
    static void lines(GraphBuilder b, Object prefix, Supplier<List<String>> source, Scroll.To scroll,
            java.awt.Component owner, String areaField) {
        List<NodeVtable> made = new java.util.ArrayList<NodeVtable>();
        linesInto(b, prefix, source, scroll, made);
        if (owner != null) {
            for (NodeVtable vt : made) {
                Ctl.at(vt, owner, () -> area(owner, areaField));
            }
        }
    }

    // A shape field of owner, or one element of an array field ("techBoxes[3]").
    static java.awt.Shape area(Object owner, String field) {
        int bracket = field.indexOf('[');
        if (bracket < 0) {
            Object v = rotpa.module.game.Reflect.get(owner, field);
            return v instanceof java.awt.Shape ? (java.awt.Shape) v : null;
        }
        Object arr = rotpa.module.game.Reflect.get(owner, field.substring(0, bracket));
        int i = Integer.parseInt(field.substring(bracket + 1, field.length() - 1));
        if (arr instanceof Object[] && i < ((Object[]) arr).length && ((Object[]) arr)[i] instanceof java.awt.Shape) {
            return (java.awt.Shape) ((Object[]) arr)[i];
        }
        return null;
    }

    private static void linesInto(GraphBuilder b, Object prefix, Supplier<List<String>> source, Scroll.To scroll,
            List<NodeVtable> made) {
        List<String> now = source.get();
        final int count = now.size();
        for (int i = 0; i < count; i++) {
            final int n = i;
            NodeVtable vt = Ctl.line(() -> {
                List<String> live = source.get();
                return n < live.size() ? live.get(n) : "";
            });
            if (scroll != null) {
                vt.onFocus = () -> scroll.to(n, count);
            }
            made.add(vt);
            b.addItem(ControlId.structural(CompositeKey.of(prefix, "line", i)), vt);
        }
    }

    static void line(GraphBuilder b, Object key, Supplier<String> text) {
        b.addItem(ControlId.structural(CompositeKey.of(key, "l")), Ctl.line(text));
    }

    static void item(GraphBuilder b, Object key, NodeVtable vt) {
        b.addItem(ControlId.structural(CompositeKey.of(key, "i")), vt);
    }

    /** A choice the game cycles, as a dropdown (CycleChoice). */
    static <T> void choice(GraphBuilder b, Object key, Supplier<String> label, Supplier<String> value, Object hotspot,
            rotpa.module.game.CycleChoice.Source<T> src) {
        rotpa.module.game.CycleChoice.build(b, ControlId.structural(CompositeKey.of(key, "i")), label, value, hotspot,
                null, src, null);
    }
}
