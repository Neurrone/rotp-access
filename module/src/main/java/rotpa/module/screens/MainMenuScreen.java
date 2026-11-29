package rotpa.module.screens;

import java.util.List;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotp.ui.BaseText;
import rotp.ui.game.GameUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.PaintedText;

/**
 * The main menu (GameUI): its entries in the order the game draws them, each
 * the game's own painted text, clicked where the game drew it. Which entries
 * exist is the game's paint decision (a game that can be restarted shows only
 * Settings and Restart), read from what the last paint drew. The other
 * controls follow: window size, the version and update links, the discussion
 * link.
 */
public final class MainMenuScreen extends GameScreen {
    // GameUI's painted entries, by field name, in drawing order.
    private static final String[] MENU = {
            "continueText", "newGameText", "loadGameText", "saveGameText", "settingsText", "manualText",
            "exitText", "restartText"};
    private static final String[] OTHER = {
            "shrinkText", "enlargeText", "versionText", "lastVersionText", "lastVerJarText", "lastVerMiniText",
            "lastVerExeText", "newVersionText", "discussText"};

    public MainMenuScreen() {
        super(GameUI.class);
    }

    @Override
    public String key() {
        return "main-menu";
    }

    @Override
    public String screenName() {
        return Loc.get("ui", "screen.main_menu");
    }

    @Override
    public void build(GraphBuilder b) {
        BasePanel ui = panel();
        b.beginStop("menu");
        for (String field : MENU) {
            add(b, ui, field);
        }
        b.beginStop("other");
        for (String field : OTHER) {
            add(b, ui, field);
        }
    }

    private static void add(GraphBuilder b, BasePanel ui, String field) {
        BaseText t = rotpa.module.game.Reflect.get(ui, field);
        if (!PaintedText.shown(t)) {
            return;
        }
        b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)),
                PaintedText.button(t, ui, hints(field)));
    }

    // Ctrl+click is each entry's alternative (GameUI.mouseReleased), named by
    // the label the game shows while Ctrl is held (GameUI.updateTextValues).
    private static Supplier<List<String>> hints(String field) {
        final String ctrlLabel;
        switch (field) {
            case "continueText":
                ctrlLabel = "GAME_MENU_REPLAY_LAST_TURN";
                break;
            case "newGameText":
                ctrlLabel = "GAME_MENU_NEW_GAME_NEW_DICE";
                break;
            case "loadGameText":
                ctrlLabel = "GAME_MENU_LOAD_OPTIONS";
                break;
            case "saveGameText":
                ctrlLabel = "GAME_MENU_SAVE_OPTIONS";
                break;
            default:
                return null;
        }
        return () -> Hints.of().add("hint.ctrl_enter", GameText.t(ctrlLabel)).lines();
    }
}
