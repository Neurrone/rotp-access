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
            b.addItem(ControlId.structural(CompositeKey.of(prefix, "line", i)), vt);
        }
    }

    static void line(GraphBuilder b, Object key, Supplier<String> text) {
        b.addItem(ControlId.structural(CompositeKey.of(key, "l")), Ctl.line(text));
    }

    static void item(GraphBuilder b, Object key, NodeVtable vt) {
        b.addItem(ControlId.structural(CompositeKey.of(key, "i")), vt);
    }
}
