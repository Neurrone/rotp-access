package rotpa.module;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Shape;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import rotp.ui.BasePanel;
import rotp.ui.BaseText;
import rotp.ui.RotPUI;
import rotpa.core.graph.GraphNode;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.game.Hotspot;

/**
 * The dev coverage check (GET /coverage): what the game draws on the current
 * screen that no control of the mod stands for. The game's clickable areas
 * are found where its panels keep them: Rectangle (and Box) fields, BaseText
 * fields, other Shapes, and arrays and lists of those, on the top panel (the
 * frame's glass pane when one is up, else RotPUI's selected panel) and the
 * game panels inside it; plus the showing Swing controls (buttons, text
 * fields, lists, combo boxes, tables, sliders). Each is covered when a mod
 * control's hotspot overlaps it. Areas a field holds without being drawn
 * (empty, or outside the panel) are skipped. A field that is never a control
 * (a layout rectangle) shows up as uncovered: read the game's code before
 * declaring a gap, and list known non-controls in {@link #IGNORED}.
 */
final class Coverage {
    private Coverage() {
    }

    /** Fields known to hold layout, not controls: "SimpleClassName.field". */
    private static final List<String> IGNORED = new ArrayList<String>();

    /** Fields not drawn while a condition holds although they keep their bounds. */
    private static final Map<String, java.util.function.BooleanSupplier> HIDDEN_WHEN =
            new LinkedHashMap<String, java.util.function.BooleanSupplier>();

    static {
        // The boxes registered for the help overlay (HelpUI): every drawn one is
        // also a field or in boxBaseList; a pooled options panel keeps stale
        // entries from the page it showed before, at bounds no longer drawn.
        IGNORED.add("BaseModPanel.boxHelpList");
        // The load, save and restart lists' whole area (drag-scrolling only): its rows are the controls.
        IGNORED.add("LoadListingPanel.listBox");
        IGNORED.add("FileListingPanel.listBox");
        // The restart picker's column headings: drawn, never hit-tested (SelectRestartEmpireUI
        // mouseMoved); the mod names its table's columns with the same words.
        for (String f : new String[] {"empireBox", "homeworldBox", "raceBox", "abilitiesBox", "valueBox"}) {
            IGNORED.add("SelectRestartEmpireUI." + f);
        }
        // Original species only: the centre portrait is painted over the six newer species' column.
        for (int i = 10; i < 16; i++) {
            HIDDEN_WHEN.put("SetupRaceUI.raceBox[" + i + "]",
                    () -> RotPUI.instance().newGameOptions().originalSpeciesOnly());
        }
    }

    private static final class Element {
        final String name;
        final Rectangle area; // in root-pane coordinates

        Element(String name, Rectangle area) {
            this.name = name;
            this.area = area;
        }
    }

    static String report(GraphNavigator nav) {
        JRootPane root = rotp.Rotp.getFrame().getRootPane();
        RotPUI ui = RotPUI.instance();
        Component top = ui.glassPane() != null ? ui.glassPane() : ui.selectedPanel();
        // A modal dialog of the game's (list, text, option and file boxes) is on top of everything.
        java.awt.Dialog dialog = rotpa.module.screens.DialogScreen.dialog();
        if (dialog instanceof javax.swing.JDialog) {
            root = ((javax.swing.JDialog) dialog).getRootPane();
            top = ((javax.swing.JDialog) dialog).getContentPane();
        }
        if (top == null) {
            return "no game panel showing\n";
        }
        List<Element> elements = new ArrayList<Element>();
        collect(top, root, elements, new IdentityHashMap<Object, Boolean>());

        List<Rectangle> hotspots = new ArrayList<Rectangle>();
        int nodes = 0;
        int withoutHotspot = 0;
        for (GraphNode n : nav.renderedNodes()) {
            nodes++;
            if (n.vtable.hotspot instanceof Hotspot) {
                hotspots.addAll(((Hotspot) n.vtable.hotspot).all(root));
            } else {
                withoutHotspot++;
            }
        }

        StringBuilder out = new StringBuilder();
        out.append("top panel: ").append(top.getClass().getName()).append('\n');
        out.append("mod controls: ").append(nodes).append(" (").append(withoutHotspot)
                .append(" without a hotspot)\n");
        out.append("game areas: ").append(elements.size()).append('\n');
        int uncovered = 0;
        for (Element e : elements) {
            if (!covered(e.area, hotspots)) {
                uncovered++;
                out.append("UNCOVERED ").append(e.name).append(" at ").append(e.area.x).append(',')
                        .append(e.area.y).append(' ').append(e.area.width).append('x').append(e.area.height)
                        .append('\n');
            }
        }
        out.append(uncovered == 0 ? "every game area is covered\n" : uncovered + " uncovered\n");
        return out.toString();
    }

    private static boolean covered(Rectangle area, List<Rectangle> hotspots) {
        int cx = area.x + area.width / 2;
        int cy = area.y + area.height / 2;
        for (Rectangle h : hotspots) {
            Rectangle grown = new Rectangle(h.x - 2, h.y - 2, h.width + 4, h.height + 4);
            if (grown.contains(cx, cy) || area.contains(h.x + h.width / 2, h.y + h.height / 2)) {
                return true;
            }
        }
        return false;
    }

    private static void collect(Component c, JRootPane root, List<Element> out, Map<Object, Boolean> seen) {
        if (!c.isShowing() || seen.put(c, Boolean.TRUE) != null) {
            return;
        }
        if (isSwingControl(c)) {
            out.add(new Element(c.getClass().getSimpleName() + " " + describe(c),
                    SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), root)));
            return;
        }
        if (c instanceof BasePanel) {
            skipNotControls(c, seen);
            fields(c, root, out, seen);
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                collect(child, root, out, seen);
            }
        }
    }

    // Swing components that are not controls: a BaseModPanel's Guide popup
    // (GuidePopUp: three JTextPanes showing the hovered box's guide, whose text
    // every mod control over a box carries in its details).
    private static void skipNotControls(Component panel, Map<Object, Boolean> seen) {
        if (!(panel instanceof rotp.ui.game.BaseModPanel)) {
            return;
        }
        // A compact page's description pane: the hovered setting's description
        // (Box.getDescription), the first line of every setting's details.
        if (panel instanceof rotp.ui.game.BaseCompactOptionsUI) {
            Object desc = rotpa.module.game.Reflect.get(panel, "descBox");
            if (desc != null) {
                seen.put(desc, Boolean.TRUE);
            }
        }
        Object guide = ((rotp.ui.game.BaseModPanel) panel).guidePopUp;
        for (String f : NOT_CONTROLS) {
            Object pane = rotpa.module.game.Reflect.get(guide, f);
            if (pane != null) {
                seen.put(pane, Boolean.TRUE);
            }
        }
    }

    private static final String[] NOT_CONTROLS = {"border", "margin", "pane"};

    // An options page's section title or spacer row (a Box, or the ModText
    // painting it, whose parameter is a title or a spacer): a title is read as
    // its section's name when focus enters the section, a spacer draws nothing,
    // and neither does anything when clicked (ParamTitle, ParamSpacer).
    private static boolean headingOrSpacer(Object v) {
        Object box = v;
        if (v instanceof rotp.ui.game.BaseModPanel.ModText) {
            box = rotpa.module.game.Reflect.get(v, "box");
        }
        if (!(box instanceof Rectangle) || !box.getClass().getName().equals("rotp.ui.game.BaseModPanel$Box")) {
            return false;
        }
        rotp.ui.util.IParam<?> p = rotpa.module.game.Reflect.call(box, "getParam");
        return p != null && (p.isTitle() || p instanceof rotp.ui.util.ParamSpacer);
    }

    private static boolean isSwingControl(Component c) {
        return c instanceof AbstractButton || c instanceof JTextComponent || c instanceof JList
                || c instanceof JComboBox || c instanceof JTable || c instanceof JSlider;
    }

    private static String describe(Component c) {
        if (c instanceof AbstractButton) {
            return "\"" + ((AbstractButton) c).getText() + "\"";
        }
        return c.getName() == null ? "" : c.getName();
    }

    // The panel's own fields, from its class up to (not including) BasePanel.
    private static void fields(Component panel, JRootPane root, List<Element> out, Map<Object, Boolean> seen) {
        Map<String, Rectangle> found = new LinkedHashMap<String, Rectangle>();
        for (Class<?> cls = panel.getClass(); cls != null && cls != BasePanel.class && cls != JPanel.class
                && cls != JComponent.class; cls = cls.getSuperclass()) {
            for (Field f : cls.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) {
                    continue;
                }
                String name = cls.getSimpleName() + "." + f.getName();
                if (IGNORED.contains(name)) {
                    continue;
                }
                Object v;
                try {
                    f.setAccessible(true);
                    v = f.get(panel);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    continue;
                }
                add(name, v, found, seen);
            }
        }
        Rectangle visible = new Rectangle(0, 0, panel.getWidth(), panel.getHeight());
        for (Map.Entry<String, Rectangle> e : found.entrySet()) {
            Rectangle r = e.getValue();
            java.util.function.BooleanSupplier hidden = HIDDEN_WHEN.get(e.getKey());
            if (hidden != null && hidden.getAsBoolean()) {
                continue;
            }
            if (r.width <= 0 || r.height <= 0 || !visible.intersects(r)) {
                continue;
            }
            out.add(new Element(e.getKey(), SwingUtilities.convertRectangle(panel, r, root)));
        }
    }

    private static void add(String name, Object v, Map<String, Rectangle> found, Map<Object, Boolean> seen) {
        if (v == null || v instanceof Component || headingOrSpacer(v)) {
            return;
        }
        if (v instanceof Rectangle) {
            if (seen.put(v, Boolean.TRUE) == null) {
                found.put(name, new Rectangle((Rectangle) v));
            }
        } else if (v instanceof BaseText) {
            BaseText t = (BaseText) v;
            if (seen.put(v, Boolean.TRUE) == null && rotpa.module.game.PaintedText.shown(t)) {
                found.put(name, new Rectangle(t.bounds()));
            }
        } else if (v instanceof rotp.ui.game.HelpUI.HelpSpec) {
            // A help bubble, painted by HelpUI from its spec.
            rotp.ui.game.HelpUI.HelpSpec h = (rotp.ui.game.HelpUI.HelpSpec) v;
            if (seen.put(v, Boolean.TRUE) == null) {
                found.put(name, new Rectangle(h.x(), h.y(), h.xe() - h.x(), h.ye() - h.y()));
            }
        } else if (v instanceof Shape) {
            if (seen.put(v, Boolean.TRUE) == null) {
                found.put(name, ((Shape) v).getBounds());
            }
        } else if (v.getClass().isArray() && !v.getClass().getComponentType().isPrimitive()) {
            int n = Math.min(Array.getLength(v), 500);
            for (int i = 0; i < n; i++) {
                add(name + "[" + i + "]", Array.get(v, i), found, seen);
            }
        } else if (v instanceof Collection) {
            int i = 0;
            for (Object o : (Collection<?>) v) {
                if (i >= 500) {
                    break;
                }
                add(name + "[" + i++ + "]", o, found, seen);
            }
        }
    }
}
