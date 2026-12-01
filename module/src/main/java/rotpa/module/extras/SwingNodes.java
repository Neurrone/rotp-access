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
 * control (the game's description line, guide popup and Swing tooltip follow
 * it), and its tooltip is read as its tooltip.
 */
public final class SwingNodes {
    /** A component a screen reads its own way: true when it declared it (its children are not walked). */
    public interface Custom {
        boolean build(Component c, GraphBuilder b);
    }

    private final GraphNavigator nav;
    private Component hovered;

    /**
     * Optional: applied to every control this declares (after its own
     * parts) with the component it stands for, for a screen whose hover shows more than the control's own
     * text (the DNA workshop's description line and guide popup).
     */
    public java.util.function.BiConsumer<NodeVtable, Component> decorate;

    /**
     * For a screen with a description line and guide popups (the DNA
     * workshop, its name editor): each control also reads what the game
     * draws for it once hovered, its description in that line (part of the
     * readout, as an option's description is) and, while the Guide is on, the
     * guide popup (its tooltip, less the description it repeats). Both are
     * read from what the game drew after focus moved the mouse onto it.
     */
    public void readDrawnHelp() {
        decorate = this::drawnHelp;
    }

    private void drawnHelp(final NodeVtable vt, final Component c) {
        vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
        vt.announcements.add(NodeAnnouncement.kinded(() -> {
            List<String> d = isHovered(c) ? rotpa.module.game.Guide.descriptionPaneLines() : new ArrayList<String>();
            String text = String.join(" ", d);
            // A control named by its tip (an icon button) does not say it twice.
            String name = vt.searchText == null ? null : vt.searchText.get();
            return text.isEmpty() || text.equals(name) ? null : text;
        }, AnnouncementKinds.TOOLTIP));
        vt.tooltip = () -> {
            if (!isHovered(c)) {
                return new ArrayList<String>();
            }
            List<String> lines = rotpa.module.game.Guide.popupLines();
            lines.removeAll(rotpa.module.game.Guide.descriptionPaneLines());
            return lines;
        };
        if (vt.details == null) {
            vt.details = Collections::emptyList;
        }
    }

    /** Whether c is the control the mouse is over (the last hovered). */
    public boolean isHovered(Component c) {
        return hovered == c;
    }

    public SwingNodes(GraphNavigator nav) {
        this.nav = nav;
    }

    /** Declares root's controls in the order the game adds them; isStop says which containers start a Tab stop. */
    public void walk(Container root, GraphBuilder b, Custom custom, Predicate<Container> isStop) {
        walk(root, b, custom, isStop, false);
    }

    /**
     * byPosition: in reading order instead (rows top to bottom, left to right
     * within a row), for a window whose layout adds its parts in no reading
     * order (the governor's GroupLayout).
     */
    public void walk(Container root, GraphBuilder b, Custom custom, Predicate<Container> isStop, boolean byPosition) {
        Map<String, JLabel> named = new HashMap<String, JLabel>();
        collectNamedLabels(root, named);
        walk(root, b, custom, isStop, named, byPosition);
    }

    private void walk(Container c, GraphBuilder b, Custom custom, Predicate<Container> isStop,
            Map<String, JLabel> named, boolean byPosition) {
        List<Component> children = new ArrayList<Component>(java.util.Arrays.asList(c.getComponents()));
        if (byPosition) {
            sortReading(children);
        }
        Map<Component, JLabel> pairs = new java.util.IdentityHashMap<Component, JLabel>();
        java.util.Set<Component> paired = java.util.Collections.newSetFromMap(
                new java.util.IdentityHashMap<Component, Boolean>());
        pair(children, named, pairs, paired);
        for (Component child : children) {
            if (!child.isShowing() || paired.contains(child)) {
                continue; // a label is read as the name of the control it labels
            }
            if (custom != null && custom.build(child, b)) {
                continue;
            }
            if (child instanceof JScrollBar) {
                continue;
            }
            if (child instanceof JSpinner) {
                spinner(b, (JSpinner) child, labelText(child, pairs.get(child)));
                continue;
            }
            if (child instanceof JComboBox) {
                combo(b, (JComboBox<?>) child, labelText(child, pairs.get(child)));
                continue;
            }
            if (child instanceof JTextComponent) {
                JTextComponent t = (JTextComponent) child;
                if (t.isEditable()) {
                    field(b, t, labelText(child, pairs.get(child)));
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
                if (l.getLabelFor() == null && l.getText() != null && !HtmlLines.flat(l.getText()).isEmpty()) {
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
                walk(sub, b, custom, isStop, named, byPosition);
                if (title != null) {
                    b.popContext();
                }
            }
        }
    }

    // Rows top to bottom (parts overlapping by half their height share a row), left to right in a row.
    private static void sortReading(List<Component> list) {
        list.sort((a, b) -> {
            Rectangle ra = a.getBounds();
            Rectangle rb = b.getBounds();
            int overlap = Math.min(ra.y + ra.height, rb.y + rb.height) - Math.max(ra.y, rb.y);
            int least = Math.min(ra.height, rb.height);
            if (least > 0 && overlap * 2 >= least) {
                return Integer.compare(ra.x, rb.x);
            }
            return Integer.compare(ra.y, rb.y);
        });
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

    /**
     * Which label names each field, spinner or combo box: the label the game
     * gives the same name, its own label (the game's label-and-field pairs), a
     * label set to label it, else the label beside it on its row (nearest
     * first), else the label added just before it.
     */
    private static void pair(List<Component> children, Map<String, JLabel> named, Map<Component, JLabel> pairs,
            java.util.Set<Component> paired) {
        for (int i = 0; i < children.size(); i++) {
            Component c = children.get(i);
            if (!labels(c)) {
                continue;
            }
            JLabel label = c.getName() == null ? null : named.get(c.getName());
            if (label == null && c instanceof rotp.ui.components.RotPTextFields.RFieldAndLabel) {
                Object own = rotpa.module.game.Reflect.get(c, "rotPLabel");
                label = own instanceof JLabel ? (JLabel) own : null;
            }
            Object labelled = c instanceof JComponent ? ((JComponent) c).getClientProperty("labeledBy") : null;
            if (label == null && labelled instanceof JLabel) {
                label = (JLabel) labelled;
            }
            if (label == null) {
                label = besideOnRow(c, children, paired);
            }
            if (label == null && i > 0 && children.get(i - 1) instanceof JLabel
                    && !paired.contains(children.get(i - 1))) {
                label = (JLabel) children.get(i - 1);
            }
            if (label != null) {
                pairs.put(c, label);
                paired.add(label);
            }
        }
    }

    private static JLabel besideOnRow(Component c, List<Component> children, java.util.Set<Component> paired) {
        Rectangle rc = c.getBounds();
        if (rc.height <= 0) {
            return null;
        }
        int cy = rc.y + rc.height / 2;
        JLabel best = null;
        int bestGap = Integer.MAX_VALUE;
        for (Component o : children) {
            if (!(o instanceof JLabel) || paired.contains(o) || !o.isShowing()) {
                continue;
            }
            Rectangle r = o.getBounds();
            int oy = r.y + r.height / 2;
            if (Math.abs(oy - cy) > Math.max(rc.height, r.height) / 2) {
                continue;
            }
            int gap = r.x >= rc.x + rc.width ? r.x - (rc.x + rc.width) : rc.x - (r.x + r.width);
            if (gap >= 0 && gap < bestGap) {
                bestGap = gap;
                best = (JLabel) o;
            }
        }
        return best;
    }

    private static Supplier<String> labelText(Component c, JLabel l) {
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

    public static ControlId id(Component c) {
        return ControlId.forObject(c);
    }

    public static NodeVtable base(rotpa.core.graph.ControlType type, Supplier<String> label) {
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

    public void common(NodeVtable vt, Component c) {
        if (decorate != null) {
            decorate.accept(vt, c);
        }
        vt.hotspot = GameControls.spot(c);
        if (vt.tooltip == null) {
            // The Swing tooltip the game shows on hover is the control's tooltip
            // (owner ruling: read after the readout), unless it is the name it went by.
            final Supplier<List<String>> tip = tooltip(c);
            final Supplier<String> name = vt.searchText;
            vt.tooltip = () -> {
                List<String> t = tip.get();
                String n = name == null ? null : name.get();
                return n != null && t.size() == 1 && t.get(0).trim().equals(n.trim())
                        ? Collections.<String>emptyList() : t;
            };
        }
        Runnable more = vt.onFocus;
        vt.onFocus = () -> {
            hover(c);
            if (more != null) {
                more.run();
            }
        };
    }

    private static Runnable chain(Runnable first, Runnable then) {
        return () -> {
            first.run();
            if (then != null) {
                then.run();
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
    public void forget() {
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
        // Home/End: the number model's own minimum / maximum.
        if (s.getModel() instanceof javax.swing.SpinnerNumberModel) {
            final javax.swing.SpinnerNumberModel m = (javax.swing.SpinnerNumberModel) s.getModel();
            vt.onExtreme = sign -> {
                Object end = sign < 0 ? m.getMinimum() : m.getMaximum();
                if (!s.isEnabled() || end == null) {
                    Speech.say(Loc.get("ui", "state.unavailable"));
                    return;
                }
                s.setValue(end); // the spinner's own model: its change listeners run
                nav.speakState(value.get());
            };
        }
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

    /**
     * A combo box as a dropdown (owner, 2026-12-01: dropdowns work the same
     * everywhere): Enter opens its list on the current choice, Enter on a
     * choice picks it and closes the list, Escape closes it unchanged (the
     * screen's closePopup), Left and Right do nothing. label null: the box has
     * no name of its own and is said by its choice.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void combo(GraphBuilder b, JComboBox box, Supplier<String> label) {
        if (label == null) {
            NodeVtable vt = base(ControlTypes.DROPDOWN, () -> itemText(box, box.getSelectedIndex()));
            comboKeys(vt, box);
            common(vt, box);
            b.addItem(id(box), vt);
            if (box.isPopupVisible()) {
                choices(b, box, () -> itemText(box, box.getSelectedIndex()));
            }
            return;
        }
        Supplier<String> name = () -> {
            String l = label.get();
            if (l.isEmpty() && box instanceof rotp.ui.components.RotPComponents) {
                // The game's own combo boxes name themselves by their parameter.
                rotp.ui.util.IParam<?> p = ((rotp.ui.components.RotPComponents) box).getParam();
                l = p == null ? "" : stripColon(HtmlLines.flat(p.getLabel()));
            }
            return l.isEmpty() ? Loc.get("ui", "role.dropdown") : l;
        };
        // RComboBox itself paints a fixed text over its value (RComboBox.paintComponent:
        // "Load GMO File", not translated by the game); its subclasses paint their value.
        final boolean fixedText = box.getClass() == rotp.ui.components.RComboBox.class;
        final Supplier<String> heading = fixedText ? () -> RCOMBO_TEXT : name;
        NodeVtable vt = base(ControlTypes.DROPDOWN, heading);
        Supplier<String> value = () -> itemText(box, box.getSelectedIndex());
        if (!fixedText) {
            vt.announcements.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        }
        comboKeys(vt, box);
        common(vt, box);
        b.addItem(id(box), vt);
        if (box.isPopupVisible()) {
            choices(b, box, heading);
        }
    }

    // A click opens (or closes) the list, as the mouse's does (BasicComboBoxUI); the
    // choices are then declared after the box until it closes.
    @SuppressWarnings("rawtypes")
    private void comboKeys(NodeVtable vt, JComboBox box) {
        vt.onActivate = () -> {
            if (!box.isEnabled()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            boolean open = !box.isPopupVisible();
            box.setPopupVisible(open);
            if (open && box.getSelectedIndex() >= 0) {
                nav.focusNode(choiceId(box, box.getSelectedIndex()), true);
            }
        };
        vt.onAdjust = rotpa.module.game.Dropdown.NO_ARROWS;
    }

    // What RComboBox paints on a closed box.
    private static final String RCOMBO_TEXT = "Load GMO File";

    // A list item as its renderer draws it.
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String itemText(JComboBox box, int i) {
        if (i < 0 || i >= box.getItemCount()) {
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
    }

    private static ControlId choiceId(JComboBox<?> box, int i) {
        return ControlId.structural(rotpa.core.graph.CompositeKey.of("combo-choice", System.identityHashCode(box), i));
    }

    // The open list's items: focus is the mouse over one (the list highlights it and the
    // game's renderer shows its tip), Enter picks it and closes the list as a click there does.
    @SuppressWarnings("rawtypes")
    private void choices(GraphBuilder b, final JComboBox box, Supplier<String> heading) {
        @SuppressWarnings("unchecked")
        final JList<Object> list = popupList(box);
        b.pushContext(box, heading);
        for (int i = 0; i < box.getItemCount(); i++) {
            final int index = i;
            NodeVtable vt = base(ControlTypes.RADIO, () -> itemText(box, index));
            vt.announcements.add(new NodeAnnouncement(() -> box.getSelectedIndex() == index
                    ? Loc.get("ui", "state.selected") : null, true, AnnouncementKinds.SELECTED));
            vt.onFocus = () -> {
                if (list != null && list.isShowing()) {
                    list.setSelectedIndex(index);
                    list.ensureIndexIsVisible(index);
                    // The renderer's pass over the highlighted row, which the
                    // list's repaint makes: the game shows the row's tip then.
                    list.getCellRenderer().getListCellRendererComponent(list, box.getItemAt(index), index, true,
                            false);
                }
            };
            if (decorate != null) {
                // The tip the game's description line shows for the highlighted row.
                vt.announcements.add(NodeAnnouncement.kinded(() -> {
                    if (list == null || list.getSelectedIndex() != index) {
                        return null;
                    }
                    List<String> d = rotpa.module.game.Guide.descriptionPaneLines();
                    return d.isEmpty() ? null : String.join(" ", d);
                }, AnnouncementKinds.TOOLTIP));
            }
            vt.onAdjust = rotpa.module.game.Dropdown.NO_ARROWS;
            vt.onActivate = () -> {
                box.setSelectedIndex(index); // fires the box's action listeners, as a click in its list does
                box.setPopupVisible(false);
                nav.focusNode(id(box), false);
                nav.speakState(itemText(box, index));
            };
            if (list != null) {
                vt.hotspot = new Hotspot(list, () -> list.getCellBounds(index, index));
            }
            b.addItem(choiceId(box, i), vt);
        }
        b.popContext();
    }

    // The list inside a combo box's popup (BasicComboPopup), or null.
    @SuppressWarnings("rawtypes")
    private static JList popupList(JComboBox box) {
        Object popup = box.getUI().getAccessibleChild(box, 0);
        return popup instanceof javax.swing.plaf.basic.ComboPopup
                ? ((javax.swing.plaf.basic.ComboPopup) popup).getList() : null;
    }

    /** Closes the first open combo-box list under root; true when one was open (Escape closes it). */
    public static boolean closePopup(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JComboBox && ((JComboBox<?>) c).isPopupVisible()) {
                ((JComboBox<?>) c).setPopupVisible(false);
                return true;
            }
            if (c instanceof Container && closePopup((Container) c)) {
                return true;
            }
        }
        return false;
    }

    private void field(GraphBuilder b, JTextComponent t, Supplier<String> label) {
        NodeVtable vt = TextEdit.node(t, new TextEdit.Spec(label, null, null, true),
                decorate == null ? tooltip(t) : null);
        if (decorate != null) {
            decorate.accept(vt, t);
            vt.onFocus = chain(() -> hover(t), vt.onFocus);
        }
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
    public static String name(AbstractButton button) {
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
    public static void press(AbstractButton button) {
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
