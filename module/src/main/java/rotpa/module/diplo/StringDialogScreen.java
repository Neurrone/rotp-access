package rotpa.module.diplo;

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.util.ArrayList;

import javax.swing.AbstractButton;
import javax.swing.JTextPane;
import javax.swing.text.JTextComponent;

import rotp.ui.RotPUI;
import rotp.ui.util.StringDialogUI;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The game's text-entry dialog (StringDialogUI, a real modal window: the
 * leader rename on the Races screen opens it). Its keys are Swing's own (the
 * mod steps aside in other windows): typing edits the field, Enter sets it,
 * Tab reaches the Cancel and Set buttons and Space presses them. The screen
 * reads the dialog's title and request, then follows the dialog's own focus:
 * the field (its edits echoed) or the button focused.
 */
final class StringDialogScreen extends AccessScreen {
    @Override
    public String key() {
        return "string-dialog";
    }

    @Override
    public int layer() {
        return 40;
    }

    private static StringDialogUI dialog() {
        RotPUI ui = RotPUI.instance();
        if (ui == null) {
            return null;
        }
        StringDialogUI d = Reflect.get(ui, "stringDialog");
        return d != null && d.isVisible() ? d : null;
    }

    @Override
    public boolean isActive() {
        return dialog() != null;
    }

    @Override
    public String screenName() {
        StringDialogUI d = dialog();
        if (d == null) {
            return null;
        }
        JTextPane request = Reflect.get(d, "requestText");
        String label = request == null ? "" : TextFilter.clean(htmlText(request));
        return Ctl.join(d.getTitle(), label);
    }

    private static String htmlText(JTextPane pane) {
        try {
            return pane.getDocument().getText(0, pane.getDocument().getLength()).trim();
        } catch (javax.swing.text.BadLocationException e) {
            return "";
        }
    }

    @Override
    public void build(GraphBuilder b) {
        StringDialogUI d = dialog();
        Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focus instanceof AbstractButton && javax.swing.SwingUtilities.isDescendingFrom(focus, d)) {
            final AbstractButton button = (AbstractButton) focus;
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.BUTTON;
            vt.announcements = new ArrayList<NodeAnnouncement>();
            vt.announcements.add(NodeAnnouncement.kinded(button::getText, AnnouncementKinds.LABEL));
            b.addItem(ControlId.referenced(button, "sd-button:" + button.getText()), vt);
            return;
        }
        final JTextComponent field = Reflect.get(d, "input");
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT_FIELD;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(NodeAnnouncement.kinded(() -> field == null ? "" : field.getText(),
                AnnouncementKinds.VALUE));
        vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", Hints.of()
                .add("sd.hint.enter",rotp.ui.RotPUI.instance().text("BUTTON_TEXT_SET"))
                .add("sd.hint.tab", Loc.get("ui", "sd.buttons")).lines()), Hints.KIND));
        if (field != null) {
            vt.textField = new rotpa.core.text.TextField() {
                @Override
                public String text() {
                    return field.getText();
                }

                @Override
                public int caret() {
                    return field.getCaretPosition();
                }

                @Override
                public int anchor() {
                    int s = field.getSelectionStart();
                    int e = field.getSelectionEnd();
                    return s == e ? -1 : (field.getCaretPosition() == e ? s : e);
                }
            };
        }
        b.addItem(ControlId.structural("sd-field"), vt);
    }
}
