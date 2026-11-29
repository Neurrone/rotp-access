package rotpa.module.multiplayer;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import rotp.ui.BasePanel;
import rotp.ui.multiplayer.HotSeatDesktop;
import rotp.ui.multiplayer.HotSeatPrivacyPane;
import rotp.ui.multiplayer.HotSeatStyle;
import rotp.ui.tech.SelectNewTechUI;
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
import rotpa.module.extras.SwingNodes;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;

/**
 * The panels hot seat and play by email cover the game with (plan 3.5): the
 * hand-off ("Pass the computer to ..."), the PIN (choose or enter), the
 * reports the game has no screen for (auto-resolved battles and invasions,
 * alerts), the fallback decision lists with their Save checkpoint, the
 * "resolving" status and the restore-last-safe error, the match result, the
 * play-by-email standing orders (Finish turn) and the "send this file"
 * panel. They are real Swing components the hot-seat desktop puts in the
 * frame's glass pane (HotSeatDesktop.installPane), read through
 * {@link SwingNodes}: the panel's heading is the screen's name; text areas
 * are read line by line; a standing-order question is a group of choices,
 * the one the game draws selected said so; a PIN field says how many
 * characters it holds, never what they are.
 *
 * <p>Only the panel is read: while the cover is up nothing of the covered
 * game is spoken or reachable (RotpaModule, RotpaInput). On the plain
 * hand-off panel the game takes only a fresh Enter press as the
 * acknowledgement, so the mod leaves Enter to it ({@link #enterIsGame}).
 * The research choice on the cover is the game's own research prompt, read
 * by the research screen ({@link #research}).</p>
 */
public final class HotSeatScreen extends AccessScreen {
    private final GraphNavigator nav;
    private final SwingNodes swing;
    private Component realFocus;
    // The panel's message lines (the PIN's error, the checkpoint's status, the
    // status panel's line) as last seen: a change is spoken.
    private final Map<JLabel, String> messages = new WeakHashMap<JLabel, String>();
    private Object watched;

    public HotSeatScreen(GraphNavigator nav) {
        this.nav = nav;
        this.swing = new SwingNodes(nav);
    }

    @Override
    public String key() {
        return "hot-seat";
    }

    @Override
    public int layer() {
        return 55; // over every game screen (the cover hides them), under the key help
    }

    /** The hot-seat desktop's cover is up (a hand-off, a private panel): the game beneath is hidden. */
    public static boolean covered() {
        return HotSeatDesktop.blocksNavigation();
    }

    /** The panel the cover shows (the frame's glass pane), or null when no cover is up. */
    public static BasePanel pane() {
        if (!covered()) {
            return null;
        }
        JFrame f = rotp.Rotp.getFrame();
        Component g = f == null ? null : f.getGlassPane();
        return g instanceof BasePanel && g.isShowing() ? (BasePanel) g : null;
    }

    /** The game's research prompt inside the cover (a hot-seat research decision), or null. */
    public static SelectNewTechUI research() {
        BasePanel p = pane();
        return p == null ? null : GameControls.find(p, SelectNewTechUI.class);
    }

    /**
     * The hand-off panel with no PIN is up: the game acknowledges it on a
     * fresh Enter press (HotSeatDesktop.dispatchKeyEvent), so Enter is the game's.
     */
    public static boolean enterIsGame() {
        BasePanel p = pane();
        return p instanceof HotSeatPrivacyPane && !((HotSeatPrivacyPane) p).asksForPin();
    }

    /** The access screen on top reads the cover (this one, or the research prompt on it). */
    public static boolean readsCover(AccessScreen top) {
        return top instanceof HotSeatScreen || (top != null && research() != null && "select-tech".equals(top.key()));
    }

    @Override
    public boolean isActive() {
        BasePanel p = pane();
        if (p == null) {
            swing.forget();
            realFocus = null;
            watched = null;
            return false;
        }
        watchMessages(p); // also under the research prompt (its checkpoint's status)
        if (research() != null) {
            return false;
        }
        followFocus(p);
        return true;
    }

    /**
     * The cover's own controls around a game screen shown on it (the research
     * decision's Save checkpoint and its status line), for that screen's reader.
     */
    public static void footer(GraphBuilder b, Component except) {
        BasePanel p = pane();
        if (p == null) {
            return;
        }
        List<Component> leaves = new ArrayList<Component>();
        leaves(p, leaves);
        for (Component c : leaves) {
            if (except != null && SwingUtilities.isDescendingFrom(c, except)) {
                continue;
            }
            NodeVtable vt;
            if (c instanceof AbstractButton) {
                final AbstractButton button = (AbstractButton) c;
                vt = SwingNodes.base(ControlTypes.BUTTON, () -> SwingNodes.name(button));
                vt.announcements.add(new NodeAnnouncement(() -> button.isEnabled() ? null
                        : Loc.get("ui", "state.unavailable"), true, AnnouncementKinds.ENABLED));
                vt.onActivate = () -> SwingNodes.press(button);
                vt.details = () -> button.getToolTipText() == null ? new ArrayList<String>()
                        : HtmlLines.lines(button.getToolTipText());
            } else {
                vt = GameControls.text(() -> text(c));
            }
            vt.hotspot = GameControls.spot(c);
            b.addItem(SwingNodes.id(c), vt);
        }
    }

    // The real focus moved inside the panel (a PIN field's Tab, the game's
    // own requestFocus): the mod's focus follows it.
    private void followFocus(BasePanel p) {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner == null || owner == realFocus || owner == p || !SwingUtilities.isDescendingFrom(owner, p)) {
            return;
        }
        realFocus = owner;
        ControlId id = SwingNodes.id(owner);
        if (nav.screen() == this && !id.equals(nav.focusedId())) {
            nav.focusNode(id, true);
        }
    }

    private void watchMessages(BasePanel p) {
        boolean fresh = watched != p;
        watched = p;
        if (fresh) {
            messages.clear();
        }
        List<JLabel> labels = new ArrayList<JLabel>();
        labels(p, labels);
        for (JLabel l : labels) {
            String now = HtmlLines.flat(l.getText()).trim();
            String was = messages.put(l, now);
            if (!fresh && was != null && !was.equals(now) && !now.isEmpty()) {
                Speech.say(now);
            }
        }
    }

    private static void labels(Container c, List<JLabel> out) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel) {
                out.add((JLabel) child);
            } else if (child instanceof Container) {
                labels((Container) child, out);
            }
        }
    }

    @Override
    public Object occasion() {
        return pane();
    }

    @Override
    public String screenName() {
        BasePanel p = pane();
        Component h = p == null ? null : heading(p);
        if (h == null || SwingNodes.id(h).equals(start(p, h))) {
            return null; // a panel that is its heading alone ("resolving"): the landing says it
        }
        if (p instanceof HotSeatPrivacyPane && ((HotSeatPrivacyPane) p).asksForPin()) {
            // Focus lands on the PIN field: what the panel says before its fields goes with the name.
            List<String> parts = new ArrayList<String>();
            parts.add(text(h));
            List<JLabel> labels = new ArrayList<JLabel>();
            labels(p, labels);
            for (JLabel l : labels) {
                String t = HtmlLines.flat(l.getText()).trim();
                if (l != h && !t.isEmpty() && !namesField(l)) {
                    parts.add(t);
                }
            }
            return String.join(". ", parts);
        }
        return text(h);
    }

    @Override
    public boolean holdsNavKeys() {
        return true; // the cover passes no key to the game beneath in any case
    }

    // The panel's heading: the title at the top of its layout (the hand-off's
    // and the status panel's only line, a decision's question).
    static Component heading(Container c) {
        if (c.getLayout() instanceof BorderLayout) {
            Component north = ((BorderLayout) c.getLayout()).getLayoutComponent(BorderLayout.NORTH);
            if (north != null && north.isShowing()) {
                return north;
            }
        }
        for (Component child : c.getComponents()) {
            if (!child.isShowing()) {
                continue;
            }
            if (child instanceof JLabel || child instanceof JTextArea) {
                return child;
            }
            if (child instanceof JPanel) {
                Component h = heading((Container) child);
                if (h != null) {
                    return h;
                }
            }
        }
        return null;
    }

    // The label just before a PIN field (its name).
    private static boolean namesField(JLabel l) {
        Container parent = l.getParent();
        if (parent == null) {
            return false;
        }
        Component[] all = parent.getComponents();
        for (int i = 0; i + 1 < all.length; i++) {
            if (all[i] == l) {
                return all[i + 1] instanceof JPasswordField;
            }
        }
        return false;
    }

    // A label naming a field or a question, without the colon the game writes after it.
    private static String label(JLabel l) {
        String t = HtmlLines.flat(l.getText()).trim();
        while (t.endsWith(":")) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    private static String text(Component c) {
        if (c instanceof JLabel) {
            return HtmlLines.flat(((JLabel) c).getText());
        }
        if (c instanceof JTextComponent) {
            return HtmlLines.flat(((JTextComponent) c).getText());
        }
        return null;
    }

    @Override
    public void build(GraphBuilder b) {
        BasePanel p = pane();
        if (p == null) {
            return;
        }
        Component head = heading(p);
        ControlId start = start(p, head);
        if (start != null) {
            b.setStart(start);
        }
        b.beginStop("panel");
        // One list (the panels are short), in reading order: a decision panel
        // adds its Save checkpoint before the choices it is drawn under.
        swing.walk(p, b, (c, gb) -> custom(p, c, gb), c -> false, true);
    }

    // Where focus lands: the real focus when a field inside the panel has it
    // (the PIN), else the first line after the heading (the hand-off's
    // detail, the first report, the first choice), else the heading.
    private static ControlId start(BasePanel p, Component head) {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner instanceof JTextComponent && SwingUtilities.isDescendingFrom(owner, p) && owner.isShowing()) {
            return SwingNodes.id(owner);
        }
        // The PIN panel gives its field the keyboard as it opens (a frame later).
        JPasswordField pin = p instanceof HotSeatPrivacyPane && ((HotSeatPrivacyPane) p).asksForPin()
                ? GameControls.find(p, JPasswordField.class) : null;
        if (pin != null) {
            return SwingNodes.id(pin);
        }
        List<Component> leaves = new ArrayList<Component>();
        leaves(p, leaves);
        for (Component c : leaves) {
            if (c == head) {
                continue;
            }
            if (c instanceof JTextArea) {
                List<Integer> lines = lineStarts((JTextArea) c);
                if (!lines.isEmpty()) {
                    return lineId((JTextArea) c, 0);
                }
                continue;
            }
            return SwingNodes.id(c);
        }
        return head == null ? null : SwingNodes.id(head);
    }

    // The panel's readable parts in reading order (as the walk takes them).
    private static void leaves(Container c, List<Component> out) {
        List<Component> children = new ArrayList<Component>(Arrays.asList(c.getComponents()));
        children.sort((a, z) -> {
            Rectangle ra = a.getBounds();
            Rectangle rz = z.getBounds();
            int overlap = Math.min(ra.y + ra.height, rz.y + rz.height) - Math.max(ra.y, rz.y);
            int least = Math.min(ra.height, rz.height);
            return least > 0 && overlap * 2 >= least ? Integer.compare(ra.x, rz.x) : Integer.compare(ra.y, rz.y);
        });
        for (Component child : children) {
            if (!child.isShowing()) {
                continue;
            }
            if (child instanceof AbstractButton || child instanceof JTextComponent || child instanceof JLabel
                    || child instanceof JComboBox) {
                if (child instanceof JLabel && HtmlLines.flat(((JLabel) child).getText()).trim().isEmpty()) {
                    continue;
                }
                out.add(child);
            } else if (child instanceof Container) {
                leaves((Container) child, out);
            }
        }
    }

    // ---- the panel's own kinds of control ----

    private boolean custom(BasePanel p, Component c, GraphBuilder b) {
        if (c instanceof JPasswordField) {
            pin(b, (JPasswordField) c);
            return true;
        }
        if (c instanceof JTextArea && !((JTextArea) c).isEditable()) {
            lines(b, (JTextArea) c);
            return true;
        }
        if (c instanceof JLabel && optionsAfter(c) != null) {
            return true; // the question names its choices (below)
        }
        if (c instanceof JPanel && isOptions((Container) c)) {
            options(b, (Container) c);
            return true;
        }
        if (c instanceof JComboBox) {
            combo(b, (JComboBox<?>) c);
            return true;
        }
        if (c instanceof AbstractButton && p instanceof HotSeatPrivacyPane
                && !((HotSeatPrivacyPane) p).asksForPin()) {
            handoffButton(b, (AbstractButton) c);
            return true;
        }
        return false;
    }

    // A fallback decision's list (the technology to steal, whom to frame):
    // no label names it, so it is said by its choice.
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void combo(GraphBuilder b, JComboBox box) {
        java.util.function.Supplier<String> value = () -> {
            int i = box.getSelectedIndex();
            if (i < 0) {
                return Loc.get("ui", "text.blank");
            }
            Object item = box.getItemAt(i);
            javax.swing.ListCellRenderer r = box.getRenderer();
            if (r != null) {
                Component rc = r.getListCellRendererComponent(new javax.swing.JList(), item, i, false, false);
                if (rc instanceof JLabel && ((JLabel) rc).getText() != null) {
                    return HtmlLines.flat(((JLabel) rc).getText());
                }
            }
            return item == null ? "" : HtmlLines.flat(item.toString());
        };
        NodeVtable vt = SwingNodes.base(ControlTypes.DROPDOWN, value);
        vt.announcements.add(new NodeAnnouncement(() -> Loc.get("ui", "hotseat.choice.position",
                "index", box.getSelectedIndex() + 1, "count", box.getItemCount()), true, AnnouncementKinds.VALUE));
        vt.announcements.add(NodeAnnouncement.kinded(() -> Loc.get("ui", "hotseat.choice.hint"), Hints.KIND));
        vt.onAdjust = (sign, large) -> {
            int n = box.getItemCount();
            int i = Math.max(0, Math.min(n - 1, box.getSelectedIndex() + sign));
            if (n > 0 && i != box.getSelectedIndex()) {
                box.setSelectedIndex(i); // the box's own model, as a choice in its list
            }
            nav.speakState(value.get());
        };
        swing.common(vt, box);
        b.addItem(SwingNodes.id(box), vt);
    }

    // A text area read a line at a time (the reports, a turn file's detail):
    // its paragraphs as the game breaks them, blank lines skipped.
    private void lines(GraphBuilder b, JTextArea area) {
        List<Integer> starts = lineStarts(area);
        String all = area.getText();
        for (int i = 0; i < starts.size(); i++) {
            final int from = starts.get(i);
            int end = all.indexOf('\n', from);
            final String line = (end < 0 ? all.substring(from) : all.substring(from, end)).trim();
            final int to = end < 0 ? all.length() : end;
            NodeVtable vt = GameControls.text(() -> line);
            Hotspot spot = new Hotspot(area, () -> span(area, from, to));
            vt.hotspot = spot;
            vt.onFocus = () -> {
                Rectangle r = span(area, from, to);
                if (r != null) {
                    area.scrollRectToVisible(r);
                }
            };
            b.addItem(lineId(area, i), vt);
        }
    }

    private static ControlId lineId(JTextArea area, int i) {
        return ControlId.referenced(area, CompositeKey.of("hot-seat", "line", i));
    }

    private static List<Integer> lineStarts(JTextArea area) {
        List<Integer> out = new ArrayList<Integer>();
        String all = area.getText();
        int at = 0;
        while (at <= all.length()) {
            int end = all.indexOf('\n', at);
            String line = end < 0 ? all.substring(at) : all.substring(at, end);
            if (!line.trim().isEmpty()) {
                out.add(at);
            }
            if (end < 0) {
                break;
            }
            at = end + 1;
        }
        return out;
    }

    // Where the text area draws characters from..to (its wrapped rows).
    private static Rectangle span(JTextArea area, int from, int to) {
        try {
            Rectangle a = area.modelToView2D(from).getBounds();
            Rectangle z = area.modelToView2D(Math.max(from, to)).getBounds();
            Rectangle r = a.union(z);
            r.x = 0;
            r.width = area.getWidth();
            return r;
        } catch (BadLocationException | RuntimeException e) {
            ModLog.error("hot seat: no bounds for text " + from + ".." + to, e);
            return null;
        }
    }

    // The PIN: a field the player types into (it holds the real focus); the
    // mod says only how many characters it holds, and echoes each as hidden.
    private void pin(GraphBuilder b, JPasswordField field) {
        // Its name: the label the game puts above it (the walk reads that label as the name only).
        Container parent = field.getParent();
        JLabel label = null;
        if (parent != null) {
            Component[] all = parent.getComponents();
            for (int i = 1; i < all.length; i++) {
                if (all[i] == field && all[i - 1] instanceof JLabel) {
                    label = (JLabel) all[i - 1];
                }
            }
        }
        final JLabel named = label;
        NodeVtable vt = SwingNodes.base(ControlTypes.TEXT_FIELD,
                () -> named == null ? Loc.get("ui", "dialog.field") : label(named));
        vt.announcements.add(new NodeAnnouncement(() -> {
            int n = field.getPassword().length;
            return n == 0 ? Loc.get("ui", "text.blank") : Loc.plural("ui", "hotseat.pin.count", n);
        }, false, AnnouncementKinds.VALUE));
        vt.textField = new TextField() {
            @Override
            public String text() {
                char[] pw = field.getPassword();
                char[] mask = new char[pw.length];
                Arrays.fill(mask, '*');
                Arrays.fill(pw, '\0');
                return new String(mask);
            }

            @Override
            public int caret() {
                return field.getCaretPosition();
            }

            @Override
            public int anchor() {
                int dot = field.getCaret().getDot();
                int mark = field.getCaret().getMark();
                return dot == mark ? -1 : mark;
            }
        };
        vt.onFocus = () -> {
            if (!field.isFocusOwner()) {
                field.requestFocusInWindow();
            }
        };
        vt.onActivate = vt.onFocus;
        vt.details = () -> Arrays.asList(Loc.get("ui", "hotseat.pin.hint"));
        vt.hotspot = GameControls.spot(field);
        b.addItem(SwingNodes.id(field), vt);
    }

    // The hand-off's Continue: the game takes a fresh Enter press, which the mod leaves to it.
    private void handoffButton(GraphBuilder b, AbstractButton button) {
        NodeVtable vt = SwingNodes.base(ControlTypes.BUTTON, () -> SwingNodes.name(button));
        vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", handoffHints()), Hints.KIND));
        vt.details = HotSeatScreen::handoffHints;
        swing.common(vt, button);
        b.addItem(SwingNodes.id(button), vt);
    }

    private static List<String> handoffHints() {
        return Arrays.asList(Loc.get("ui", "hotseat.handoff.hint"));
    }

    // A standing-order question (PlayByEmailFinishPanel): a row of option
    // buttons, the current one drawn selected (HotSeatStyle.SELECTED).
    private static boolean isOptions(Container c) {
        Component[] all = c.getComponents();
        if (all.length == 0) {
            return false;
        }
        for (Component child : all) {
            if (!(child instanceof AbstractButton)
                    || ((JComponent) child).getClientProperty(HotSeatStyle.SELECTED) == null) {
                return false;
            }
        }
        return true;
    }

    private static Container optionsAfter(Component label) {
        Container parent = label.getParent();
        if (parent == null) {
            return null;
        }
        Component[] all = parent.getComponents();
        for (int i = 0; i + 1 < all.length; i++) {
            if (all[i] == label && all[i + 1] instanceof JPanel && isOptions((Container) all[i + 1])) {
                return (Container) all[i + 1];
            }
        }
        return null;
    }

    private static JLabel question(Container options) {
        Container parent = options.getParent();
        if (parent == null) {
            return null;
        }
        Component[] all = parent.getComponents();
        for (int i = 1; i < all.length; i++) {
            if (all[i] == options && all[i - 1] instanceof JLabel) {
                return (JLabel) all[i - 1];
            }
        }
        return null;
    }

    private void options(GraphBuilder b, Container row) {
        JLabel q = question(row);
        String name = q == null ? "" : label(q);
        b.pushContext(CompositeKey.of("hot-seat", "question", row), () -> name);
        for (Component child : row.getComponents()) {
            if (!child.isShowing()) {
                continue;
            }
            final AbstractButton button = (AbstractButton) child;
            NodeVtable vt = SwingNodes.base(ControlTypes.RADIO, () -> SwingNodes.name(button));
            vt.selected = () -> Boolean.TRUE.equals(button.getClientProperty(HotSeatStyle.SELECTED));
            vt.announcements.add(new NodeAnnouncement(() -> vt.selected.getAsBoolean() ? Loc.get("ui", "state.selected") : null,
                    true, AnnouncementKinds.SELECTED));
            vt.announcements.add(new NodeAnnouncement(() -> button.isEnabled() ? null
                    : Loc.get("ui", "state.unavailable"), true, AnnouncementKinds.ENABLED));
            // The game draws the choice selected; its live "selected" says so.
            vt.onActivate = () -> SwingNodes.press(button);
            swing.common(vt, button);
            b.addItem(SwingNodes.id(button), vt);
        }
        b.popContext();
    }
}
