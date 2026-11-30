package rotpa.module.game;

import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Where the game draws its text: every call of its text helper
 * (rotp.util.Base.drawString, which its shadowed and bordered strings go
 * through) is recorded with the string's box in the frame's root pane. A
 * line the mod reads with no shape of the game's own to point at (a label, a
 * report line) finds its place here by its text, so focus on it hovers where
 * it is drawn and the coverage check sees it (owner, 2026-11-30: every drawn
 * thing has its place).
 */
public final class DrawnText {
    private DrawnText() {
    }

    private static final class Entry {
        final String text;
        final Rectangle box;
        final long seq;

        Entry(String text, Rectangle box, long seq) {
            this.text = text;
            this.box = box;
            this.seq = seq;
        }
    }

    // The latest box of each drawn string at each place (a string drawn in
    // several places keeps each; a place drawn again keeps its latest).
    private static final Map<String, List<Entry>> drawn = new HashMap<String, List<Entry>>();
    private static long seq;
    private static final int MAX_TEXTS = 20000;

    /** The hook (RotpaModule.gameCall): g drew s at (x, y), its baseline. EDT only. */
    public static void drawn(Object graphics, Object text, Object x, Object y) {
        if (!(graphics instanceof Graphics2D) || !(text instanceof String) || !(x instanceof Integer)
                || !(y instanceof Integer)) {
            return;
        }
        String s = squeeze(((String) text).trim());
        if (s.isEmpty()) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics;
        FontMetrics fm = g.getFontMetrics();
        Rectangle user = new Rectangle((Integer) x, (Integer) y - fm.getAscent(), fm.stringWidth((String) text),
                fm.getAscent() + fm.getDescent());
        Rectangle device = g.getTransform().createTransformedShape(user).getBounds();
        AffineTransform scale = g.getDeviceConfiguration().getDefaultTransform();
        double sx = scale.getScaleX() == 0 ? 1 : scale.getScaleX();
        double sy = scale.getScaleY() == 0 ? 1 : scale.getScaleY();
        Rectangle box = new Rectangle((int) Math.round(device.x / sx), (int) Math.round(device.y / sy),
                (int) Math.round(device.width / sx), (int) Math.round(device.height / sy));
        if (drawn.size() > MAX_TEXTS) {
            drawn.clear(); // a bound, not a cache: what is on screen is drawn again
        }
        List<Entry> at = drawn.computeIfAbsent(s, k -> new ArrayList<Entry>(2));
        // The same string drawn again at (about) the same place: the latest only
        // (a shadowed string's offset copies end on the foreground's place).
        for (int i = at.size() - 1; i >= 0; i--) {
            Rectangle r = at.get(i).box;
            if (Math.abs(r.x - box.x) <= 6 && Math.abs(r.y - box.y) <= 6) {
                at.remove(i);
            }
        }
        at.add(new Entry(s, box, ++seq));
    }

    // Runs of white space as one space, as find() looks lines up ("Turn  89"
    // is drawn with two). Allocates only when there is something to squeeze.
    private static String squeeze(String s) {
        boolean prevSpace = false;
        int i = 0;
        for (; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean space = Character.isWhitespace(c);
            if ((space && prevSpace) || (space && c != ' ')) {
                break;
            }
            prevSpace = space;
        }
        return i == s.length() ? s : s.replaceAll("\\s+", " ");
    }

    /** The root pane boxes are in. */
    public static Component root() {
        java.awt.Frame f = rotp.Rotp.getFrame();
        return f instanceof javax.swing.JFrame ? ((javax.swing.JFrame) f).getRootPane() : f;
    }

    /**
     * Where a line is drawn: its text as drawn, else the drawn pieces it is
     * made of on one row (a label and its value drawn apart), the latest
     * drawing first. Only boxes on what shows now (inside the root pane).
     */
    public static Rectangle find(String line) {
        Component root = root();
        return find(line, root == null ? null : new Rectangle(0, 0, root.getWidth(), root.getHeight()));
    }

    /**
     * Where a line is drawn inside an area of the root pane (the same text
     * drawn in several places, such as each side's equipment line).
     */
    public static Rectangle find(String line, Rectangle bounds) {
        if (line == null) {
            return null;
        }
        String text = line.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) {
            return null;
        }
        Entry best = latest(drawn.get(text), bounds);
        if (best != null) {
            return new Rectangle(best.box);
        }
        // The longest drawn piece of the line, then the others on its row.
        Entry lead = null;
        List<Entry> pieces = new ArrayList<Entry>();
        for (Map.Entry<String, List<Entry>> e : drawn.entrySet()) {
            String piece = e.getKey();
            if (piece.length() < 3 || !text.contains(piece)) {
                continue;
            }
            Entry en = latest(e.getValue(), bounds);
            if (en == null) {
                continue;
            }
            pieces.add(en);
            if (lead == null || piece.length() > lead.text.length()
                    || (piece.length() == lead.text.length() && en.seq > lead.seq)) {
                lead = en;
            }
        }
        if (lead == null) {
            return null;
        }
        Rectangle out = new Rectangle(lead.box);
        for (Entry p : pieces) {
            if (p != lead && Math.abs(p.box.getCenterY() - lead.box.getCenterY()) < lead.box.height
                    && Math.abs(p.box.x - lead.box.x) < 600) {
                out = out.union(p.box);
            }
        }
        return out;
    }

    private static Entry latest(List<Entry> entries, Rectangle bounds) {
        Entry best = null;
        if (entries == null) {
            return null;
        }
        for (Entry e : entries) {
            if (bounds != null && !bounds.intersects(e.box)) {
                continue;
            }
            if (best == null || e.seq > best.seq) {
                best = e;
            }
        }
        return best;
    }

    /** A hotspot on where a line is drawn inside an area of the root pane (read live), found by its text. */
    public static Hotspot spot(Supplier<String> line, Supplier<Rectangle> within) {
        return new Hotspot(root(), () -> {
            Rectangle area = within.get();
            return area == null ? null : find(line.get(), area);
        });
    }

    /** A hotspot on where a line is drawn, found by its text. */
    public static Hotspot spot(Supplier<String> line) {
        return new Hotspot(root(), () -> find(line.get()));
    }
}
