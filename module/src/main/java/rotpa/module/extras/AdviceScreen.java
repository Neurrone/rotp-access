package rotpa.module.extras;

import java.awt.Rectangle;

import rotp.model.empires.Empire;
import rotp.model.game.GameSession;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.MapOverlayAdvice;
import rotp.ui.sprites.AdvisorOKSprite;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;

/**
 * An advisor's message on the map (MapOverlayAdvice: the scout, transport,
 * council... advice the game gives once). The galaxy map already speaks it as
 * a notice when it appears (map.Prompts); this screen keeps it readable,
 * title and message, and its OK button (the game's AdvisorOKSprite, clicked
 * through its own click path) dismisses it, as Escape does.
 */
final class AdviceScreen extends AccessScreen {
    @Override
    public String key() {
        return "advice";
    }

    @Override
    public int layer() {
        return 5; // over the galaxy map, which it covers
    }

    static MapOverlayAdvice overlay() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        if (!(p instanceof MainUI) || !p.isShowing() || ui.glassPane() != null || p.glassPane() != null) {
            return null;
        }
        Object o = ((MainUI) p).overlay();
        return o instanceof MapOverlayAdvice ? (MapOverlayAdvice) o : null;
    }

    @Override
    public boolean isActive() {
        return overlay() != null && GameSession.instance().galaxy() != null;
    }

    private static Empire player() {
        return GameSession.instance().galaxy().player();
    }

    // MapOverlayAdvice.paintOverMap's title and text.
    private static String title() {
        Empire pl = player();
        return pl.replaceTokens(GameText.t("MAIN_ADVISOR_TITLE", pl.civilizationName(), pl.leader().name()), "player");
    }

    private static String message() {
        MapOverlayAdvice o = overlay();
        String key = o == null ? null : Reflect.get(o, "textKey");
        if (key == null) {
            return "";
        }
        String v1 = Reflect.get(o, "var1");
        String v2 = Reflect.get(o, "var2");
        String v3 = Reflect.get(o, "var3");
        String desc = v1 == null ? GameText.t(key) : v2 == null ? GameText.t(key, v1)
                : v3 == null ? GameText.t(key, v1, v2) : GameText.t(key, v1, v2, v3);
        desc = player().replaceTokens(desc, "player");
        Empire e1 = Reflect.get(o, "emp1");
        if (e1 != null) {
            desc = e1.replaceTokens(desc, "alien");
        }
        return GameControls.clean(desc);
    }

    @Override
    public void build(GraphBuilder b) {
        MapOverlayAdvice o = overlay();
        if (o == null) {
            return;
        }
        final MainUI main = (MainUI) RotPUI.instance().selectedPanel();
        final AdvisorOKSprite ok = Reflect.get(o, "okButton");
        final Rectangle bounds = Reflect.get(o, "bounds");
        // The box, named by its title as the game draws it ("Mrrshan Advisor"): the message, then Dismiss.
        b.beginStop("advice");
        b.pushContext(CompositeKey.of("advice", "box"), AdviceScreen::title);
        NodeVtable t = GameControls.text(AdviceScreen::message);
        t.hotspot = new Hotspot(main.map(), () -> bounds == null ? null : new Rectangle(bounds));
        b.addItem(ControlId.structural(CompositeKey.of("advice", "text")), t);
        NodeVtable button = GameControls.button(() -> GameText.t("MAIN_ADVISOR_BUTTON_OK"), null, null);
        if (ok != null) {
            button.hotspot = new Hotspot(main.map(), () -> ok.getBox() == null ? null : new Rectangle(ok.getBox()));
            button.onActivate = () -> ok.click(main.map(), 1, false, true, false, null);
        } else {
            button.onActivate = o::advanceMap;
        }
        ControlId id = ControlId.structural(CompositeKey.of("advice", "ok"));
        b.addItem(id, button);
        b.popContext();
        b.setStart(id);
        // The advice takes no clicks from the map (consumesClicks false): the
        // side panel, the map's control sprites and the button bar stay live.
        rotpa.module.map.MapChrome.beside(b);
    }
}
