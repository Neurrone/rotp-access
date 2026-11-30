package rotpa.module.game;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

/**
 * Synthetic mouse input, delivered straight to a game component's own mouse
 * listeners (Component.dispatchEvent), never through the OS: the pointer does
 * not move. ROTP's custom-painted screens decide what a click does from its
 * position, button and modifiers, so a click at a control's position runs
 * exactly the game's own handler for it. EDT only.
 *
 * <p>Buttons are 1 left, 2 middle, 3 right; modifiers are InputEvent
 * *_DOWN_MASK bits (Shift, Ctrl, Alt).</p>
 */
public final class Mouse {
    private Mouse() {
    }

    /**
     * Focus went to a control with no hover of its own: the mouse leaves the
     * component the last hover went to, as a real mouse moving off it would.
     */
    public static void leave() {
        Component last = lastHovered == null ? null : lastHovered.get();
        lastHovered = null;
        if (last != null) {
            last.dispatchEvent(new MouseEvent(last, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1,
                    0, false, MouseEvent.NOBUTTON));
        }
    }

    // Synthetic hovers sent so far: a landing that sent none of its own gets the default one.
    private static long hovers;

    /** Synthetic hovers sent so far (RotpaModule tells whether a landing hovered by itself). */
    public static long hovers() {
        return hovers;
    }

    // Where the last synthetic hover went, in its component's coordinates.
    private static Point lastPoint;

    /** The last synthetic hover's point in target's coordinates, or null (the dev hover audit). */
    public static Point lastHoverIn(Component target) {
        Component last = lastHovered == null ? null : lastHovered.get();
        if (last == null || lastPoint == null || target == null) {
            return null;
        }
        return javax.swing.SwingUtilities.convertPoint(last, lastPoint, target);
    }

    // The component the last synthetic hover went to.
    private static java.lang.ref.WeakReference<Component> lastHovered;

    public static Point center(Rectangle r) {
        return new Point(r.x + r.width / 2, r.y + r.height / 2);
    }

    /** The hover a mouse resting at p would cause (the game's mouseMoved). */
    public static void hover(Component c, Point p) {
        // A mouse that moves on to another component leaves the last one:
        // its mouseExited clears the hover highlight it drew (the main button
        // bar, the Planets panes), which would otherwise stay lit. Also when
        // it is no longer showing: a screen's Exit button clicked by the mod
        // keeps its highlight for the next time the screen opens otherwise.
        Component last = lastHovered == null ? null : lastHovered.get();
        if (last != null && last != c) {
            last.dispatchEvent(new MouseEvent(last, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1,
                    0, false, MouseEvent.NOBUTTON));
        }
        lastHovered = new java.lang.ref.WeakReference<Component>(c);
        lastPoint = new Point(p);
        hovers++;
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, p.x, p.y, 0,
                false, MouseEvent.NOBUTTON));
    }

    /**
     * The hover of a mouse resting on a control's hotspot: at the centre of
     * its main area, sent to the component drawn there (the deepest under
     * that point). False when it has no drawn area now.
     */
    public static boolean hoverAt(Object hotspot) {
        if (!(hotspot instanceof Hotspot)) {
            return false;
        }
        Hotspot h = (Hotspot) hotspot;
        Component owner = h.owner;
        if (owner == null || !owner.isShowing()) {
            return false;
        }
        java.awt.Rectangle r = h.in(owner);
        if (r == null) {
            return false;
        }
        Point p = center(r);
        Component deep = javax.swing.SwingUtilities.getDeepestComponentAt(owner, p.x, p.y);
        if (deep == null) {
            deep = owner;
        }
        hover(deep, javax.swing.SwingUtilities.convertPoint(owner, p, deep));
        return true;
    }

    /** Hover there, then press, release and click the button with the modifiers held. */
    public static void click(Component c, Point p, int button, int modifiers) {
        hover(c, p);
        long when = System.currentTimeMillis();
        int down = modifiers | buttonMask(button);
        boolean popup = button == MouseEvent.BUTTON3;
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, when, down, p.x, p.y, 1, popup, button));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, when, modifiers, p.x, p.y, 1, false, button));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, when, modifiers, p.x, p.y, 1, false, button));
    }

    /** One wheel notch at p: rotation -1 is away from the user (up), +1 toward (down). */
    public static void wheel(Component c, Point p, int rotation, int modifiers) {
        c.dispatchEvent(new MouseWheelEvent(c, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), modifiers, p.x, p.y,
                0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
    }

    /** A left press at p with no release (the start of a drag; the game's mousePressed only). */
    public static void press(Component c, Point p) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    /** A left-button drag to p (after {@link #press}): the game's mouseDragged. */
    public static void drag(Component c, Point p) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private static int buttonMask(int button) {
        switch (button) {
            case MouseEvent.BUTTON2:
                return InputEvent.BUTTON2_DOWN_MASK;
            case MouseEvent.BUTTON3:
                return InputEvent.BUTTON3_DOWN_MASK;
            default:
                return InputEvent.BUTTON1_DOWN_MASK;
        }
    }
}
