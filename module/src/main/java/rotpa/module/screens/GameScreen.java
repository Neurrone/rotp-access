package rotpa.module.screens;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotpa.core.nav.AccessScreen;

/**
 * An access screen over one of the game's panels: active while RotPUI shows
 * that panel and nothing covers it (no glass pane on RotPUI or the panel).
 * Screens over a glass pane or a map overlay override {@link #isActive}.
 */
public abstract class GameScreen extends AccessScreen {
    private final Class<? extends BasePanel> panelType;

    protected GameScreen(Class<? extends BasePanel> panelType) {
        this.panelType = panelType;
    }

    /** The game panel this screen reads, or null when another one is showing. */
    protected BasePanel panel() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        return panelType.isInstance(p) ? p : null;
    }

    /** Whether the game shows this screen's panel with nothing covering it. */
    protected boolean panelUncovered() {
        BasePanel p = panel();
        return p != null && p.isShowing() && RotPUI.instance().glassPane() == null && p.glassPane() == null;
    }

    @Override
    public boolean isActive() {
        return panelUncovered();
    }

    /**
     * Covered, not closed: the panel still shows under a glass pane or a
     * dialog (Transfer Funds over the Colonies screen, a prompt), so focus
     * comes back where it was when the cover goes (owner, 2026-11-30).
     */
    @Override
    public boolean keepsStateWhileInactive() {
        BasePanel p = panel();
        return p != null && p.isShowing();
    }
}
