package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.model.game.GameSession;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;

/**
 * The controls the empire-management screens declare (Planets, Fleets,
 * Systems): read-only lines, buttons that run a game call, and the game's
 * painted controls, operated where the game draws them so its own mouse
 * handler decides (focus hovers there; Enter, Delete and Backslash click
 * with the modifiers held; Left/Right turn its wheel). Every text is a
 * supplier read when spoken; every node standing for something drawn has a
 * hotspot.
 */
final class W {
    private W() {
    }

    static ControlId id(Object... parts) {
        return ControlId.structural(CompositeKey.of(parts));
    }

    /** A line of text the screen shows, drawn at shape on owner. */
    static NodeVtable line(Supplier<String> text, Component owner, Supplier<? extends Shape> shape) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = new ArrayList<NodeAnnouncement>(
                Collections.singletonList(new NodeAnnouncement(text, true, AnnouncementKinds.LABEL)));
        return at(vt, owner, shape);
    }

    /** A line placed later (its hotspot set by the caller). */
    static NodeVtable line(Supplier<String> text) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = new ArrayList<NodeAnnouncement>(
                Collections.singletonList(new NodeAnnouncement(text, true, AnnouncementKinds.LABEL)));
        return vt;
    }

    /** A line with no shape of its own, placed where the game draws its text. */
    static NodeVtable drawnLine(Supplier<String> text) {
        NodeVtable vt = line(text);
        vt.hotspot = rotpa.module.game.DrawnText.spot(text);
        return vt;
    }

    /** A line drawn over the whole of a component (a panel of text). */
    static NodeVtable line(Supplier<String> text, Component owner) {
        return line(text, owner, owner == null ? () -> null : () -> whole(owner));
    }

    static Rectangle whole(Component c) {
        return c == null ? null : new Rectangle(0, 0, c.getWidth(), c.getHeight());
    }

    /** A button that runs act; unavailable says so instead of acting. Refused while a turn runs. */
    static NodeVtable button(Supplier<String> label, BooleanSupplier enabled, Runnable act) {
        NodeVtable vt = GameControls.button(label, enabled, null);
        vt.onActivate = () -> {
            if (busy()) {
                return;
            }
            if (enabled != null && !enabled.getAsBoolean()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            act.run();
        };
        return vt;
    }

    /**
     * A control the game paints on owner at shape: focus is the hover there,
     * every click key the game's own click (button and modifiers), and then
     * after says what changed (read back from the game).
     */
    static NodeVtable painted(NodeVtable vt, Component owner, Supplier<? extends Shape> shape, Runnable after) {
        vt.onFocus = () -> hover(owner, shape.get());
        vt.onClick = (button, mods) -> {
            if (busy()) {
                return;
            }
            if (click(owner, shape.get(), button, mods) && after != null) {
                after.run();
            }
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        return at(vt, owner, shape);
    }

    /** Left/Right on a painted control turn the game's mouse wheel over it (Shift held for a large step). */
    static NodeVtable wheel(NodeVtable vt, Component owner, Supplier<? extends Shape> shape, boolean upIsMore,
            Runnable after) {
        vt.controlType = ControlTypes.SLIDER;
        vt.onAdjust = (sign, large) -> {
            if (busy()) {
                return;
            }
            int rot = upIsMore ? -sign : sign;
            int mods = large ? java.awt.event.InputEvent.SHIFT_DOWN_MASK : 0;
            if (GameControls.wheel(owner, shape.get(), rot, mods, "wheel") && after != null) {
                after.run();
            }
        };
        return vt;
    }

    static void hover(Component owner, Shape s) {
        if (owner != null && owner.isShowing() && GameControls.painted(s)) {
            Mouse.hover(owner, GameControls.inside(s));
        }
    }

    static boolean click(Component owner, Shape s, int button, int mods) {
        if (owner == null || !owner.isShowing() || !GameControls.painted(s)) {
            ModLog.error("cannot click: " + (owner == null ? "no component" : owner.getClass().getName())
                    + " has not drawn the control", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return false;
        }
        Point p = GameControls.inside(s);
        GameControls.withModifiers(mods, () -> Mouse.click(owner, p, button, mods));
        return true;
    }

    static NodeVtable at(NodeVtable vt, Component owner, Supplier<? extends Shape> shape) {
        vt.hotspot = new Hotspot(owner, () -> {
            Shape s = owner == null ? null : shape.get();
            return GameControls.painted(s) ? s.getBounds() : null;
        });
        return vt;
    }

    /** Usage hints as the readout's last part and the control buffer's lines. */
    static NodeVtable hints(NodeVtable vt, Supplier<List<String>> hints) {
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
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

    /** Lines kept in the control buffer (a help text, a list behind a count). */
    static NodeVtable details(NodeVtable vt, Supplier<List<String>> lines) {
        Supplier<List<String>> old = vt.details;
        vt.details = () -> {
            List<String> all = new ArrayList<String>();
            if (old != null) {
                all.addAll(old.get());
            }
            all.addAll(lines.get());
            return all;
        };
        return vt;
    }

    /** A titled section: a region the group keys jump between. */
    static void section(GraphBuilder b, Object key, Supplier<String> title) {
        b.setRegion(key);
        b.pushContext(key, title);
    }

    static void end(GraphBuilder b) {
        b.popContext();
    }

    /** A turn is being processed: orders and edits wait (said). */
    static boolean busy() {
        if (GameSession.performingTurn()) {
            Speech.say(Loc.get("ui", "turn.busy"));
            return true;
        }
        return false;
    }

    static String join(String a, String b) {
        if (a == null || a.isEmpty()) {
            return b == null ? "" : b;
        }
        if (b == null || b.isEmpty()) {
            return a;
        }
        return Loc.get("ui", "empire.join", "a", a, "b", b);
    }

    /** A shape field of owner (or one element of an array field: "boxes[3]"). */
    static Shape field(Object owner, String name) {
        if (owner == null) {
            return null;
        }
        int bracket = name.indexOf('[');
        if (bracket < 0) {
            Object v = Reflect.get(owner, name);
            return v instanceof Shape ? (Shape) v : null;
        }
        Object arr = Reflect.get(owner, name.substring(0, bracket));
        int i = Integer.parseInt(name.substring(bracket + 1, name.length() - 1));
        if (arr instanceof Object[] && i < ((Object[]) arr).length && ((Object[]) arr)[i] instanceof Shape) {
            return (Shape) ((Object[]) arr)[i];
        }
        return null;
    }

    /** The first component of class simpleName (an inner class's simple name) inside c. */
    static Component find(Container c, String simpleName) {
        if (c == null) {
            return null;
        }
        for (Component child : c.getComponents()) {
            if (child.getClass().getSimpleName().equals(simpleName)) {
                return child;
            }
            if (child instanceof Container) {
                Component found = find((Container) child, simpleName);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** Every component of class simpleName inside c, in layout order. */
    static List<Component> findAll(Container c, String simpleName, List<Component> out) {
        if (c == null) {
            return out;
        }
        for (Component child : c.getComponents()) {
            if (child.getClass().getSimpleName().equals(simpleName)) {
                out.add(child);
            } else if (child instanceof Container) {
                findAll((Container) child, simpleName, out);
            }
        }
        return out;
    }

    /** The game's text, its markup taken out. */
    static String clean(String s) {
        return GameControls.clean(s);
    }

    static String t(String key, Object... args) {
        String[] vals = new String[args.length];
        for (int i = 0; i < args.length; i++) {
            vals[i] = String.valueOf(args[i]);
        }
        return rotpa.module.game.GameText.t(key, vals);
    }
}
