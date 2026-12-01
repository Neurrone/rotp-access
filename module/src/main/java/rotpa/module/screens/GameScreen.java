package rotpa.module.screens;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.Speech;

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
        BasePanel p = shownPanel();
        return panelType.isInstance(p) ? p : null;
    }

    /**
     * The panel the game shows: its selected panel, unless that is hidden and
     * another of its cards is the one showing. Game bug
     * (RotPUI.selectSetupRacePanel(String), galaxy setup's Back): it shows the
     * species setup but records galaxy setup as selected; the record alone
     * read the wrong screen and took the hidden panel for one the game cannot
     * draw.
     */
    public static BasePanel shownPanel() {
        RotPUI ui = RotPUI.instance();
        if (ui == null) {
            return null;
        }
        BasePanel sel = ui.selectedPanel();
        if (sel != null && sel.isShowing()) {
            return sel;
        }
        for (java.awt.Component c : ui.getComponents()) {
            if (c instanceof BasePanel && c != sel && c.isShowing()) {
                return (BasePanel) c;
            }
        }
        return sel;
    }

    /** Whether the game shows this screen's panel with nothing covering it. */
    protected boolean panelUncovered() {
        BasePanel p = panel();
        return p != null && (p.isShowing() || stranded(p))
                && RotPUI.instance().glassPane() == null && p.glassPane() == null;
    }

    // The panel last found stranded, so the warning is said once per showing.
    private static BasePanel strandedWarned;

    /**
     * The game's selected panel that it cannot draw: RotPUI places its dialog
     * panels (diplomatic message, new tech, colonize prompt, GNN, council...)
     * by the display mode at startup, but shows them by the current one, so
     * after the display mode is changed without restarting the game shows a
     * blank dialog frame (or the map) while it waits on the panel. The panel
     * still gets the keys (RotPUI passes them to its selected panel), so the
     * screen stays readable and answerable; the player is told once (after the screen's
     * own notice) why the
     * game shows nothing and that a restart applies the display mode.
     */
    public static boolean stranded(BasePanel p) {
        RotPUI ui = RotPUI.instance();
        boolean stranded = ui != null && p == ui.selectedPanel() && p == shownPanel() && !p.isShowing() && ui.isShowing()
                && (p.getParent() == ui) != rotp.ui.UserPreferences.windowed();
        if (stranded && strandedWarned != p) {
            strandedWarned = p;
            ModLog.info("panel " + p.getClass().getName() + " is selected but not drawn: display mode "
                    + rotp.ui.UserPreferences.displayMode() + " differs from the one the game started with");
            // After the screen's own notice, which interrupts speech as the screen opens.
            javax.swing.Timer t = new javax.swing.Timer(400, e -> {
                if (strandedWarned == p) {
                    Speech.queue(Loc.get("ui", "screen.stranded"));
                }
            });
            t.setRepeats(false);
            t.start();
        } else if (!stranded && strandedWarned == p) {
            strandedWarned = null;
        }
        return stranded;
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
