package rotpa.module.map;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.function.Predicate;
import java.util.function.Supplier;

import rotp.ui.main.MainUI;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;

/**
 * The side panel's sub-panes as the game shows them right now (the colony
 * card's info, spending, slider and ship panes; the order cards' panes),
 * found by class name among the showing components of the map's display
 * panel, read fresh on every use. Their painted areas are the hotspots of
 * the mod's controls and the targets of the clicks the mod forwards.
 */
final class SidePanes {
    private SidePanes() {
    }

    /** The first showing pane of the class (simple name) that passes the test, or null. */
    static Component find(String simpleName, Predicate<Component> test) {
        MainUI main = GameMap.mainUI();
        if (main == null || main.displayPanel() == null) {
            return null;
        }
        return find(main.displayPanel(), simpleName, test);
    }

    static Component find(String simpleName) {
        return find(simpleName, c -> true);
    }

    private static Component find(Container c, String simpleName, Predicate<Component> test) {
        for (Component child : c.getComponents()) {
            if (!child.isShowing()) {
                continue;
            }
            if (isA(child.getClass(), simpleName) && test.test(child)) {
                return child;
            }
            if (child instanceof Container) {
                Component found = find((Container) child, simpleName, test);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** The n-th showing pane of the class, in component order (0 = first). */
    static Component nth(String simpleName, int n) {
        int[] left = {n};
        return find(simpleName, c -> left[0]-- == 0);
    }

    /** A whole pane's area in the display panel's coordinates (for Hotspot.with). */
    static Supplier<Shape> paneArea(Supplier<Component> pane) {
        return () -> {
            MainUI main = GameMap.mainUI();
            Component c = pane.get();
            if (main == null || c == null || !c.isShowing()) {
                return null;
            }
            return javax.swing.SwingUtilities.convertRectangle(c, new Rectangle(0, 0, c.getWidth(), c.getHeight()),
                    main.displayPanel());
        };
    }

    // The class or one of its superclasses has this simple name.
    private static boolean isA(Class<?> cls, String simpleName) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            if (c.getSimpleName().equals(simpleName)) {
                return true;
            }
        }
        return false;
    }

    /** The spending pane's slider for a category (EmpireSliderPane.category). */
    static Component slider(int cat) {
        return find("EmpireSliderPane", c -> {
            Integer k = Reflect.get(c, "category");
            return k != null && k == cat;
        });
    }

    /** A shape field of a pane, read live. */
    static Supplier<Shape> shape(Supplier<Component> pane, String field) {
        return () -> {
            Component c = pane.get();
            return c == null ? null : Reflect.<Shape>get(c, field);
        };
    }

    /**
     * A hotspot on shape fields of a pane found live, held in the display
     * panel's coordinates (the panes come and go with the card shown).
     */
    static Hotspot spot(Supplier<Component> pane, String... fields) {
        MainUI main = GameMap.mainUI();
        final Component owner = main == null ? null : main.displayPanel();
        return new Hotspot(owner, () -> {
            Component c = pane.get();
            if (c == null || owner == null || !c.isShowing()) {
                return null;
            }
            Rectangle out = null;
            for (String f : fields) {
                Shape s = Reflect.get(c, f);
                if (!GameControls.painted(s)) {
                    continue;
                }
                out = out == null ? s.getBounds() : out.union(s.getBounds());
            }
            return out == null ? null : javax.swing.SwingUtilities.convertRectangle(c, out, owner);
        });
    }

    /**
     * A hotspot on a horizontal band of a pane (top and bottom as fractions
     * of its height): text a pane draws in one place, with no shape of its
     * own (FleetDetailPane's title and destination line, above its ships).
     */
    static Hotspot band(Supplier<Component> pane, double top, double bottom) {
        MainUI main = GameMap.mainUI();
        final Component owner = main == null ? null : main.displayPanel();
        return new Hotspot(owner, () -> {
            Component c = pane.get();
            if (c == null || owner == null || !c.isShowing()) {
                return null;
            }
            int y0 = (int) (c.getHeight() * top);
            int y1 = (int) (c.getHeight() * bottom);
            return javax.swing.SwingUtilities.convertRectangle(c, new Rectangle(0, y0, c.getWidth(), y1 - y0),
                    owner);
        });
    }

    /** A hotspot on an area of a pane found live, computed from the pane (its own coordinates). */
    static Hotspot area(Supplier<Component> pane, java.util.function.Function<Component, Rectangle> in) {
        MainUI main = GameMap.mainUI();
        final Component owner = main == null ? null : main.displayPanel();
        return new Hotspot(owner, () -> {
            Component c = pane.get();
            Rectangle r = c == null ? null : in.apply(c);
            if (r == null || owner == null || !c.isShowing()) {
                return null;
            }
            return javax.swing.SwingUtilities.convertRectangle(c, r, owner);
        });
    }

    /** The game's scaling of a design size (Base.scaled), for a pane's drawn layout. */
    static int scaled(Component c, int n) {
        return c instanceof rotp.ui.BasePanel ? ((rotp.ui.BasePanel) c).scaled(n) : n;
    }

    /** A hotspot on a whole pane found live. */
    static Hotspot whole(Supplier<Component> pane) {
        MainUI main = GameMap.mainUI();
        final Component owner = main == null ? null : main.displayPanel();
        return new Hotspot(owner, () -> {
            Component c = pane.get();
            if (c == null || owner == null || !c.isShowing()) {
                return null;
            }
            return javax.swing.SwingUtilities.convertRectangle(c, new Rectangle(0, 0, c.getWidth(), c.getHeight()),
                    owner);
        });
    }

    /**
     * Click a governor-row box: the spending pane keeps the box, but its
     * governor row (the slider pane of category -1, drawn at the pane's top
     * left) gets the mouse.
     */
    static boolean clickRow(Supplier<Component> spendingPane, String field, int button, int modifiers) {
        Component outer = spendingPane.get();
        Shape s = outer == null ? null : Reflect.get(outer, field);
        Component row = slider(-1);
        if (row != null && s != null && outer != null) {
            s = javax.swing.SwingUtilities.convertRectangle(outer, s.getBounds(), row);
        }
        return GameControls.click(row, s, button, modifiers, field);
    }

    /** The game's hover on a shape field of the pane (the hover mirror: the advisor shows its help). */
    static void hover(Supplier<Component> pane, String field) {
        Component c = pane.get();
        GameControls.hover(c, c == null ? null : Reflect.<Shape>get(c, field));
    }

    /** Click a shape field of the pane with the game's own mouse handler; false (said and logged) when not drawn. */
    static boolean click(Supplier<Component> pane, String field, int button, int modifiers) {
        Component c = pane.get();
        Shape s = c == null ? null : Reflect.get(c, field);
        return GameControls.click(c, s, button, modifiers, field);
    }
}
