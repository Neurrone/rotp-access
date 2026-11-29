package rotpa.module.extras;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.TitledBorder;
import javax.swing.text.JTextComponent;

import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.text.HtmlLines;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Mouse;
import rotpa.module.game.TextEdit;

/**
 * The game's screens built of real Swing components (the DNA workshop and its
 * name editor in the main window, the governor's own window), read from the
 * components in the order the game adds them: a titled panel is a section
 * (its title the section's name), a label is text unless it names the field
 * or spinner after it, a text field is edited in place, a spinner is a slider
 * (Left/Right its own next and previous value), a combo box a dropdown, a
 * check box or toggle a toggle, a radio button a choice, a button a button.
 * Every control is operated through the component itself (a check box's own
 * click, a button's press and release where its owner listens to the mouse),
 * so the game's own listeners run. Focus is mirrored as the mouse entering the
 * control (the game's description line and guide popup follow it), and its
 * tooltip is the control's review-buffer text.
 */
final class SwingNodes {
    /** A component a screen reads its own way: true when it declared it (its children are not walked). */
    interface Custom {
        boolean build(Component c, GraphBuilder b);
    }

    private final GraphNavigator nav;
    private Component hovered;

    SwingNodes(GraphNavigator nav) {
        this.nav = nav;
    }

    /** Declares root's controls; isStop says which containers start a Tab stop of their own. */
    void walk(Container root, GraphBuilder b, Custom custom, Predicate<Container> isStop) {
        Map<String, JLabel> named = new HashMap<String, JLabel>();
        collectNamedLabels(root, named);
        walk(root, b, custom, isStop, named, new ArrayList<Component>());
    }

    private void walk(Container c, GraphBuilder b, Custom custom, Predicate<Container> isStop,
            Map<String, JLabel> named, List<Component> consumed) {
        Component[] children = c.getComponents();
        for (int i = 0; i < children.length; i++) {
            Component child = children[i];
            if (!child.isShowing() || consumed.contains(child)) {
                continue;
            }
            if (custom != null && custom.build(child, b)) {
                continue;
            }
            if (child instanceof JScrollBar) {
                continue;
            }
            if (child instanceof JSpinner) {
                spinner(b, (JSpinner) child, labelFor(child, children, i, named, consumed));
                continue;
            }
            if (child instanceof JComboBox) {
                combo(b, (JComboBox<?>) child, labelFor(child, children, i, named, consumed));
                continue;
            }
            if (child instanceof JTextComponent) {
                JTextComponent t = (JTextComponent) child;
                if (t.isEditable()) {
                    field(b, t, labelFor(child, children, i, named, consumed));
                } else if (!t.getText().trim().isEmpty()) {
                    text(b, child, () -> HtmlLines.flat(t.getText()));
                }
                continue;
            }
            if (child instanceof AbstractButton) {
                button(b, (AbstractButton) child);
                continue;
            }
            if (child instanceof JLabel) {
                JLabel l = (JLabel) child;
                if (isFieldLabel(l, children, i, named)) {
                    continue; // read as the name of the control it labels
                }
                if (l.getText() != null && !HtmlLines.flat(l.getText()).isEmpty()) {
                    text(b, l, () -> HtmlLines.flat(l.getText()));
                }
                continue;
            }
            if (child instanceof JList) {
                continue; // a combo box's popup list
            }
            if (child instanceof Container) {
                Container sub = (Container) child;
                String title = title(sub);
                boolean stop = isStop != null && isStop.test(sub);
                if (stop) {
                    b.beginStop(sub);
                }
                if (title != null) {
                    b.pushContext(title);
                }
                walk(sub, b, custom, isStop, named, consumed);
                if (title != null) {
                    b.popContext();
                }
            }
        }
    }

    // ---- labels ----

    private static void collectNamedLabels(Container c, Map<String, JLabel> out) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel && child.getName() != null) {
                out.put(child.getName(), (JLabel) child);
            } else if (child instanceof Container) {
                collectNamedLabels((Container) child, out);
            }
        }
    }

    private static boolean labels(Component c) {
        return c instanceof JSpinner || c instanceof JComboBox
                || (c instanceof JTextComponent && ((JTextComponent) c).isEditable());
    }

    // A label naming the control after it (the game's label-then-field rows), or one sharing a spinner's name.
    private static boolean isFieldLabel(JLabel l, Component[] siblings, int i, Map<String, JLabel> named) {
        if (l.getLabelFor() != null) {
            return true;
        }
        if (l.getName() != null) {
            for (Component s : siblings) {
                if (s != l && labels(s) && l.getName().equals(s.getName())) {
                    return true;
                }
            }
        }
        return i + 1 < siblings.length && labels(siblings[i + 1]) && siblings[i + 1].getName() == null
                && !(siblings[i + 1] instanceof JComboBox);
    }

    private static Supplier<String> labelFor(Component c, Component[] siblings, int i, Map<String, JLabel> named,
            List<Component> consumed) {
        JLabel label = null;
        if (c.getName() != null) {
            label = named.get(c.getName());
        }
        if (label == null && i > 0 && siblings[i - 1] instanceof JLabel && c.getName() == null) {
            label = (JLabel) siblings[i - 1];
        }
        Object labelled = c instanceof JComponent ? ((JComponent) c).getClientProperty("labeledBy") : null;
        if (label == null && labelled instanceof JLabel) {
            label = (JLabel) labelled;
        }
        // The game's label-and-field pair (RFieldAndLabel keeps its label as rotPLabel).
        Object own = c instanceof rotp.ui.components.RotPTextFields.RFieldAndLabel
                ? rotpa.module.game.Reflect.get(c, "rotPLabel") : null;
        if (label == null && own instanceof JLabel) {
            label = (JLabel) own;
            consumed.add(label);
        }
        final JLabel l = label;
        return () -> {
            if (l != null && l.getText() != null && !HtmlLines.flat(l.getText()).isEmpty()) {
                return stripColon(HtmlLines.flat(l.getText()));
            }
            String tip = c instanceof JComponent ? ((JComponent) c).getToolTipText() : null;
            return tip == null ? "" : HtmlLines.flat(tip);
        };
    }

    private static String stripColon(String s) {
        String t = s.trim();
        while (t.endsWith(":")) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    /** A titled border's title (a section's name), or null. */
    static String title(Component c) {
        if (!(c instanceof JComponent)) {
            return null;
        }
        Border border = ((JComponent) c).getBorder();
        while (border instanceof CompoundBorder) {
            Border outer = ((CompoundBorder) border).getOutsideBorder();
            border = outer instanceof TitledBorder ? outer : ((CompoundBorder) border).getInsideBorder();
        }
        if (border instanceof TitledBorder) {
            String t = ((TitledBorder) border).getTitle();
            t = t == null ? "" : HtmlLines.flat(t);
            return t.isEmpty() ? null : stripColon(t);
        }
        return null;
    }

    // ---- nodes ----

    static ControlId id(Component c) {
        return ControlId.forObject(c);
    }

    static NodeVtable base(rotpa.core.graph.ControlType type, Supplier<String> label) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = type;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        vt.searchText = label;
        return vt;
    }

    /** The control's tooltip, line by line: its review-buffer text. */
    static Supplier<List<String>> tooltip(Component c) {
        return () -> {
            String tip = c instanceof JComponent ? ((JComponent) c).getToolTipText() : null;
            return tip == null ? Collections.<String>emptyList() : HtmlLines.lines(tip);
        };
    }

    void common(NodeVtable vt, Component c) {
        vt.hotspot = GameControls.spot(c);
        if (vt.details == null) {
            vt.details = tooltip(c);
        }
        Runnable more = vt.onFocus;
        vt.onFocus = () -> {
            hover(c);
            if (more != null) {
                more.run();
            }
        };
    }

    /** The mouse entering c (and leaving the control before): the game's own hover for it. */
    void hover(Component c) {
        if (hovered == c) {
            return;
        }
        Component prev = hovered;
        hovered = c;
        try {
            if (prev != null && prev.isShowing()) {
                prev.dispatchEvent(new MouseEvent(prev, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1,
                        0, false));
            }
            if (c != null && c.isShowing()) {
                c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0,
                        c.getWidth() / 2, c.getHeight() / 2, 0, false));
            }
        } catch (RuntimeException e) {
            ModLog.error("hover mirror on " + c + " failed", e);
        }
    }

    /** Forget the hover (the screen closed). */
    void forget() {
        hovered = null;
    }

    private void text(GraphBuilder b, Component c, Supplier<String> label) {
        NodeVtable vt = GameControls.text(label);
        common(vt, c);
        b.addItem(id(c), vt);
    }

    private void spinner(GraphBuilder b, JSpinner s, Supplier<String> label) {
        NodeVtable vt = base(ControlTypes.SLIDER, label);
        Supplier<String> value = () -> {
            JComponent ed = s.getEditor();
            if (ed instanceof JSpinner.DefaultEditor) {
                return ((JSpinner.DefaultEditor) ed).getTextField().getText();
            }
            return String.valueOf(s.getValue());
        };
        vt.announcements.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        vt.announcements.add(new NodeAnnouncement(() -> s.isEnabled() ? null : Loc.get("ui", "state.unavailable"),
                true, AnnouncementKinds.ENABLED));
        vt.onAdjust = (sign, large) -> {
            if (!s.isEnabled()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            for (int n = 0; n < (large ? 5 : 1); n++) {
                Object v = sign > 0 ? s.getNextValue() : s.getPreviousValue();
                if (v == null) {
                    break;
                }
                s.setValue(v); // the spinner's own model: its change listeners run
            }
            nav.speakState(value.get());
        };
        common(vt, s);
        // The spinner's arrow buttons are what Left/Right stand for.
        List<Supplier<? extends java.awt.Shape>> arrows = new ArrayList<Supplier<? extends java.awt.Shape>>();
        for (Component part : s.getComponents()) {
            if (part instanceof AbstractButton) {
                arrows.add(() -> SwingUtilities.convertRectangle(part.getParent(), part.getBounds(), s));
            }
        }
        @SuppressWarnings("unchecked")
        Supplier<? extends java.awt.Shape>[] more = arrows.toArray(new Supplier[0]);
        vt.hotspot = ((Hotspot) vt.hotspot).with(more);
        b.addItem(id(s), vt);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void combo(GraphBuilder b, JComboBox box, Supplier<String> label) {
        Supplier<String> name = () -> {
            String l = label.get();
            if (l.isEmpty() && box instanceof rotp.ui.components.RotPComponents) {
                // The game's own combo boxes name themselves by their parameter.
                rotp.ui.util.IParam<?> p = ((rotp.ui.components.RotPComponents) box).getParam();
                l = p == null ? "" : stripColon(HtmlLines.flat(p.getLabel()));
            }
            return l.isEmpty() ? Loc.get("ui", "role.dropdown") : l;
        };
        NodeVtable vt = base(ControlTypes.DROPDOWN, name);
        Supplier<String> value = () -> {
            int i = box.getSelectedIndex();
            if (i < 0) {
                return Loc.get("ui", "text.blank");
            }
            Object item = box.getItemAt(i);
            ListCellRenderer r = box.getRenderer();
            if (r != null) {
                Component rc = r.getListCellRendererComponent(new JList(), item, i, false, false);
                if (rc instanceof JLabel && ((JLabel) rc).getText() != null) {
                    return HtmlLines.flat(((JLabel) rc).getText());
                }
            }
            return item == null ? "" : HtmlLines.flat(item.toString());
        };
        vt.announcements.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        vt.onAdjust = (sign, large) -> {
            int n = box.getItemCount();
            int i = Math.max(0, Math.min(n - 1, box.getSelectedIndex() + sign));
            if (n > 0 && i != box.getSelectedIndex()) {
                box.setSelectedIndex(i); // fires the box's action listeners, as a choice in its list does
            }
            nav.speakState(value.get());
        };
        common(vt, box);
        b.addItem(id(box), vt);
    }

    private void field(GraphBuilder b, JTextComponent t, Supplier<String> label) {
        NodeVtable vt = TextEdit.node(t, new TextEdit.Spec(label, null, null, true), tooltip(t));
        vt.hotspot = GameControls.spot(t);
        b.addItem(id(t), vt);
    }

    private void button(GraphBuilder b, AbstractButton button) {
        NodeVtable vt;
        Supplier<String> label = () -> name(button);
        if (button instanceof JRadioButton) {
            vt = base(ControlTypes.RADIO, label);
            vt.announcements.add(new NodeAnnouncement(
                    () -> button.isSelected() ? Loc.get("ui", "state.selected") : null, true, AnnouncementKinds.SELECTED));
        } else if (button instanceof JCheckBox || button instanceof JToggleButton) {
            vt = base(ControlTypes.TOGGLE, label);
            vt.announcements.add(new NodeAnnouncement(() -> Loc.get("ui",
                    button.isSelected() ? "state.checked" : "state.unchecked"), true, AnnouncementKinds.VALUE));
            vt.stateText = () -> Loc.get("ui", button.isSelected() ? "state.checked" : "state.unchecked");
        } else {
            vt = base(ControlTypes.BUTTON, label);
        }
        vt.announcements.add(new NodeAnnouncement(
                () -> button.isEnabled() ? null : Loc.get("ui", "state.unavailable"), true, AnnouncementKinds.ENABLED));
        vt.onActivate = () -> press(button);
        common(vt, button);
        b.addItem(id(button), vt);
    }

    /** The name a button goes by: its text, else its tooltip, else its accessible name. */
    static String name(AbstractButton button) {
        String t = HtmlLines.flat(button.getText());
        if (!t.isEmpty() && t.codePoints().anyMatch(Character::isLetterOrDigit)) {
            return t;
        }
        String tip = button.getToolTipText();
        if (tip != null && !HtmlLines.flat(tip).isEmpty()) {
            return HtmlLines.lines(tip).get(0);
        }
        String acc = button.getAccessibleContext() == null ? null : button.getAccessibleContext().getAccessibleName();
        return acc == null || acc.isEmpty() ? t : HtmlLines.flat(acc);
    }

    /**
     * A press of the button as the mouse makes it: the game's R-buttons act on
     * the mouse's release (their own listener), plain Swing buttons on their
     * action (doClick); both are run for the game's buttons.
     */
    static void press(AbstractButton button) {
        if (!button.isEnabled()) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        if (button.getMouseListeners().length > 0 && button.getClass().getName().startsWith("rotp.")
                && !(button instanceof JToggleButton)) {
            Mouse.click(button, Mouse.center(new Rectangle(0, 0, button.getWidth(), button.getHeight())), 1,
                    0);
        } else {
            button.doClick(0);
        }
    }

    static boolean panel(Component c) {
        return c instanceof JPanel;
    }
}
