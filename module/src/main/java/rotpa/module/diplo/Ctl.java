package rotpa.module.diplo;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.Hints;
import rotpa.module.game.Mouse;

/**
 * The controls the diplomacy and espionage screens declare: read-only lines,
 * buttons that run a game handler, buttons the game draws over a shape (its
 * own mouse handler takes the click there), and stepped values. Every text is
 * a supplier read when spoken, never a copy.
 */
final class Ctl {
    private Ctl() {
    }

    /** A line of text the game shows. */
    static NodeVtable line(Supplier<String> text) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Collections.singletonList(new NodeAnnouncement(text, false, AnnouncementKinds.LABEL));
        // Where the game draws it, found by its text; a line with a shape of its
        // own (at, atFields) replaces this.
        vt.hotspot = rotpa.module.game.DrawnText.spot(text);
        return vt;
    }

    /** A line with extra lines in its review buffer (a tech's description, a list behind a count). */
    static NodeVtable line(Supplier<String> text, Supplier<List<String>> details) {
        NodeVtable vt = line(text);
        vt.details = details;
        return vt;
    }

    /**
     * A button that runs act (a game handler) on Enter. Unavailable while
     * enabled says no, and then Enter says so instead of acting.
     */
    static NodeVtable button(Supplier<String> label, BooleanSupplier enabled, Runnable act) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, true, AnnouncementKinds.LABEL));
        if (enabled != null) {
            parts.add(new NodeAnnouncement(
                    () -> enabled.getAsBoolean() ? null : Loc.get("ui", "state.unavailable"), true,
                    AnnouncementKinds.ENABLED));
        }
        vt.announcements = parts;
        vt.onActivate = () -> {
            if (enabled != null && !enabled.getAsBoolean()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            act.run();
        };
        return vt;
    }

    /** Adds usage hints (other clicks) as the readout's last part and the buffer's lines. */
    static NodeVtable hinted(NodeVtable vt, Supplier<List<String>> hints) {
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        parts.add(NodeAnnouncement.kinded(() -> Game.sentences(hints.get()), Hints.KIND));
        vt.announcements = parts;
        Supplier<List<String>> old = vt.details;
        vt.details = () -> {
            List<String> all = new ArrayList<String>();
            if (old != null) {
                all.addAll(old.get());
            }
            all.addAll(hints.get());
            return all;
        };
        return vt;
    }

    /**
     * A button the game draws over a shape on panel: focus mirrors the hover
     * there, and every click key goes to the game's own mouse handler at the
     * shape's centre, with the button and modifiers held. The shape is read
     * live (the game sets its bounds while painting); one with no area is not
     * drawn, and a click on it says unavailable.
     */
    static NodeVtable shapeButton(Supplier<String> label, Component panel, Supplier<Shape> shape,
            BooleanSupplier enabled) {
        NodeVtable vt = button(label, enabled, () -> click(panel, shape, 1, 0));
        vt.onFocus = () -> {
            Point p = center(shape.get());
            if (p != null) {
                Mouse.hover(panel, p);
            }
        };
        vt.onClick = (button, mods) -> {
            if (enabled != null && !enabled.getAsBoolean()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            click(panel, shape, button, mods);
        };
        return at(vt, panel, shape);
    }

    /** Where the node's game element is: the shape's bounds on panel (read live). */
    static NodeVtable at(NodeVtable vt, Component panel, Supplier<? extends Shape> shape) {
        vt.hotspot = new rotpa.module.game.Hotspot(panel, () -> {
            Shape s = panel == null ? null : shape.get();
            return s == null ? null : s.getBounds();
        });
        return vt;
    }

    /** Where the node is: the union of several of the game's shapes (a bar and its arrows). */
    static NodeVtable at(NodeVtable vt, Component panel, java.util.List<Supplier<? extends Shape>> shapes) {
        vt.hotspot = new rotpa.module.game.Hotspot(panel, () -> {
            Rectangle u = null;
            for (Supplier<? extends Shape> s : shapes) {
                Shape sh = panel == null ? null : s.get();
                if (drawn(sh)) {
                    u = u == null ? sh.getBounds() : u.union(sh.getBounds());
                }
            }
            return u;
        });
        return vt;
    }

    /** Where the node is: the union of the named shape fields of panel ("field" or "field[i]"). */
    static NodeVtable atFields(NodeVtable vt, Supplier<? extends Component> panel, String... fields) {
        vt.hotspot = new rotpa.module.game.Hotspot(panel.get(), () -> {
            Rectangle u = null;
            for (String f : fields) {
                Shape sh = Decl.area(panel.get(), f);
                if (drawn(sh)) {
                    u = u == null ? sh.getBounds() : u.union(sh.getBounds());
                }
            }
            return u;
        });
        return vt;
    }

    static boolean drawn(Shape s) {
        if (s == null) {
            return false;
        }
        Rectangle b = s.getBounds();
        return b.width > 0 && b.height > 0;
    }

    static Point center(Shape s) {
        if (!drawn(s)) {
            return null;
        }
        Rectangle b = s.getBounds();
        // A triangle's bounding-box centre is inside it for the game's arrows.
        return Mouse.center(b);
    }

    /** Click shape's centre on panel; false (and said) when the game has not drawn it. */
    static boolean click(Component panel, Supplier<Shape> shape, int button, int mods) {
        Point p = center(shape.get());
        if (p == null) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return false;
        }
        Mouse.click(panel, p, button, mods);
        return true;
    }

    /** A value stepped with Left/Right (large = Shift), its value part spoken after each step. */
    static NodeVtable stepper(Supplier<String> label, Supplier<String> value, NodeVtable.Adjust adjust) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(value, false, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.onAdjust = adjust;
        vt.stateText = value;
        return vt;
    }

    static String join(String a, String b) {
        if (a == null || a.isEmpty()) {
            return b;
        }
        if (b == null || b.isEmpty()) {
            return a;
        }
        return Loc.get("ui", "diplo.pair", "label", a, "value", b);
    }
}
