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
}
