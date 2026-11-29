package rotpa.module.extras;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import rotp.model.game.GameSession;
import rotp.ui.game.GameOverUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;

/**
 * The game-over screen (GameOverUI): its title, the ending's story
 * (paragraphs as the game splits them on '#'), then Continue (only while the
 * player's empire still exists), Replay (the full History replay) and Exit,
 * each clicked where the game draws it. The game takes clicks only once its
 * text has faded in; a button pressed before that first skips the fade (the
 * game's own Escape during the fade) and is clicked once the game draws it.
 */
final class GameOverScreen extends GameScreen {
    GameOverScreen() {
        super(GameOverUI.class);
    }

    @Override
    public String key() {
        return "game-over";
    }

    private GameOverUI ui() {
        return (GameOverUI) panel();
    }

    @Override
    public String screenName() {
        GameOverUI ui = ui();
        return ui == null ? null : ui.gameOverTitle();
    }

    private List<String> story() {
        List<String> out = new ArrayList<String>();
        GameOverUI ui = ui();
        String text = ui == null ? null : Reflect.call(ui, "gameOverText");
        if (text == null) {
            return out;
        }
        for (String p : text.split("#")) {
            String t = GameControls.clean(p);
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private static boolean extinct() {
        return GameSession.instance().galaxy().player().extinct();
    }

    @Override
    public void build(GraphBuilder b) {
        GameOverUI ui = ui();
        if (ui == null) {
            return;
        }
        // The title and the story are painted over the ending picture (drawEndingScene): their hotspot is the panel.
        NodeVtable title = GameControls.text(() -> ui().gameOverTitle());
        title.hotspot = whole(ui);
        b.addItem(ControlId.structural(CompositeKey.of("game-over", "title")), title);
        List<String> story = story();
        for (int i = 0; i < story.size(); i++) {
            final int n = i;
            NodeVtable vt = GameControls.text(() -> {
                List<String> now = story();
                return n < now.size() ? now.get(n) : "";
            });
            vt.hotspot = whole(ui);
            b.addItem(ControlId.structural(CompositeKey.of("game-over", "story", i)), vt);
        }
        if (!extinct()) {
            button(b, "continueBox", "GAME_OVER_CONTINUE");
        }
        button(b, "replayBox", "GAME_OVER_REPLAY");
        button(b, "exitBox", "GAME_OVER_EXIT");
    }

    private static rotpa.module.game.Hotspot whole(GameOverUI ui) {
        return new rotpa.module.game.Hotspot(ui, () -> new Rectangle(0, 0, ui.getWidth(), ui.getHeight()));
    }

    private void button(GraphBuilder b, final String field, final String labelKey) {
        final GameOverUI ui = ui();
        NodeVtable vt = GameControls.button(() -> GameText.t(labelKey), null, null);
        vt.hotspot = new rotpa.module.game.Hotspot(ui, () -> {
            Rectangle r = Reflect.get(ui, field);
            return r == null ? null : new Rectangle(r);
        });
        // Focus hovers the button as the mouse does: the game draws it lit (once its text has faded in).
        vt.onFocus = () -> GameControls.hover(ui, Reflect.<Rectangle>get(ui, field));
        vt.onActivate = () -> press(ui, field);
        b.addItem(ControlId.structural(CompositeKey.of("game-over", field)), vt);
    }

    // The buttons answer only after the text has faded in (GameOverUI.mouseReleased).
    private static void press(GameOverUI ui, String field) {
        if (!ui.textFinished()) {
            GameControls.key(ui, KeyEvent.VK_ESCAPE, 0); // skips the fade, as the game's Escape does
        }
        BooleanSupplier drawn = () -> ui.textFinished() && GameControls.painted(Reflect.<Rectangle>get(ui, field));
        Later.when(drawn, 40, () -> GameControls.click(ui, Reflect.<Rectangle>get(ui, field), 1, 0,
                "game over " + field));
    }
}
