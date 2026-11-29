package rotpa.module.extras;

import java.awt.Container;

import rotp.model.empires.species.NameEditorUI;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.GuideUI;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.game.Reflect;

/**
 * The DNA workshop's name editor (NameEditorUI: the species' names and
 * descriptions, per civilization and language), from a workshop's name or
 * description setting. Real Swing components, read through
 * {@link SwingNodes}: the civilization and language bars (their toggles and
 * add/remove buttons), the language box, each page's labelled fields (edited
 * in place), the fill and copy buttons, Guide, Cancel and Exit. Escape is the
 * game's cancel.
 */
final class NameEditorScreen extends AccessScreen {
    private final SwingNodes swing;

    NameEditorScreen(GraphNavigator nav) {
        this.swing = new SwingNodes(nav);
        this.swing.readDrawnHelp();
    }

    @Override
    public String key() {
        return "name-editor";
    }

    @Override
    public int layer() {
        return 10;
    }

    static NameEditorUI ui() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        if (!(p instanceof NameEditorUI) || !p.isShowing()) {
            return null;
        }
        BasePanel glass = ui.glassPane();
        if (glass != null && !(glass instanceof GuideUI)) {
            return null;
        }
        return Reflect.get(p, "contentPane") == null ? null : (NameEditorUI) p;
    }

    @Override
    public boolean isActive() {
        boolean on = ui() != null;
        if (!on) {
            swing.forget();
        }
        return on;
    }

    @Override
    public String screenName() {
        NameEditorUI ui = ui();
        return ui == null ? null : Reflect.call(ui, "guiTitle");
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    // Escape closes an open language list (as a click away from it does); otherwise it is the game's.
    @Override
    public boolean onCancel() {
        NameEditorUI ui = ui();
        Object content = ui == null ? null : Reflect.get(ui, "contentPane");
        return content instanceof Container && SwingNodes.closePopup((Container) content);
    }

    @Override
    public void build(GraphBuilder b) {
        NameEditorUI ui = ui();
        Object content = ui == null ? null : Reflect.get(ui, "contentPane");
        if (!(content instanceof Container)) {
            return;
        }
        b.beginStop("names");
        swing.walk((Container) content, b, null, c -> {
            String parent = c.getParent() == null ? "" : c.getParent().getClass().getName();
            return parent.endsWith("$ContentPanel") || parent.endsWith("$PageSelectionPane")
                    || parent.endsWith("$BookPane");
        });
    }
}
