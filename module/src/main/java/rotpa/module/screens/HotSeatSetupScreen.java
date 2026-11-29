package rotpa.module.screens;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.multiplayer.HotSeatSetupPanel;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.text.HtmlLines;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;

/**
 * The hot-seat roster (HotSeatSetupPanel, the glass pane galaxy setup's
 * "Players" button opens): one group per empire slot, named as the game
 * lists it, holding its Human check box and its player-name field (which
 * the game enables only for a human slot), then the error line the game
 * shows when the roster is refused, then its buttons (Use Hot Seat, Use
 * Play by Email, Single Player, Cancel). All are the panel's own Swing
 * components, operated as the mouse would (doClick, the field's own focus).
 */
public final class HotSeatSetupScreen extends AccessScreen {
    @Override
    public String key() {
        return "hot-seat-setup";
    }

    @Override
    public int layer() {
        return 20;
    }

    private static HotSeatSetupPanel panel() {
        RotPUI ui = RotPUI.instance();
        BasePanel glass = ui == null ? null : ui.glassPane();
        return glass instanceof HotSeatSetupPanel && glass.isShowing() ? (HotSeatSetupPanel) glass : null;
    }

    @Override
    public boolean isActive() {
        return panel() != null;
    }

    @Override
    public String screenName() {
        return GameText.t("HOTSEAT_SETUP_TITLE");
    }

    @Override
    public Object initialFocusStop() {
        return "players";
    }

    @Override
    public void build(GraphBuilder b) {
        HotSeatSetupPanel p = panel();
        if (p == null) {
            return;
        }
        List<JCheckBox> humans = Reflect.get(p, "humans");
        List<JTextField> names = Reflect.get(p, "names");
        b.beginStop("players");
        if (humans != null && names != null) {
            for (int i = 0; i < humans.size() && i < names.size(); i++) {
                final JCheckBox human = humans.get(i);
                final JTextField name = names.get(i);
                // The row's slot under the column heading the game draws over it ("Empire slot").
                final String empire = GameText.t("HOTSEAT_EMPIRE") + " " + empireLabel(human);
                b.pushContext(CompositeKey.of("slot", i), () -> empire);
                b.addItem(ControlId.referenced(human, CompositeKey.of("hot-seat-setup", "human", i)), check(human));
                b.addItem(ControlId.referenced(name, CompositeKey.of("hot-seat-setup", "name", i)), field(name));
                b.popContext();
            }
        }
        List<JLabel> labels = new ArrayList<JLabel>();
        List<AbstractButton> buttons = new ArrayList<AbstractButton>();
        footer(p, labels, buttons);
        b.beginStop("buttons");
        for (JLabel l : labels) {
            String text = HtmlLines.flat(l.getText());
            if (!text.trim().isEmpty()) {
                b.addItem(ControlId.referenced(l, CompositeKey.of("hot-seat-setup", "message")), line(l));
            }
        }
        int n = 0;
        for (AbstractButton button : buttons) {
            b.addItem(ControlId.referenced(button, CompositeKey.of("hot-seat-setup", "button", n++)), button(button));
        }
    }

    // Escape is the panel's Cancel (the game gives the panel no key of its own).
    @Override
    public boolean onCancel() {
        HotSeatSetupPanel p = panel();
        if (p == null) {
            return false;
        }
        List<JLabel> labels = new ArrayList<JLabel>();
        List<AbstractButton> buttons = new ArrayList<AbstractButton>();
        footer(p, labels, buttons);
        String cancel = GameText.t("HOTSEAT_CANCEL");
        for (AbstractButton button : buttons) {
            if (cancel.equals(button.getText())) {
                SwingUtilities.invokeLater(button::doClick);
                return true;
            }
        }
        rotpa.contracts.ModLog.error("hot-seat setup: no Cancel button found", null);
        return false;
    }

    // The empire slot's name: the label the game puts before the row's check box.
    private static String empireLabel(Component human) {
        Container row = human.getParent();
        if (row == null) {
            return "";
        }
        Component[] all = row.getComponents();
        for (int i = 1; i < all.length; i++) {
            if (all[i] == human && all[i - 1] instanceof JLabel) {
                return HtmlLines.flat(((JLabel) all[i - 1]).getText());
            }
        }
        return "";
    }

    // The footer under the roster: its message line (blank until a refusal) and its buttons.
    private static void footer(Container c, List<JLabel> labels, List<AbstractButton> buttons) {
        for (Component child : c.getComponents()) {
            if (!child.isShowing() || child instanceof javax.swing.JScrollPane) {
                continue;
            }
            if (child instanceof AbstractButton) {
                buttons.add((AbstractButton) child);
            } else if (child instanceof JLabel) {
                // The title is the screen's name.
                if (!HtmlLines.flat(((JLabel) child).getText()).equals(GameText.t("HOTSEAT_SETUP_TITLE"))) {
                    labels.add((JLabel) child);
                }
            } else if (child instanceof Container) {
                footer((Container) child, labels, buttons);
            }
        }
    }

    private static Hotspot whole(Component c) {
        return new Hotspot(c, () -> new Rectangle(0, 0, c.getWidth(), c.getHeight()));
    }

    // Focus keeps the row in the roster's scrolled view.
    private static void reveal(Component c) {
        if (c instanceof JComponent && c.isShowing()) {
            ((JComponent) c).scrollRectToVisible(new Rectangle(0, 0, c.getWidth(), c.getHeight()));
        }
    }

    private static NodeVtable check(final JCheckBox box) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TOGGLE;
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> HtmlLines.flat(box.getText()), AnnouncementKinds.LABEL),
                new NodeAnnouncement(() -> Loc.get("ui", box.isSelected() ? "state.checked" : "state.unchecked"),
                        true, AnnouncementKinds.VALUE));
        vt.stateText = () -> Loc.get("ui", box.isSelected() ? "state.checked" : "state.unchecked");
        vt.hotspot = whole(box);
        vt.onFocus = () -> reveal(box);
        vt.onActivate = () -> SwingUtilities.invokeLater(box::doClick);
        return vt;
    }

    private static NodeVtable field(final JTextField name) {
        TextEdit.Spec spec = new TextEdit.Spec(() -> GameText.t("HOTSEAT_PLAYER_NAME"), null, null, true);
        NodeVtable vt = TextEdit.node(name, spec, null);
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        // The game enables the name only for a human slot.
        parts.add(NodeAnnouncement.kinded(() -> name.isEnabled() ? null : Loc.get("ui", "state.unavailable"),
                AnnouncementKinds.ENABLED));
        vt.announcements = parts;
        final Runnable edit = vt.onActivate;
        vt.onActivate = () -> {
            if (!name.isEnabled()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            edit.run();
        };
        vt.hotspot = whole(name);
        vt.onFocus = () -> reveal(name);
        return vt;
    }

    private static NodeVtable line(final JLabel l) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> HtmlLines.flat(l.getText()), AnnouncementKinds.LABEL));
        vt.hotspot = whole(l);
        return vt;
    }

    private static NodeVtable button(final AbstractButton button) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> HtmlLines.flat(button.getText()), AnnouncementKinds.LABEL));
        vt.hotspot = whole(button);
        vt.onActivate = () -> SwingUtilities.invokeLater(button::doClick);
        return vt;
    }
}
