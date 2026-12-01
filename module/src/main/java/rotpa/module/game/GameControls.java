package rotpa.module.game;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;

/**
 * The game's painted controls as the mod operates them: a click or a hover
 * at the shape the game last painted (its own mouse handler decides what the
 * click does), one of its hotkeys handed to its own key handler, and the
 * readout nodes for the common kinds (text, button, check box). A control
 * the game did not paint this frame (empty bounds) is never clicked blind:
 * the attempt is logged and the player told.
 */
public final class GameControls {
    private GameControls() {
    }

    /** Whether the game painted the shape (non-empty bounds). */
    public static boolean painted(Shape s) {
        if (s == null) {
            return false;
        }
        Rectangle r = s.getBounds();
        return r.width > 0 && r.height > 0;
    }

    /** A point the shape contains: its bounds' centre, or the first inside point on the centre row. */
    public static Point inside(Shape s) {
        Rectangle r = s.getBounds();
        Point c = Mouse.center(r);
        if (s.contains(c)) {
            return c;
        }
        for (int dx = 1; dx < r.width; dx++) {
            if (s.contains(r.x + dx, c.y)) {
                return new Point(r.x + dx, c.y);
            }
        }
        return c;
    }

    /** Click the shape the game painted on c; false (logged and said) when it is not painted. */
    public static boolean click(Component c, Shape s, int button, int modifiers, String what) {
        if (c == null || !painted(s)) {
            ModLog.error("cannot click " + what + ": not painted on " + c, null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return false;
        }
        Point p = inside(s);
        withModifiers(modifiers, () -> Mouse.click(c, p, button, modifiers));
        return true;
    }

    /** Hover the shape, when painted (the hover mirror). */
    public static void hover(Component c, Shape s) {
        if (c != null && painted(s) && c.isShowing()) {
            Mouse.hover(c, inside(s));
        }
    }

    /** One wheel notch over the shape (rotation -1 up, +1 down), modifiers held; false when not painted. */
    public static boolean wheel(Component c, Shape s, int rotation, int modifiers, String what) {
        if (c == null || !painted(s)) {
            ModLog.error("cannot scroll " + what + ": not painted on " + c, null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return false;
        }
        Point p = inside(s);
        withModifiers(modifiers, () -> {
            Mouse.hover(c, p);
            Mouse.wheel(c, p, rotation, modifiers);
        });
        return true;
    }

    /**
     * Run r with the game's own modifier-key record (ModifierKeysState, which
     * some handlers read instead of the event) showing the forwarded
     * modifiers, then clear it again.
     */
    public static void withModifiers(int modifiers, Runnable r) {
        if (modifiers == 0) {
            r.run();
            return;
        }
        Component src = rotp.ui.RotPUI.instance();
        rotp.util.ModifierKeysState.set(new KeyEvent(src, KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
                modifiers, KeyEvent.VK_UNDEFINED, KeyEvent.CHAR_UNDEFINED));
        try {
            r.run();
        } finally {
            rotp.util.ModifierKeysState.set(new KeyEvent(src, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0,
                    KeyEvent.VK_UNDEFINED, KeyEvent.CHAR_UNDEFINED));
        }
    }

    /** One of the game's own hotkeys, handed to the panel's key handler as the game's dispatch would. */
    public static void key(BasePanel panel, int code, int modifiers) {
        char ch = code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z ? (char) ('a' + code - KeyEvent.VK_A)
                : KeyEvent.CHAR_UNDEFINED;
        panel.keyPressed(new KeyEvent(panel, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), modifiers, code, ch));
    }

    /** The first component of the type inside c (the game's Exit buttons are child components). */
    public static <T extends Component> T find(Container c, Class<T> type) {
        if (c == null) {
            return null;
        }
        for (Component child : c.getComponents()) {
            if (type.isInstance(child)) {
                return type.cast(child);
            }
            if (child instanceof Container) {
                T found = find((Container) child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** The game's text with its markup taken out (its help texts are HTML). */
    public static String clean(String s) {
        if (s == null) {
            return "";
        }
        return s.replaceAll("</h[1-6]>|<hr>", ". ").replaceAll("<br>|<BR>|<p>", ". ").replaceAll("<[^>]*>", " ").replace("&ensp;", " ")
                .replace("&emsp;", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }

    /** Lines of the game's text: one per paragraph, markup taken out, blanks dropped. */
    public static List<String> lines(String s) {
        List<String> out = new ArrayList<String>();
        if (s == null) {
            return out;
        }
        for (String part : s.split("<br>|<BR>|\n")) {
            String t = clean(part);
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    // ---- readout nodes ----

    /** A line of text the screen shows: read, not operated. */
    public static NodeVtable text(Supplier<String> label) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = new ArrayList<NodeAnnouncement>(
                Arrays.asList(new NodeAnnouncement(label, true, AnnouncementKinds.LABEL)));
        vt.details = Collections::emptyList;
        return vt;
    }

    /** A button: its label, whether it is available now, the usage hints for its other clicks. */
    public static NodeVtable button(Supplier<String> label, BooleanSupplier enabled, Supplier<List<String>> hints) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        if (enabled != null) {
            parts.add(new NodeAnnouncement(() -> enabled.getAsBoolean() ? null : Loc.get("ui", "state.unavailable"),
                    true, AnnouncementKinds.ENABLED));
        }
        if (hints != null) {
            parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        }
        vt.announcements = parts;
        vt.details = hints != null ? hints : Collections::emptyList;
        vt.searchText = label;
        return vt;
    }

    /**
     * A slider: "label, slider, value", the value live and spoken after each
     * step (its stateText). The label loses a trailing colon (the game's
     * "Build Limit:").
     */
    public static NodeVtable slider(Supplier<String> label, Supplier<String> value) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        Supplier<String> name = () -> noColon(label.get());
        vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                new NodeAnnouncement(name, false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(value, true, AnnouncementKinds.VALUE)));
        vt.stateText = value;
        vt.searchText = name;
        return vt;
    }

    /** The text without a trailing colon. */
    public static String noColon(String s) {
        String t = s == null ? "" : s.trim();
        while (t.endsWith(":")) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    /** A check box: its label and checked state (live). */
    public static NodeVtable check(Supplier<String> label, BooleanSupplier checked) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TOGGLE;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> Loc.get("ui", checked.getAsBoolean() ? "state.checked" : "state.unchecked"),
                true, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.stateText = () -> Loc.get("ui", checked.getAsBoolean() ? "state.checked" : "state.unchecked");
        vt.searchText = label;
        return vt;
    }

    /**
     * Where a control is drawn: the union of the shapes the game keeps for it
     * (a slider's label, bar and arrows), read live; shapes not painted are left out.
     */
    @SafeVarargs
    public static Hotspot spot(Component owner, Supplier<? extends Shape>... shapes) {
        return new Hotspot(owner, () -> {
            Rectangle out = null;
            for (Supplier<? extends Shape> s : shapes) {
                Shape shape = s.get();
                if (!painted(shape)) {
                    continue;
                }
                Rectangle r = shape.getBounds();
                out = out == null ? r : out.union(r);
            }
            return out;
        });
    }

    /** A whole component (an Exit button, a slot panel) as a control's hotspot. */
    public static Hotspot spot(Component c) {
        return new Hotspot(c, () -> new Rectangle(0, 0, c.getWidth(), c.getHeight()));
    }
}
