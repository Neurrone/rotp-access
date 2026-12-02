package rotpa.module.game;

import rotp.ui.RotPUI;

/**
 * The game's own words: its label table (lang/&lt;language&gt;/labels.txt)
 * through the game's {@code text(...)}, so they follow the game's language.
 * Markup in them is cleaned by the speech pipeline.
 */
public final class GameText {
    private GameText() {
    }

    public static String t(String key) {
        return RotPUI.instance().text(key);
    }

    public static String t(String key, String... vals) {
        return RotPUI.instance().text(key, vals);
    }

    /**
     * A colony info pane's title as read: the production pane's "Production -
     * Net (Gross)" is "Production", its value saying "net 269, gross 283"
     * (owner, 2026-12-02: no repeated words).
     */
    public static String colonyPaneTitle(String title) {
        return title != null && title.equals(t("MAIN_COLONY_PRODUCTION"))
                ? rotpa.core.loc.Loc.get("ui", "panel.production") : title;
    }
}
