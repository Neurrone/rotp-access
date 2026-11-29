package rotpa.core.buffers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import rotpa.contracts.ModLog;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.GraphAnnouncer;
import rotpa.core.graph.GraphNode;
import rotpa.core.graph.NodeAnnouncement;

/**
 * The control buffer's lines for a focused node: its head line (the state,
 * label, value parts of its readout, never the role word or the "n of m"
 * position), then one line per description part
 * ({@link AnnouncementKinds#TOOLTIP}), then the vtable's
 * {@link rotpa.core.graph.NodeVtable#details}, one line each. A detail that
 * only repeats the head line, a head part or a comma-separated piece of one
 * (an item tooltip whose title is the item's name, through markup or not) or
 * an earlier detail is folded; blank lines are dropped. Read live on every
 * buffer keypress.
 */
public final class NodeLines {
    private NodeLines() {
    }

    // The node's declared tooltip, as lines.
    private static List<String> tooltips(GraphNode node) {
        List<String> out = new ArrayList<String>();
        if (node.vtable.tooltip == null) {
            return out;
        }
        try {
            List<String> t = node.vtable.tooltip.get();
            if (t != null) {
                out.addAll(t);
            }
        } catch (Throwable t) {
            ModLog.error("buffer lines: a tooltip failed", t);
        }
        return out;
    }

    /**
     * What is read after a node's readout when focus lands on it and the
     * player has tooltips read: its tooltip, or with none its details, leaving
     * out anything the readout already said (a description part, the usage
     * hint, a repeat of the label).
     */
    public static List<String> spokenTooltip(GraphNode node) {
        List<String> out = new ArrayList<String>();
        if (node == null) {
            return out;
        }
        Set<String> said = new HashSet<String>();
        for (NodeAnnouncement part : GraphAnnouncer.effectiveAnnouncements(node)) {
            if (part == null || part.text == null) {
                continue;
            }
            String text;
            try {
                text = part.text.get();
            } catch (Throwable t) {
                continue;
            }
            if (text == null) {
                continue;
            }
            String clean = bare(TextFilter.clean(text));
            said.add(clean);
            for (String piece : clean.split("\\. |, ")) {
                said.add(bare(piece));
            }
        }
        for (String h : GraphAnnouncer.hintLines(node)) {
            said.add(bare(TextFilter.clean(h)));
        }
        List<String> lines = tooltips(node);
        if (node.vtable.tooltip == null && node.vtable.details != null) {
            try {
                List<String> d = node.vtable.details.get();
                if (d != null) {
                    lines.addAll(d);
                }
            } catch (Throwable t) {
                ModLog.error("tooltip: details failed", t);
            }
        }
        for (String line : lines) {
            String clean = line == null ? "" : bare(TextFilter.clean(line));
            if (!clean.isEmpty() && said.add(clean)) {
                out.add(line);
            }
        }
        return out;
    }

    // A line compared without the punctuation that ends it: a guide heading
    // "Graphics Level:" repeats the label "Graphics Level".
    private static String bare(String s) {
        String t = s.trim();
        while (!t.isEmpty() && ":.,;".indexOf(t.charAt(t.length() - 1)) >= 0) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    public static List<String> lines(GraphNode node) {
        List<String> out = new ArrayList<String>();
        if (node == null) {
            return out;
        }
        List<String> head = new ArrayList<String>();
        List<String> details = new ArrayList<String>();
        for (NodeAnnouncement part : GraphAnnouncer.effectiveAnnouncements(node)) {
            if (part == null || part.text == null || AnnouncementKinds.ROLE.equals(part.kind)
                    || AnnouncementKinds.POSITION.equals(part.kind)
                    || AnnouncementKinds.EXPANDED.equals(part.kind)
                    || AnnouncementKinds.HINT.equals(part.kind)) {
                continue;
            }
            String text = null;
            try {
                text = part.text.get();
            } catch (Throwable t) {
                ModLog.error("buffer lines: a part failed", t);
            }
            if (text == null || text.trim().isEmpty()) {
                continue;
            }
            (part.ownLine || AnnouncementKinds.TOOLTIP.equals(part.kind) ? details : head).add(text);
        }

        Set<String> seen = new HashSet<String>();
        if (!head.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String h : head) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(h);
                // Said already: the part, and each piece of a part that joins
                // several ("First Boss, achieved" has said "First Boss").
                String clean = TextFilter.clean(h);
                seen.add(bare(clean));
                for (String piece : clean.split(",")) {
                    seen.add(bare(piece));
                }
            }
            // And the whole line: a card's title line is its name and tier.
            seen.add(bare(TextFilter.clean(sb.toString())));
            out.add(sb.toString());
        }

        details.addAll(tooltips(node));
        if (node.vtable.details != null) {
            try {
                List<String> own = node.vtable.details.get();
                if (own != null) {
                    details.addAll(own);
                }
            } catch (Throwable t) {
                ModLog.error("buffer lines: details failed", t);
            }
        }
        // A detail repeating a head part, or an earlier detail (the same
        // tooltip reached twice), is folded: the reader steps through new
        // information only. The usage hints come last, in the order they are
        // read: the readout, its tooltip, then the hints.
        List<String> hints = GraphAnnouncer.hintLines(node);
        Set<String> hintSet = new HashSet<String>();
        for (String h : hints) {
            hintSet.add(bare(TextFilter.clean(h)));
        }
        for (String line : details) {
            if (line == null) {
                continue;
            }
            String clean = bare(TextFilter.clean(line));
            if (!clean.isEmpty() && !hintSet.contains(clean) && seen.add(clean)) {
                out.add(line);
            }
        }
        for (String h : hints) {
            String clean = bare(TextFilter.clean(h));
            if (!clean.isEmpty() && seen.add(clean)) {
                out.add(h);
            }
        }
        return out;
    }
}
