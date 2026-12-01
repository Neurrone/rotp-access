package rotpa.module.screens;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.accessibility.AccessibleContext;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.text.HtmlLines;
import rotpa.core.text.TextField;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;

/**
 * The game's separate modal windows: the list dialog (ListDialogUI, a long
 * option list), the text dialog (StringDialogUI), JOptionPane boxes (a text
 * option's input, notices) and file choosers. They are real Swing windows,
 * so they are read from their own components: labels as text, text fields
 * as fields (typing goes to the real field, which has the keyboard focus),
 * lists and tables one item per row, combo boxes as dropdowns, buttons and
 * check boxes as themselves. The title and the message are the screen's name.
 *
 * <p>Focus follows the real one both ways: moving onto a control focuses
 * it, and a list's selection follows focus as the list's own arrow keys would
 * (the game's list dialog previews each choice live, as for the mouse). Enter
 * on a list row is the double click the game reads as "choose"; on a field
 * it is the window's default button. Escape presses the window's Cancel (or
 * closes it as its close box would).</p>
 *
 * <p>The dialogs run a nested event loop on the EDT; the host's pump is a
 * Swing timer, whose events that loop dispatches, so the mod keeps ticking
 * inside them.</p>
 */
public final class DialogScreen extends AccessScreen implements WindowScreen {
    private final GraphNavigator nav;
    private final rotpa.module.extras.SwingNodes swing;
    private Component swingFocus;

    public DialogScreen(GraphNavigator nav) {
        this.nav = nav;
        this.swing = new rotpa.module.extras.SwingNodes(nav);
    }

    @Override
    public String key() {
        return "dialog";
    }

    @Override
    public int layer() {
        return 100; // modal: above every screen of the main window
    }

    // Not exclusive: a key the mod does not claim goes to the dialog's own
    // focused component (its list's type-ahead, a check box's Space), as the
    // window beneath is blocked by the dialog anyway.

    @Override
    public boolean claims(Window w) {
        return w != null && w == dialog();
    }

    /** The game's modal dialog on top: a showing modal dialog owned by the game's frame (or another of its dialogs). */
    public static Dialog dialog() {
        Window frame = rotp.Rotp.getFrame();
        Dialog found = null;
        for (Window w : Window.getWindows()) {
            if (!(w instanceof Dialog) || !w.isShowing() || !((Dialog) w).isModal()) {
                continue;
            }
            // Owned by the game's frame, or by Swing's hidden shared frame (a
            // JOptionPane given no parent); any other window is not the game's.
            Window owner = w.getOwner();
            Window root = owner;
            while (owner != null && owner != frame) {
                root = owner;
                owner = owner.getOwner();
            }
            if (frame != null && owner != frame && (root == null || root.isShowing())) {
                continue;
            }
            if (w.isFocused()) {
                return (Dialog) w;
            }
            found = (Dialog) w; // the most recently created one
        }
        return found;
    }

    @Override
    public boolean isActive() {
        Dialog d = dialog();
        if (d == null) {
            swingFocus = null;
            return false;
        }
        // The real focus moved without us (a field's Tab, the dialog's own
        // logic): focus follows it.
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner != null && owner != swingFocus && SwingUtilities.getWindowAncestor(owner) == d) {
            swingFocus = owner;
            ControlId id = idFor(owner);
            if (id != null && !id.equals(nav.focusedId())) {
                nav.focusNode(id, true);
            }
        }
        return true;
    }

    @Override
    public Object occasion() {
        return dialog();
    }

    @Override
    public String screenName() {
        Dialog d = dialog();
        if (d == null) {
            return null;
        }
        List<String> parts = new ArrayList<String>();
        String title = d.getTitle() == null ? "" : d.getTitle().trim();
        while (title.endsWith(":")) {
            title = title.substring(0, title.length() - 1).trim(); // the list dialog's title is the option's label
        }
        if (!title.isEmpty()) {
            parts.add(title);
        }
        for (JLabel l : messages(d)) {
            parts.add(HtmlLines.flat(l.getText()));
        }
        return String.join(". ", parts);
    }

    @Override
    public boolean onCancel() {
        Dialog d = dialog();
        if (d == null) {
            return false;
        }
        if (rotpa.module.extras.SwingNodes.closePopup(d)) {
            return true; // an open list closes unchanged
        }
        AbstractButton cancel = cancelButton(d);
        SwingUtilities.invokeLater(() -> {
            if (cancel != null) {
                cancel.doClick();
            } else {
                d.dispatchEvent(new WindowEvent(d, WindowEvent.WINDOW_CLOSING));
            }
        });
        return true;
    }

    // ---- the walk ----

    private static final class Walk {
        final List<Component> content = new ArrayList<Component>();
        final List<Component> lists = new ArrayList<Component>();
        final List<AbstractButton> buttons = new ArrayList<AbstractButton>();
    }

    private static void walk(Container c, Walk w) {
        for (Component child : c.getComponents()) {
            if (!child.isShowing()) {
                continue;
            }
            if (child instanceof JList || child instanceof JTable) {
                w.lists.add(child);
            } else if (child instanceof JComboBox) {
                w.content.add(child);
            } else if (child instanceof JScrollBar) {
                continue;
            } else if (child instanceof JCheckBox || child instanceof JRadioButton) {
                w.content.add(child);
            } else if (child instanceof AbstractButton) {
                w.buttons.add((AbstractButton) child);
            } else if (child instanceof JTextComponent) {
                JTextComponent t = (JTextComponent) child;
                if (t.isEditable() || !t.getText().trim().isEmpty()) {
                    w.content.add(child);
                }
            } else if (child instanceof JLabel) {
                JLabel l = (JLabel) child;
                // A label for a field names the field (nameOf); one heading a
                // list (ListDialogUI's description of the option) is read as text.
                boolean namesField = l.getLabelFor() instanceof JTextComponent
                        || l.getLabelFor() instanceof JComboBox || l.getLabelFor() instanceof AbstractButton;
                if (!namesField && l.getText() != null && !HtmlLines.flat(l.getText()).isEmpty()) {
                    w.content.add(child);
                }
            } else if (child instanceof Container) {
                walk((Container) child, w);
            }
        }
    }

    // The message labels (not labelling a field): said with the title.
    private static List<JLabel> messages(Dialog d) {
        Walk w = new Walk();
        walk(contentOf(d), w);
        List<JLabel> out = new ArrayList<JLabel>();
        for (Component c : w.content) {
            if (c instanceof JLabel) {
                out.add((JLabel) c);
            }
        }
        return out;
    }

    private static Container contentOf(Dialog d) {
        return d instanceof JDialog ? ((JDialog) d).getContentPane() : d;
    }

    @Override
    public void build(GraphBuilder b) {
        Dialog d = dialog();
        if (d == null) {
            return;
        }
        Walk w = new Walk();
        walk(contentOf(d), w);
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        ControlId start = owner != null && SwingUtilities.getWindowAncestor(owner) == d ? idFor(owner) : null;
        if (start == null) {
            // No real focus yet (the window is opening, or in the background):
            // where the dialog will put it, its field, list or default button.
            start = startFallback(w, d);
        }
        if (start != null) {
            b.setStart(start);
        }

        b.beginStop("content");
        String prompt = null;
        for (Component c : w.content) {
            if (c instanceof JLabel) {
                b.addItem(ControlId.forObject(c), label((JLabel) c));
                prompt = HtmlLines.flat(((JLabel) c).getText());
            } else if (c instanceof JTextComponent) {
                b.addItem(ControlId.forObject(c), text((JTextComponent) c, d, prompt));
                if (!((JTextComponent) c).isEditable()) {
                    // A read-only text above a field is its request (StringDialogUI.requestText:
                    // the leader rename dialog's "Enter the new ... Name:"): it names the field.
                    prompt = HtmlLines.flat(((JTextComponent) c).getText());
                }
            } else if (c instanceof JComboBox) {
                swing.combo(b, (JComboBox<?>) c, () -> nameOf(c)); // a dropdown, as everywhere
            } else if (c instanceof AbstractButton) {
                b.addItem(ControlId.forObject(c), button((AbstractButton) c));
            }
        }
        int n = 0;
        for (Component c : w.lists) {
            b.beginStop("list " + n++);
            if (c instanceof JList) {
                list(b, (JList<?>) c, listParam(d));
            } else {
                table(b, (JTable) c);
            }
        }
        b.beginStop("buttons");
        for (AbstractButton button : w.buttons) {
            b.addItem(ControlId.forObject(button), button(button));
        }
    }

    // The option a game list dialog sets (ListDialogUI.param), whose guide describes each value; else null.
    private static rotp.ui.util.IParam<?> listParam(Dialog d) {
        if (!"rotp.ui.util.ListDialogUI".equals(d.getClass().getName())) {
            return null;
        }
        return rotpa.module.game.Reflect.get(d, "param");
    }

    private static ControlId startFallback(Walk w, Dialog d) {
        for (Component c : w.content) {
            if (c instanceof JTextComponent && ((JTextComponent) c).isEditable()) {
                return idFor(c);
            }
        }
        for (Component c : w.lists) {
            ControlId id = idFor(c);
            if (id != null) {
                return id;
            }
        }
        JButton def = d instanceof JDialog ? ((JDialog) d).getRootPane().getDefaultButton() : null;
        return def != null && def.isShowing() ? idFor(def) : null;
    }

    private static ControlId idFor(Component c) {
        if (c instanceof JList) {
            int i = Math.max(0, ((JList<?>) c).getSelectedIndex());
            return ((JList<?>) c).getModel().getSize() == 0 ? null : rowId(c, i);
        }
        if (c instanceof JTable) {
            int i = Math.max(0, ((JTable) c).getSelectedRow());
            return ((JTable) c).getRowCount() == 0 ? null : rowId(c, i);
        }
        return ControlId.forObject(c);
    }

    private static ControlId rowId(Component list, int i) {
        return ControlId.referenced(list, CompositeKey.of(list, i));
    }

    // ---- controls ----

    private static NodeVtable node(rotpa.core.graph.ControlType type, Supplier<String> label) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = type;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        vt.searchText = label;
        return vt;
    }

    // The whole of a component, where it is in its window.
    private static Hotspot whole(Component c) {
        return new Hotspot(c, () -> new Rectangle(0, 0, c.getWidth(), c.getHeight()));
    }

    private static NodeVtable label(JLabel l) {
        NodeVtable vt = node(ControlTypes.TEXT, () -> HtmlLines.flat(l.getText()));
        vt.hotspot = whole(l);
        vt.details = () -> HtmlLines.lines(l.getText());
        return vt;
    }

    // The name a control goes by: its text, its label, its tooltip, its accessible name.
    private static String nameOf(Component c) {
        // The game's list dialog labels its Guide toggle "?" (ListDialogUI, action "Guide").
        if (c instanceof AbstractButton && "Guide".equals(((AbstractButton) c).getActionCommand())
                && "?".equals(((AbstractButton) c).getText())) {
            return GameText.t("SETTINGS_GUIDE");
        }
        if (c instanceof AbstractButton) {
            String t = HtmlLines.flat(((AbstractButton) c).getText());
            if (!t.isEmpty()) {
                return t;
            }
        }
        Object labelledBy = c instanceof javax.swing.JComponent
                ? ((javax.swing.JComponent) c).getClientProperty("labeledBy") : null;
        if (labelledBy instanceof JLabel) {
            String t = HtmlLines.flat(((JLabel) labelledBy).getText());
            if (!t.isEmpty()) {
                return t;
            }
        }
        if (c instanceof javax.swing.JComponent) {
            String tip = ((javax.swing.JComponent) c).getToolTipText();
            if (tip != null && !tip.trim().isEmpty()) {
                return HtmlLines.flat(tip);
            }
        }
        AccessibleContext ac = c.getAccessibleContext();
        String name = ac == null ? null : ac.getAccessibleName();
        return name == null ? "" : HtmlLines.flat(name);
    }

    private NodeVtable button(AbstractButton button) {
        // A radio button is one choice of a group, "selected" when it is the
        // group's (as extras/SwingNodes reads them); a check box or other
        // toggle button is a toggle, checked or unchecked.
        boolean radio = button instanceof javax.swing.JRadioButton;
        boolean toggle = !radio && button instanceof JToggleButton;
        NodeVtable vt = node(radio ? ControlTypes.RADIO : toggle ? ControlTypes.TOGGLE : ControlTypes.BUTTON,
                () -> nameOf(button));
        if (radio) {
            vt.announcements.add(new NodeAnnouncement(() -> button.isSelected() ? Loc.get("ui", "state.selected")
                    : null, true, AnnouncementKinds.SELECTED));
        }
        if (toggle) {
            vt.announcements.add(new NodeAnnouncement(() -> Loc.get("ui",
                    button.isSelected() ? "state.checked" : "state.unchecked"), true, AnnouncementKinds.VALUE));
        }
        vt.announcements.add(new NodeAnnouncement(
                () -> button.isEnabled() ? null : Loc.get("ui", "state.unavailable"), true, AnnouncementKinds.ENABLED));
        if (button instanceof JButton && ((JButton) button).isDefaultButton()) {
            vt.announcements.add(NodeAnnouncement.kinded(() -> Loc.get("ui", "dialog.default"),
                    AnnouncementKinds.STATE));
        }
        vt.onFocus = () -> focusReal(button);
        vt.hotspot = whole(button);
        vt.onActivate = () -> {
            if (!button.isEnabled()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            SwingUtilities.invokeLater(button::doClick);
        };
        return vt;
    }

    // prompt: the message just above the field, its name when nothing labels it (an input box's question).
    private NodeVtable text(JTextComponent t, Dialog d, String prompt) {
        boolean editable = t.isEditable();
        NodeVtable vt = node(editable ? ControlTypes.TEXT_FIELD : ControlTypes.TEXT, () -> {
            if (!editable) {
                return HtmlLines.flat(t.getText());
            }
            String name = nameOf(t);
            if (name.isEmpty()) {
                name = prompt != null && !prompt.isEmpty() ? prompt : Loc.get("ui", "dialog.field");
            }
            return name;
        });
        vt.hotspot = whole(t);
        if (!editable) {
            vt.details = () -> HtmlLines.lines(t.getText());
            return vt;
        }
        vt.announcements.add(new NodeAnnouncement(() -> {
            String s = t.getText();
            return s == null || s.isEmpty() ? Loc.get("ui", "text.blank") : s;
        }, false, AnnouncementKinds.VALUE));
        vt.textField = new TextField() {
            @Override
            public String text() {
                return t.getText();
            }

            @Override
            public int caret() {
                return t.getCaretPosition();
            }

            @Override
            public int anchor() {
                int dot = t.getCaret().getDot();
                int mark = t.getCaret().getMark();
                return dot == mark ? -1 : mark;
            }
        };
        // What the field's other keys do: Enter is the dialog's default button
        // (the field's own Enter, or the activation below), Escape its cancel.
        final Supplier<List<String>> hints = () -> {
            JButton def = d instanceof JDialog ? ((JDialog) d).getRootPane().getDefaultButton() : null;
            AbstractButton cancel = cancelButton(d);
            rotpa.module.game.Hints h = rotpa.module.game.Hints.of();
            if (def != null) {
                h.add("hint.enter", nameOf(def));
            }
            h.add("hint.escape", cancel != null ? nameOf(cancel) : Loc.get("ui", "dialog.close_hint"));
            return h.lines();
        };
        vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()),
                rotpa.module.game.Hints.KIND));
        vt.details = hints;
        vt.onFocus = () -> focusReal(t);
        // Reached only while the field lacks the real focus (else it takes Enter itself).
        vt.onActivate = () -> {
            JButton def = d instanceof JDialog ? ((JDialog) d).getRootPane().getDefaultButton() : null;
            if (def != null && def.isEnabled()) {
                SwingUtilities.invokeLater(def::doClick);
            } else {
                focusReal(t);
            }
        };
        return vt;
    }


    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String itemText(JComboBox box, int i) {
        if (i < 0 || i >= box.getItemCount()) {
            return "";
        }
        Object item = box.getItemAt(i);
        ListCellRenderer r = box.getRenderer();
        if (r != null) {
            Component c = r.getListCellRendererComponent(new JList(), item, i, false, false);
            if (c instanceof JLabel && ((JLabel) c).getText() != null) {
                return HtmlLines.flat(((JLabel) c).getText());
            }
        }
        return item == null ? "" : item.toString();
    }

    // The list whose row focus was last on (a new list is a new landing).
    private Object rowsOf;

    private void list(GraphBuilder b, JList<?> list, rotp.ui.util.IParam<?> guide) {
        int n = list.getModel().getSize();
        for (int i = 0; i < n; i++) {
            final int index = i;
            NodeVtable vt = node(ControlTypes.RADIO, () -> rowText(list, index));
            vt.selected = () -> list.isSelectedIndex(index);
            vt.hotspot = new Hotspot(list, () -> index < list.getModel().getSize()
                    ? list.getCellBounds(index, index) : null);
            if (guide != null) {
                // The guide the game shows for the row picked (ListDialogUI.showHelp),
                // while the dialog's Guide is on (BaseModPanel.dialGuide).
                vt.tooltip = () -> rotpa.module.game.Guide.dialogOn() && list.isSelectedIndex(index)
                        ? HtmlLines.lines(guide.getGuide(index)) : new ArrayList<String>();
            }
            // Selection follows focus, as the list's own arrows do; but landing in
            // a list the game opened with nothing selected (its value is none of the
            // rows) selects nothing: a selection previews it in the game.
            vt.onFocus = () -> {
                boolean within = rowsOf == list;
                rowsOf = list;
                if (!within && list.getSelectedIndex() < 0) {
                    list.ensureIndexIsVisible(index);
                    focusReal(list);
                    return;
                }
                if (index < list.getModel().getSize() && !list.isSelectedIndex(index)) {
                    list.setSelectedIndex(index);
                }
                list.ensureIndexIsVisible(index);
                focusReal(list);
            };
            vt.onActivate = () -> doubleClick(list, list.getCellBounds(index, index));
            b.addItem(rowId(list, i), vt);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String rowText(JList list, int i) {
        if (i >= list.getModel().getSize()) {
            return "";
        }
        Object value = list.getModel().getElementAt(i);
        Component c = list.getCellRenderer().getListCellRendererComponent(list, value, i, false, false);
        if (c instanceof JLabel && ((JLabel) c).getText() != null) {
            return HtmlLines.flat(((JLabel) c).getText());
        }
        return value == null ? "" : HtmlLines.flat(value.toString());
    }

    private void table(GraphBuilder b, JTable table) {
        int rows = table.getRowCount();
        for (int i = 0; i < rows; i++) {
            final int row = i;
            NodeVtable vt = node(ControlTypes.RADIO, () -> tableRowText(table, row));
            vt.selected = () -> row < table.getRowCount() && table.isRowSelected(row);
            vt.hotspot = new Hotspot(table, () -> row < table.getRowCount() && table.getColumnCount() > 0
                    ? table.getCellRect(row, 0, true).union(table.getCellRect(row, table.getColumnCount() - 1, true))
                    : null);
            vt.onFocus = () -> {
                if (row < table.getRowCount() && !table.isRowSelected(row)) {
                    table.setRowSelectionInterval(row, row);
                }
                table.scrollRectToVisible(table.getCellRect(row, 0, true));
                focusReal(table);
            };
            vt.onActivate = () -> doubleClick(table, table.getCellRect(row, 0, true));
            b.addItem(rowId(table, i), vt);
        }
    }

    private static String tableRowText(JTable table, int row) {
        if (row >= table.getRowCount()) {
            return "";
        }
        List<String> cells = new ArrayList<String>();
        for (int col = 0; col < table.getColumnCount(); col++) {
            Component c = table.prepareRenderer(table.getCellRenderer(row, col), row, col);
            String s = c instanceof JLabel ? ((JLabel) c).getText() : String.valueOf(table.getValueAt(row, col));
            s = HtmlLines.flat(s);
            if (!s.isEmpty()) {
                cells.add(s);
            }
        }
        return String.join(", ", cells);
    }

    private static void focusReal(Component c) {
        if (!c.isFocusOwner() && c.isFocusable()) {
            c.requestFocusInWindow();
        }
    }

    // The double click a list row takes as "choose" (ListDialogUI: Set; a file chooser: open).
    private static void doubleClick(Component c, Rectangle cell) {
        if (cell == null) {
            ModLog.error("double click on a row with no bounds in " + c.getClass().getName(), null);
            return;
        }
        Point p = new Point(cell.x + cell.width / 2, cell.y + cell.height / 2);
        SwingUtilities.invokeLater(() -> {
            long when = System.currentTimeMillis();
            for (int count = 1; count <= 2; count++) {
                c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, when, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                        p.x, p.y, count, false, MouseEvent.BUTTON1));
                c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, when, 0, p.x, p.y, count, false,
                        MouseEvent.BUTTON1));
                c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, when, 0, p.x, p.y, count, false,
                        MouseEvent.BUTTON1));
            }
        });
    }

    // The window's Cancel: the game's own label (its list and text dialogs), else Swing's.
    private static AbstractButton cancelButton(Dialog d) {
        Walk w = new Walk();
        walk(contentOf(d), w);
        List<String> names = new ArrayList<String>(Arrays.asList(
                GameText.t("BUTTON_TEXT_CANCEL"),
                UIManager.getString("OptionPane.cancelButtonText"),
                UIManager.getString("FileChooser.cancelButtonText")));
        for (AbstractButton button : w.buttons) {
            String text = button.getText();
            if (text != null && names.contains(text.trim()) && button.isEnabled()) {
                return button;
            }
        }
        return null;
    }
}
