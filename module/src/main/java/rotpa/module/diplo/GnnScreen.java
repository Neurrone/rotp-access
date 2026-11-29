package rotpa.module.diplo;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.ui.GNNUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.module.game.Reflect;

/**
 * A GNN broadcast (GNNUI): the news title, the story, and for a ranking the
 * top five empires, as the game draws them. Spoken as a notice; the story and
 * the ranking lines stay readable, and Continue is the game's own Space
 * (which first finishes the fade-in, then ends the broadcast and lets the
 * turn go on).
 */
final class GnnScreen extends NoticeScreen {
    GnnScreen() {
        super(GNNUI.class);
    }

    @Override
    public String key() {
        return "gnn";
    }

    private GNNUI ui() {
        return (GNNUI) panel();
    }

    @Override
    protected boolean showing() {
        Boolean exited = Reflect.get(ui(), "exited");
        return Reflect.get(ui(), "messageText") != null && (exited == null || !exited);
    }

    @Override
    protected Object subject() {
        return Reflect.get(ui(), "messageText");
    }

    private String title() {
        return Game.player().replaceTokens(Game.t("GNN_TITLE"), "player");
    }

    private String story() {
        return Reflect.get(ui(), "messageText");
    }

    private List<String> rankings() {
        List<String> lines = new ArrayList<String>();
        List<Empire> empires = Reflect.get(ui(), "empires");
        if (empires == null) {
            return lines;
        }
        for (int i = 0; i < Math.min(5, empires.size()); i++) {
            lines.add(empires.get(i).replaceTokens(Game.t("GNN_EMPIRE_RANKING", i + 1), "empire"));
        }
        return lines;
    }

    @Override
    protected String noticeText() {
        List<String> parts = new ArrayList<String>();
        parts.add(title());
        parts.add(story());
        parts.addAll(rankings());
        return Game.sentences(parts);
    }

    @Override
    public void build(GraphBuilder b) {
        b.addItem(ControlId.structural("gnn-title"), Ctl.line(this::title));
        b.addItem(ControlId.structural("gnn-story"), Ctl.line(this::story));
        List<String> ranks = rankings();
        for (int i = 0; i < ranks.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("gnn", "rank", i)), Ctl.line(() -> {
                List<String> now = rankings();
                return n < now.size() ? now.get(n) : "";
            }));
        }
        ControlId cont = ControlId.structural("gnn-continue");
        b.addItem(cont, Ctl.button(() -> Loc.get("ui", "diplo.continue"), null, this::advance));
        b.setStart(cont);
    }

    // Space finishes the fade-in first; the press that ends the broadcast
    // sets exited.
    private void advance() {
        final Object shown = subject();
        attempt(() -> {
            if (!showing() || subject() != shown) {
                return true;
            }
            Game.press(KeyEvent.VK_SPACE);
            return !showing() || subject() != shown;
        });
    }
}
