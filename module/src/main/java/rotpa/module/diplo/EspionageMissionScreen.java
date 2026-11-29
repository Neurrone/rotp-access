package rotpa.module.diplo;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.EspionageMission;
import rotp.model.game.GameSession;
import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.model.tech.TechLibrary;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.MapOverlayEspionageMission;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.Reflect;

/**
 * The espionage mission prompt (MapOverlayEspionageMission): spies have
 * infiltrated an empire, and the player chooses which field to steal from.
 * Each of the six field buttons shows what the game draws on it: the field,
 * and the one tech it offers or how many it could be; a field with nothing
 * to steal is unavailable. The choice is the game's own digit key, which
 * steals the tech and moves on to the stolen-tech screen (where an empire may
 * be framed). The prompt has no cancel in the game, and none here.
 */
final class EspionageMissionScreen extends NoticeScreen {
    EspionageMissionScreen() {
        super(MainUI.class);
    }

    @Override
    public String key() {
        return "espionage-mission";
    }

    @Override
    public int layer() {
        return 20; // over the map screen
    }

    private MapOverlayEspionageMission overlay() {
        MainUI main = (MainUI) panel();
        return main != null && main.overlay() instanceof MapOverlayEspionageMission
                ? (MapOverlayEspionageMission) main.overlay() : null;
    }

    private EspionageMission mission() {
        return Reflect.get(overlay(), "mission");
    }

    @Override
    protected boolean showing() {
        MapOverlayEspionageMission o = overlay();
        return o != null && o.drawSprites() && mission() != null;
    }

    @Override
    protected Object subject() {
        return mission();
    }

    private String title() {
        Integer empId = Reflect.get(overlay(), "empId");
        return GameSession.instance().galaxy().empire(empId).replaceTokens(Game.t("NOTICE_ESPIONAGE_TITLE"), "alien");
    }

    @Override
    protected String noticeText() {
        return Game.sentences(Game.yearOrTurn(), title(), Game.t("NOTICE_ESPIONAGE_SUBTITLE"),
                Game.t("NOTICE_ESPIONAGE_FOOTER"));
    }

    private List<String> techs(int cat) {
        List<String> names = new ArrayList<String>();
        for (String id : mission().possibleTechs(TechCategory.id(cat))) {
            Tech t = TechLibrary.current().tech(id);
            names.add(t.name());
        }
        return names;
    }

    // MapOverlayEspionageMission.paintTechCategoryButton's two lines.
    private String label(int cat) {
        MapOverlayEspionageMission o = overlay();
        String field = Game.t(TechCategory.id(cat));
        if (o.canSelect(cat)) {
            field = (cat + 1) + " - " + field;
        }
        List<String> ids = mission().possibleTechs(TechCategory.id(cat));
        String desc;
        if (ids.isEmpty()) {
            desc = Game.t("NOTICE_ESPIONAGE_NO_TECH");
        } else if (ids.size() > 1) {
            desc = Game.t("NOTICE_ESPIONAGE_MANY_TECHS", ids.size());
        } else {
            desc = TechLibrary.current().tech(ids.get(0)).name();
        }
        return Ctl.join(field, desc);
    }

    @Override
    public void build(GraphBuilder b) {
        // The turn (or year) the panel draws at its top left.
        b.addItem(ControlId.structural("esp-turn"), Ctl.line(() -> {
            MapOverlayEspionageMission o = overlay();
            return o == null ? "" : o.displayYearOrTurn();
        }));
        b.addItem(ControlId.structural("esp-title"), Ctl.line(this::title));
        b.addItem(ControlId.structural("esp-subtitle"), Ctl.line(() -> Game.t("NOTICE_ESPIONAGE_SUBTITLE")));
        ControlId first = null;
        for (int i = 0; i < rotp.model.tech.TechTree.NUM_CATEGORIES; i++) {
            final int cat = i;
            ControlId id = ControlId.structural(CompositeKey.of("esp", "cat", i));
            rotpa.core.graph.NodeVtable vt = Ctl.button(() -> label(cat), () -> overlay().canSelect(cat),
                    () -> choose(cat));
            vt.details = () -> techs(cat);
            if (first == null && overlay().canSelect(cat)) {
                first = id;
            }
            b.addItem(id, vt);
        }
        b.addItem(ControlId.structural("esp-footer"), Ctl.line(() -> Game.t("NOTICE_ESPIONAGE_FOOTER")));
        if (first != null) {
            b.setStart(first);
        }
    }

    private void choose(int cat) {
        final Object shown = subject();
        attempt(() -> {
            if (!showing() || subject() != shown) {
                return true;
            }
            Game.press(KeyEvent.VK_1 + cat);
            return !showing() || subject() != shown;
        });
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> offers = new ArrayList<KeyOffer>();
        for (int i = 0; i < rotp.model.tech.TechTree.NUM_CATEGORIES; i++) {
            final int cat = i;
            if (overlay() != null && overlay().canSelect(cat)) {
                offers.add(new KeyOffer("esp.digit" + i, String.valueOf(i + 1), label(cat), () -> choose(cat)));
            }
        }
        return offers;
    }
}
