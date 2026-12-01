package rotpa.module.diplo;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.empires.SabotageMission;
import rotp.model.empires.SpyNetwork.Sabotage;
import rotp.model.galaxy.StarSystem;
import rotp.model.game.GameSession;
import rotp.ui.races.SabotageUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Speech;
import rotpa.module.game.Reflect;

/**
 * A sabotage mission (SabotageUI): first the target choice (the target
 * empire's systems the game lets the player pick on its map, the chosen
 * system's data, the prompt or the treaty warning, and the four missions with
 * the game's availability), then the result. A system is picked as a click on
 * its star would pick it; a mission is the game's own digit key, sent only
 * when the game shows the mission as available. The result's continue is the
 * game's Escape, which ends the screen and resumes the turn.
 */
final class SabotageScreen extends NoticeScreen {
    private static final int REQUEST_MISSION = 1;
    private static final int SHOW_RESULTS = 3;

    SabotageScreen() {
        super(SabotageUI.class);
    }

    @Override
    public String key() {
        return "sabotage";
    }

    private SabotageUI ui() {
        return (SabotageUI) panel();
    }

    private int state() {
        Integer s = Reflect.get(ui(), "currentState");
        return s == null ? 0 : s;
    }

    private SabotageMission mission() {
        return Reflect.get(ui(), "mission");
    }

    private Sabotage reportAction() {
        return Reflect.get(ui(), "reportAction");
    }

    private Empire target() {
        return reportAction() != null ? Reflect.get(ui(), "reportTarget") : mission().target();
    }

    @Override
    protected boolean showing() {
        Boolean exited = Reflect.get(ui(), "exited");
        return (mission() != null || reportAction() != null) && (exited == null || !exited);
    }

    private Object lastMission;
    private int lastState;
    private Object lastSubject = new Object();

    @Override
    protected Object subject() {
        Object m = mission() != null ? mission() : reportAction();
        int s = state() == SHOW_RESULTS ? SHOW_RESULTS : REQUEST_MISSION;
        if (m != lastMission || s != lastState) {
            lastMission = m;
            lastState = s;
            lastSubject = new Object();
        }
        return lastSubject;
    }

    @Override
    protected String noticeText() {
        if (state() == REQUEST_MISSION) {
            List<String> parts = new ArrayList<String>();
            parts.add(target().replaceTokens(Game.t("SABOTAGE_TITLE"), "alien"));
            parts.add(Game.t("SABOTAGE_SELECT_TARGET"));
            parts.add(systemName(ui().systemToDisplay()));
            parts.add(prompt());
            return Game.sentences(parts);
        }
        return state() == SHOW_RESULTS ? result() : null;
    }

    // A target as the sabotage map labels its star.
    private static String mapName(StarSystem sys) {
        return rotpa.module.map.MapText.systemName(sys);
    }

    private static String systemName(StarSystem sys) {
        return Game.player().sv.descriptiveName(sys.id);
    }

    private boolean treatyBreak() {
        Empire pl = Game.player();
        return pl.pactWith(mission().target().id) || pl.alliedWith(mission().target().id);
    }

    private String prompt() {
        String p = treatyBreak() ? Game.t("SABOTAGE_WARNING")
                : Game.t("SABOTAGE_PROMPT", ui().systemToDisplay().name());
        return mission().target().replaceTokens(p, "alien");
    }

    // SabotageResultPanel's message (shown once the animation has played).
    private String result() {
        Sabotage report = reportAction();
        boolean factories = report == null ? mission().isDestroyFactories() : report == Sabotage.FACTORIES;
        boolean bases = report == null ? mission().isDestroyBases() : report == Sabotage.MISSILES;
        Integer amount = Reflect.get(ui(), "reportAmount");
        if (factories) {
            return Game.t("SABOTAGE_FACTORIES_RESULT", report == null ? mission().factoriesDestroyed() : amount);
        }
        if (bases) {
            return Game.t("SABOTAGE_BASES_RESULT", report == null ? mission().missileBasesDestroyed() : amount);
        }
        Boolean rebellion = Reflect.get(ui(), "inRebellion");
        if (rebellion != null && rebellion) {
            return Game.t("SABOTAGE_REBELS_REVOLT");
        }
        StarSystem sys = report == null ? ui().systemToDisplay() : Reflect.get(ui(), "reportSystem");
        int pct = sys.colony() == null ? 0 : (int) (sys.colony().rebellionPct() * 100);
        return Game.t("SABOTAGE_REBELS_TOTAL", report == null ? mission().rebelsIncited() : amount, pct);
    }

    // SabotageUI's TitlePanel: the chosen system's name and spied data.
    private List<String> systemData() {
        List<String> out = new ArrayList<String>();
        StarSystem sys = ui().systemToDisplay();
        Empire pl = Game.player();
        int id = sys.id;
        if (pl.sv.empire(id) == null) {
            return out; // TitlePanel draws nothing for a system it does not know the owner of
        }
        out.add(pl.sv.descriptiveName(id));
        boolean spied = pl.sv.isSpied(id);
        String unknown = Game.t("RACES_UNKNOWN_DATA");
        out.add(Ctl.join(Game.t("MAIN_COLONY_POPULATION"), spied ? String.valueOf(pl.sv.population(id)) : unknown));
        out.add(Ctl.join(Game.t("MAIN_COLONY_FACTORIES"), spied ? String.valueOf(pl.sv.factories(id)) : unknown));
        out.add(Ctl.join(Game.t("MAIN_COLONY_SHIELD"), spied ? String.valueOf(pl.sv.shieldLevel(id)) : unknown));
        out.add(Ctl.join(Game.t("MAIN_COLONY_BASES"), spied ? String.valueOf(pl.sv.bases(id)) : unknown));
        out.add(pl.sv.isScouted(id) ? Game.t(pl.sv.planetType(id).description(pl)) : Game.t(sys.starType().description()));
        return out;
    }

    // The target empire's systems a click on the game's map would choose
    // (SabotageUI's map takes a star of the target empire), as the player's
    // map shows them owned by it.
    private List<StarSystem> targets() {
        List<StarSystem> out = new ArrayList<StarSystem>();
        Empire pl = Game.player();
        Empire t = mission().target();
        for (StarSystem sys : GameSession.instance().galaxy().starSystems()) {
            if (sys.empire() == t && pl.sv.empire(sys.id) == t) {
                out.add(sys);
            }
        }
        out.sort((a, b) -> mapName(a).compareToIgnoreCase(mapName(b)));
        return out;
    }

    private void pick(StarSystem sys) {
        if (sys.empire() != mission().target()) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        // GalaxyMapPane.clickingOnSprite: the star becomes the clicked sprite.
        GameSession.var("SABOTAGEUI_CLICKED_SPRITE", sys);
        ui().repaint();
        Speech.say(Game.sentences(systemData()) + ". " + prompt());
    }

    @Override
    public void build(GraphBuilder b) {
        if (state() == REQUEST_MISSION && mission() != null) {
            buildRequest(b);
            return;
        }
        // The animation, then the result: the game's Escape skips the one
        // and closes the other (SabotageUI.keyPressed).
        if (state() == SHOW_RESULTS) {
            b.addItem(ControlId.structural("sab-result"), Ctl.line(this::result));
        }
        ControlId cont = ControlId.structural(CompositeKey.of("sab-continue", state()));
        java.util.function.Supplier<String> note = () -> Game.t(state() == SHOW_RESULTS ? "CLICK_CONTINUE" : "CLICK_SKIP");
        rotpa.core.graph.NodeVtable go = Ctl.button(note, null, () -> Game.press(KeyEvent.VK_ESCAPE));
        // The game's click-to-continue note at the foot (a click anywhere does it).
        go.hotspot = rotpa.module.game.DrawnText.spot(note);
        b.addItem(cont, go);
        b.setStart(cont);
    }

    private void buildRequest(GraphBuilder b) {
        b.beginStop("missions");
        b.addItem(ControlId.structural("sab-prompt"), Ctl.line(this::prompt));
        Empire pl = Game.player();
        ControlId first = mission("SABOTAGE_BUTTON_FACTORIES", 0, () -> pl.sv.canSabotageFactories(sysId()), b);
        mission("SABOTAGE_BUTTON_BASES", 1, () -> pl.sv.canSabotageBases(sysId()), b);
        mission("SABOTAGE_BUTTON_REBELLION", 2, () -> pl.sv.canInciteRebellion(sysId()), b);
        mission("SABOTAGE_BUTTON_NO_ACTION", 3, null, b);
        b.setStart(first);

        b.beginStop("system");
        // The picture at the top (SystemGraphicPane): the star's name and what it
        // writes beside the planet; hovering the planet or star changes the detail text.
        rotpa.core.graph.NodeVtable head = Ctl.line(() -> rotpa.module.map.MapText.system(ui().systemToDisplay()));
        final java.awt.Component pic = rotpa.module.game.GameControls.find(ui(), rotp.ui.main.SystemGraphicPane.class);
        if (pic != null) {
            head.hotspot = new rotpa.module.game.Hotspot(pic, () -> {
                java.awt.Shape a = Reflect.get(pic, "starCircle");
                java.awt.Shape c = Reflect.get(pic, "planetCircle");
                return a == null || c == null ? null : a.getBounds().union(c.getBounds());
            });
        }
        b.addItem(ControlId.structural("sab-head"), head);
        List<String> data = systemData();
        for (int i = 0; i < data.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("sab", "data", i)), Ctl.line(() -> {
                List<String> now = systemData();
                return n < now.size() ? now.get(n) : "";
            }));
        }

        b.beginStop("targets");
        b.pushContext(Game.t("SABOTAGE_SELECT_TARGET"), Loc.get("ui", "role.list"));
        for (final StarSystem sys : targets()) {
            // One target of the game's choice of one: radio buttons, the chosen one "selected".
            rotpa.core.graph.NodeVtable vt = Ctl.button(() -> mapName(sys), null, () -> pick(sys));
            vt.controlType = rotpa.core.graph.ControlTypes.RADIO;
            vt.announcements = new ArrayList<rotpa.core.graph.NodeAnnouncement>(vt.announcements);
            vt.announcements.add(new rotpa.core.graph.NodeAnnouncement(
                    () -> ui().systemToDisplay() == sys ? Loc.get("ui", "state.selected") : null, true,
                    rotpa.core.graph.AnnouncementKinds.SELECTED));
            // The star on the sabotage map, as far out as the game takes a click on it
            // (StarSystem.isSelectableAt).
            vt.hotspot = new rotpa.module.game.Hotspot(map(), () -> {
                rotp.ui.main.GalaxyMapPanel m = map();
                if (m == null) {
                    return null;
                }
                int r = Math.max(rotp.ui.BasePanel.s2, (int) m.scale(m.parent().systemClickRadius()));
                return new java.awt.Rectangle(m.mapX(sys.x()) - r, m.mapY(sys.y()) - r, 2 * r, 2 * r);
            });
            b.addItem(ControlId.referenced(sys, CompositeKey.of("sab", "sys", sys.id)), vt);
        }
        b.popContext();
    }

    private rotp.ui.main.GalaxyMapPanel map() {
        return ui() == null ? null : Reflect.get(ui(), "map");
    }

    private int sysId() {
        return ui().systemToDisplay().id;
    }

    private ControlId mission(String label, int n, java.util.function.BooleanSupplier enabled, GraphBuilder b) {
        ControlId id = ControlId.structural(CompositeKey.of("sab", "mission", n));
        String[] boxes = {"factoriesBox", "basesBox", "rebellionBox", "noActionBox"};
        b.addItem(id, Ctl.atFields(Ctl.button(() -> Loc.get("ui", "diplo.reply", "n", n + 1, "reply", Game.t(label)),
                enabled, () -> Game.press(KeyEvent.VK_1 + n)), () -> Reflect.get(ui(), "spyButtonsPanel"), boxes[n]));
        return id;
    }

    @Override
    public Object initialFocusStop() {
        return state() == REQUEST_MISSION ? "missions" : null;
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> offers = new ArrayList<KeyOffer>();
        if (state() == REQUEST_MISSION) {
            String[] labels = {"SABOTAGE_BUTTON_FACTORIES", "SABOTAGE_BUTTON_BASES", "SABOTAGE_BUTTON_REBELLION",
                    "SABOTAGE_BUTTON_NO_ACTION"};
            Empire pl = Game.player();
            boolean[] can = {pl.sv.canSabotageFactories(sysId()), pl.sv.canSabotageBases(sysId()),
                    pl.sv.canInciteRebellion(sysId()), true};
            for (int i = 0; i < 4; i++) {
                final int n = i;
                if (can[i]) {
                    offers.add(new KeyOffer("sab.digit" + i, String.valueOf(i + 1), Game.t(labels[i]),
                            () -> Game.press(KeyEvent.VK_1 + n)));
                }
            }
        }
        return offers;
    }
}
