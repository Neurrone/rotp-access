package rotpa.module.diplo;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.empires.SabotageMission;
import rotp.model.empires.SpyReport;
import rotp.model.tech.TechLibrary;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.MapOverlaySpies;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Speech;
import rotpa.module.game.Reflect;

/**
 * The spy report (MapOverlaySpies, outside the turn: Shift+S, the spy alert,
 * the spy icon): the empires with spy activity this turn as the game's tabs,
 * the selected empire's report as the game words it, and the Threaten,
 * Manage spies and Close buttons, each running the overlay's own method (its
 * keys T, M and C do the same).
 */
final class SpyReportScreen extends NoticeScreen {
    SpyReportScreen() {
        super(MainUI.class);
    }

    @Override
    public String key() {
        return "spy-report";
    }

    @Override
    public int layer() {
        return 20;
    }

    private MapOverlaySpies overlay() {
        MainUI main = (MainUI) panel();
        return main != null && main.overlay() instanceof MapOverlaySpies ? (MapOverlaySpies) main.overlay() : null;
    }

    private Empire selected() {
        return Reflect.get(overlay(), "selectedEmpire");
    }

    private List<Empire> empires() {
        List<Empire> e = Reflect.get(overlay(), "empires");
        return e == null ? Collections.<Empire>emptyList() : e;
    }

    @Override
    protected boolean showing() {
        MapOverlaySpies o = overlay();
        return o != null && o.drawSprites();
    }

    @Override
    protected Object subject() {
        return overlay();
    }

    @Override
    protected String noticeText() {
        List<String> parts = new ArrayList<String>();
        parts.add(Game.t("NOTICE_SPIES_TITLE"));
        Empire e = selected();
        if (e == null) {
            parts.add(Game.t("NOTICE_SPIES_NO_ACTIVITY"));
        } else {
            parts.add(e.name());
            parts.addAll(report(e));
        }
        return Game.sentences(parts);
    }

    // MapOverlaySpies.paintOverMap: the selected empire's report lines.
    static List<String> report(Empire emp) {
        Empire pl = Game.player();
        List<String> out = new ArrayList<String>();
        EmpireView v = pl.viewForEmpire(emp.id);
        out.add(v.embassy().treatyStatus());
        SpyReport rpt = v.spies().report();
        if (rpt.spiesLost() > 0) {
            String desc = emp.replaceTokens(Game.t("NOTICE_SPIES_LOST_DESC", rpt.spiesLost()), "alien");
            if (rpt.confessedMission() != null) {
                switch (rpt.confessedMission()) {
                    case SABOTAGE:
                        desc = desc + " " + Game.t("NOTICE_SPIES_LOST_CONFESSED");
                        break;
                    case ESPIONAGE:
                        desc = desc + " " + Game.t("NOTICE_SPIES_LOST_CONFESSED2");
                        break;
                    case HIDE:
                        if (emp.leader().isXenophobic()) {
                            desc = desc + " " + Game.t("NOTICE_SPIES_LOST_CONFESSED3");
                        }
                        break;
                    default:
                        break;
                }
            }
            out.add(desc);
        }
        if (rpt.spiesCaptured() > 0) {
            SpyReport theirs = v.otherView().spies().report();
            String desc = emp.replaceTokens(Game.t("NOTICE_SPIES_CAUGHT_DESC", rpt.spiesCaptured()), "alien");
            if (theirs.confessedMission() != null) {
                switch (theirs.confessedMission()) {
                    case SABOTAGE:
                        desc = desc + " " + Game.t("NOTICE_SPIES_CAUGHT_CONFESSED");
                        break;
                    case ESPIONAGE:
                        desc = desc + " " + Game.t("NOTICE_SPIES_CAUGHT_CONFESSED2");
                        break;
                    default:
                        break;
                }
            }
            out.add(desc);
        }
        if (rpt.sabotageCount() > 0) {
            String sys = pl.sv.knownName(rpt.sabotageSystem());
            String count = String.valueOf(rpt.sabotageCount());
            switch (rpt.sabotageMission()) {
                case SabotageMission.BASES:
                    out.add(Game.t("NOTICE_SPIES_SABOTAGE_BASES", count, sys));
                    break;
                case SabotageMission.FACTORIES:
                    out.add(Game.t("NOTICE_SPIES_SABOTAGE_FACTORIES", count, sys));
                    break;
                case SabotageMission.REBELLION:
                    out.add(Game.t("NOTICE_SPIES_SABOTAGE_REBELS", count, sys));
                    break;
                default:
                    break;
            }
        }
        if (rpt.stolenTech() != null) {
            String desc = emp.replaceTokens(
                    Game.t("NOTICE_SPIES_ESPIONAGE", TechLibrary.current().tech(rpt.stolenTech()).name()), "alien");
            Empire framed = rpt.framedEmpire();
            if (framed != null) {
                desc = framed.replaceTokens(desc + " " + Game.t("NOTICE_SPIES_ESPIONAGE_FRAME"), "framed");
            }
            out.add(desc);
        }
        if (rpt.wasFramed()) {
            out.add(emp.replaceTokens(Game.t("NOTICE_SPIES_FRAMED"), "alien"));
        }
        if (!rpt.techsLearned().isEmpty()) {
            List<String> names = new ArrayList<String>();
            for (String id : rpt.techsLearned()) {
                names.add(TechLibrary.current().tech(id).name());
            }
            Collections.sort(names);
            String list = names.get(0);
            for (int i = 1; i < names.size(); i++) {
                list = Game.t("NOTICE_SPIES_MULTIPLE_TECHS", list, names.get(i));
            }
            out.add(emp.replaceTokens(Game.t("NOTICE_SPIES_LEARNED_TECH", list), "alien"));
        }
        return out;
    }

    @Override
    public void build(GraphBuilder b) {
        b.beginStop("report");
        // The turn (or year) the report draws above its title.
        b.addItem(ControlId.structural("spy-turn"), Ctl.line(() -> overlay().displayYearOrTurn()));
        b.addItem(ControlId.structural("spy-title"), Ctl.line(() -> Game.t("NOTICE_SPIES_TITLE")));
        Empire sel = selected();
        if (sel == null) {
            b.addItem(ControlId.structural("spy-none"), Ctl.line(() -> Game.t("NOTICE_SPIES_NO_ACTIVITY")));
        } else {
            b.addItem(ControlId.structural("spy-name"), Ctl.line(() -> selected().name()));
            List<String> lines = report(sel);
            for (int i = 0; i < lines.size(); i++) {
                final int n = i;
                b.addItem(ControlId.structural(CompositeKey.of("spy", "line", i)), Ctl.line(() -> {
                    List<String> now = selected() == null ? Collections.<String>emptyList() : report(selected());
                    return n < now.size() ? now.get(n) : "";
                }));
            }
        }

        b.beginStop("buttons");
        if (sel != null && Game.player().diplomatAI().canThreaten(sel)) {
            b.addItem(ControlId.structural("spy-threaten"),
                    spot(Ctl.button(() -> Game.t("NOTICE_SPIES_THREATEN"), null, () -> overlay().threaten()),
                            "threatenButton"));
        }
        if (sel != null) {
            b.addItem(ControlId.structural("spy-manage"),
                    spot(Ctl.button(() -> Game.t("NOTICE_SPIES_MANAGE"), null, () -> overlay().manageSpies()),
                            "intelButton"));
        }
        b.addItem(ControlId.structural("spy-close"),
                spot(Ctl.button(() -> Game.t("NOTICE_SPIES_CLOSE"), null, () -> overlay().advanceMap()),
                        "closeButton"));

        List<Empire> emps = empires();
        // The report draws a tab per empire, even a lone one.
        if (!emps.isEmpty()) {
            b.beginStop("empires");
            for (final Empire e : emps) {
                // A tab, as the game draws them: moving onto one shows its
                // report (selection follows focus, as on every tab row), which
                // is then read after the tab's name.
                NodeVtable vt = new NodeVtable();
                vt.controlType = rotpa.core.graph.ControlTypes.TAB;
                vt.announcements = new ArrayList<NodeAnnouncement>(java.util.Arrays.asList(
                        new NodeAnnouncement(e::raceName, false, AnnouncementKinds.LABEL)));
                vt.searchText = e::raceName;
                vt.selected = () -> selected() == e;
                vt.onActivate = () -> {
                    if (selected() != e) {
                        overlay().selectEmpire(e);
                        Speech.queue(Game.sentences(report(e)));
                    }
                };
                // Where the game drew this empire's tab (its tabs follow the empire list).
                final int index = emps.indexOf(e);
                vt.hotspot = new rotpa.module.game.Hotspot(rotp.ui.RotPUI.instance().mainUI().map(), () -> {
                    List<?> tabs = Reflect.get(overlay(), "tabs");
                    Object t = tabs != null && index < tabs.size() ? tabs.get(index) : null;
                    java.awt.Rectangle r = t instanceof rotp.model.Sprite ? ((rotp.model.Sprite) t).getBox() : null;
                    return r == null || r.width <= 0 ? null : new java.awt.Rectangle(r);
                });
                b.addItem(ControlId.referenced(e, CompositeKey.of("spy", "tab", e.id)), vt);
            }
        }
        // The side panel and the button bar stay live beside the report.
        rotpa.module.map.MapChrome.under(b);
    }

    // A button the report draws as a map sprite, where it drew it.
    private NodeVtable spot(NodeVtable vt, final String field) {
        rotp.ui.main.MainUI main = rotp.ui.RotPUI.instance().mainUI();
        vt.hotspot = new rotpa.module.game.Hotspot(main.map(), () -> {
            rotp.model.Sprite s = Reflect.get(overlay(), field);
            return s == null || s.getBox() == null || s.getBox().width <= 0 ? null
                    : new java.awt.Rectangle(s.getBox());
        });
        return vt;
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> offers = new ArrayList<KeyOffer>();
        if (selected() != null) {
            offers.add(new KeyOffer("spy.m", "M", Game.t("NOTICE_SPIES_MANAGE"), () -> Game.press(KeyEvent.VK_M)));
            if (Game.player().diplomatAI().canThreaten(selected())) {
                offers.add(new KeyOffer("spy.t", "T", Game.t("NOTICE_SPIES_THREATEN"),
                        () -> Game.press(KeyEvent.VK_T)));
            }
        }
        offers.add(new KeyOffer("spy.c", "C", Game.t("NOTICE_SPIES_CLOSE"), () -> Game.press(KeyEvent.VK_C)));
        return offers;
    }
}
