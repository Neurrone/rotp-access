package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JEditorPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.HelpUI;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.Reflect;

/**
 * The game's help overlay (HelpUI): the numbered help bubbles a screen's help
 * (or the tutorial at the start of a game) draws over it. Each bubble is a
 * line of text, in the order the game adds them; Next is the game's advance
 * (its Enter, Space, F1 or a click anywhere), Close its cancel (Escape). A
 * new page of bubbles reopens the screen, read from its first bubble.
 */
public final class HelpOverlayScreen extends AccessScreen {
    @Override
    public String key() {
        return "help-overlay";
    }

    private static HelpUI overlay() {
        RotPUI ui = RotPUI.instance();
        if (ui == null) {
            return null;
        }
        BasePanel glass = ui.glassPane();
        if (glass instanceof HelpUI && glass.isVisible()) {
            return (HelpUI) glass;
        }
        BasePanel panel = ui.selectedPanel();
        BasePanel inner = panel == null ? null : panel.glassPane();
        return inner instanceof HelpUI && inner.isVisible() ? (HelpUI) inner : null;
    }

    @Override
    public boolean isActive() {
        HelpUI h = overlay();
        return h != null && !specs(h).isEmpty();
    }

    @Override
    public int layer() {
        return 40; // over the screen it covers, under the mod's own key help
    }

    @Override
    public String screenName() {
        return Loc.get("ui", "screen.help_overlay");
    }

    /** The page on show: a new set of bubbles is a new page. */
    @Override
    public Object occasion() {
        HelpUI h = overlay();
        List<Object> s = h == null ? null : specs(h);
        return s == null || s.isEmpty() ? null : s.get(0);
    }

    @Override
    public boolean onCancel() {
        HelpUI h = overlay();
        BasePanel parent = h == null ? null : Reflect.get(h, "parent");
        if (parent == null) {
            return false;
        }
        parent.cancelHelp();
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        HelpUI h = overlay();
        if (h == null) {
            return;
        }
        List<Object> specs = specs(h);
        for (int i = 0; i < specs.size(); i++) {
            final Object spec = specs.get(i);
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT;
            vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> text(spec), AnnouncementKinds.LABEL));
            if (spec instanceof HelpUI.HelpSpec) {
                // Where the game paints the bubble (HelpSpec: x, y to xe, ye).
                final HelpUI.HelpSpec bubble = (HelpUI.HelpSpec) spec;
                vt.hotspot = new rotpa.module.game.Hotspot(h, () -> new java.awt.Rectangle(bubble.x(), bubble.y(),
                        bubble.xe() - bubble.x(), bubble.ye() - bubble.y()));
            }
            b.addItem(ControlId.referenced(spec, CompositeKey.of("help-overlay", i)), vt);
        }
        final BasePanel parent = Reflect.get(h, "parent");
        if (parent == null) {
            return;
        }
        NodeVtable next = new NodeVtable();
        next.controlType = ControlTypes.BUTTON;
        next.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> Loc.get("ui", "help_overlay.next"),
                AnnouncementKinds.LABEL));
        next.onActivate = parent::advanceHelp;
        b.addItem(ControlId.structural(CompositeKey.of("help-overlay", "next")), next);
        NodeVtable close = new NodeVtable();
        close.controlType = ControlTypes.BUTTON;
        close.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> Loc.get("ui", "help_overlay.close"),
                AnnouncementKinds.LABEL));
        close.onActivate = parent::cancelHelp;
        b.addItem(ControlId.structural(CompositeKey.of("help-overlay", "close")), close);
    }

    private static List<Object> specs(HelpUI h) {
        List<?> s = Reflect.get(h, "specs");
        return s == null ? new ArrayList<Object>() : new ArrayList<Object>(s);
    }

    // The bubble's text as its editor pane shows it (the document's text, not
    // its HTML source with the stylesheet).
    private static String text(Object spec) {
        JEditorPane pane = Reflect.get(spec, "guideBox");
        if (pane == null) {
            return "";
        }
        Document doc = pane.getDocument();
        try {
            return TextFilter.clean(doc.getText(0, doc.getLength()));
        } catch (BadLocationException e) {
            ModLog.error("help bubble text unreadable", e);
            return "";
        }
    }
}
