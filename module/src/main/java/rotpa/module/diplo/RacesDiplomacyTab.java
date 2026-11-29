package rotpa.module.diplo;

import java.awt.Shape;
import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.model.empires.DiplomaticTreaty;
import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.game.GameSession;
import rotp.model.incidents.DiplomaticIncident;
import rotp.ui.BasePanel;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The Races screen's Diplomacy tab (RacesDiplomacyUI), for the player or for
 * another empire, as its paint code draws it: the base information (with the
 * leader rename and abilities buttons), the relations meter, the diplomatic
 * events, and the bureaus on the right (diplomats, counter-intelligence with
 * the security tax, intelligence; or another empire's diplomacy bureau with
 * the audience button, trade summary and foreign relations).
 */
final class RacesDiplomacyTab {
    private final RacesScreen screen;

    RacesDiplomacyTab(RacesScreen screen) {
        this.screen = screen;
    }

    private BasePanel panel() {
        return screen.tabPanel("diploPanel");
    }

    private NodeVtable box(Supplier<String> label, String field) {
        return Ctl.shapeButton(label, panel(), () -> Reflect.get(panel(), field),
                () -> Ctl.drawn(Reflect.<Shape>get(panel(), field)));
    }

    void build(GraphBuilder b) {
        Empire emp = screen.selected();
        Decl.line(b, "dip-name", () -> screen.selected().name());
        if (emp.isPlayer()) {
            buildPlayer(b);
        } else {
            buildAI(b, emp);
        }
    }

    private void buildPlayer(GraphBuilder b) {
        Empire pl = Game.player();
        Decl.line(b, "dip-home", () -> Ctl.join(Game.t("RACES_DIPLOMACY_HOMEWORLD"),
                pl.sv.knownName(pl.capitalSysId())));
        Decl.item(b, "dip-leader", leaderButton(() -> {
            String s = Game.t("TITLE_LEADERNAME", pl.labels().text("_nameTitle"), pl.leader().name());
            if (pl.isAIControlled()) {
                s += ", " + pl.leader().personality() + " " + pl.leader().objective();
            }
            return pl.replaceTokens(s, "alien");
        }));
        Decl.line(b, "dip-trade", () -> Ctl.join(Game.t("RACES_DIPLOMACY_CURRENT_TRADE"),
                Game.t("RACES_DIPLOMACY_TRADE_AMT", (int) pl.totalTradeIncome())));
        Decl.line(b, "dip-total", () -> Ctl.join(Game.t("RACES_DIPLOMACY_TOTAL_TRADE"),
                Game.t("RACES_DIPLOMACY_TRADE_AMT", pl.totalTradeTreaties())));
        Decl.item(b, "dip-abilities", box(() -> Game.t("RACES_DIPLOMACY_ABILITY"), "showAbilitiesBox"));

        Decl.section(b, "dip-events", () -> Game.t("RACES_DIPLOMACY_EVENT_TITLE"));
        Decl.lines(b, "dip-events", this::playerIncidents, Scroll.fields(this::panel, "incidentY", "incidentYMax"), panel(), "incidentListBox");
        Decl.end(b);

        Decl.section(b, "dip-bureau", () -> Game.t("RACES_DIPLOMACY_BUREAU"));
        Decl.line(b, "dip-bureau-desc", () -> Game.t("RACES_DIPLOMACY_BUREAU_DESC1"));
        Decl.line(b, "dip-known", () -> Ctl.join(Game.t("RACES_DIPLOMACY_KNOWN_EMPIRES"),
                String.valueOf(pl.contacts().size())));
        Decl.line(b, "dip-recalled", () -> {
            int recalls = 0;
            for (EmpireView v : pl.contacts()) {
                if (v.embassy().diplomatGone()) {
                    recalls++;
                }
            }
            return Ctl.join(Game.t("RACES_DIPLOMACY_RECALLED_DIPLOMAT"), String.valueOf(recalls));
        });
        Decl.item(b, "dip-manage-diplomats", box(() -> Game.t("RACES_DIPLOMACY_MANAGE_DIPLOMATS"),
                "manageDiplomatsBox"));
        Decl.end(b);

        Decl.section(b, "dip-counter", () -> Game.t("RACES_DIPLOMACY_COUNTER_BUREAU"));
        Decl.line(b, "dip-counter-desc", () -> Game.t("RACES_DIPLOMACY_COUNTER_DESC"));
        Decl.line(b, "dip-sec-bonus", () -> Ctl.join(Game.t("RACES_INTEL_SECURITY_BONUS"), securityBonus()));
        Decl.line(b, "dip-sec-spend", () -> Ctl.join(Game.t("RACES_INTEL_TOTAL_SPENDING"),
                Game.t("RACES_INTEL_SPENDING_ANNUAL", (int) cost("internalSecurityCost"))));
        Decl.line(b, "dip-counter-desc2", () -> Game.t("RACES_DIPLOMACY_COUNTER_DESC2"));
        Decl.item(b, "dip-sec-tax", slider(() -> Game.t("RACES_INTEL_SECURITY_TAX"),
                () -> Loc.get("ui", "races.bar", "value", Game.t("RACES_INTEL_PERCENT_AMT", (int) (pl.internalSecurityCostPct() * 100)), "fill", Math.round(pl.internalSecurityPct() * 100))));
        Decl.end(b);

        Decl.section(b, "dip-intel", () -> Game.t("RACES_INTEL_BUREAU_TITLE"));
        Decl.line(b, "dip-intel-desc", () -> Game.t("RACES_INTEL_BUREAU_DESC"));
        Decl.line(b, "dip-intel-spies", () -> Ctl.join(Game.t("RACES_INTEL_BUREAU_SPIES"),
                String.valueOf(pl.totalActiveSpies())));
        Decl.line(b, "dip-intel-spend", () -> {
            int amt = (int) cost("externalSpyingCost");
            return Ctl.join(Game.t("RACES_INTEL_BUREAU_SPENDING"), amt == 0
                    ? Game.t("RACES_INTEL_SECURITY_BONUS_NONE") : Game.t("RACES_INTEL_SPENDING_ANNUAL", amt));
        });
        Decl.item(b, "dip-manage-spies", box(() -> Game.t("RACES_INTEL_BUREAU_MANAGE"), "manageSpiesBox"));
        Decl.end(b);
    }

    static String securityBonus() {
        int amt = (int) (100 * Game.player().totalInternalSecurityPct());
        return amt == 0 ? Game.t("RACES_INTEL_SECURITY_BONUS_NONE")
                : Game.t("RACES_INTEL_SECURITY_BONUS_AMT", amt);
    }

    private float cost(String field) {
        Float f = Reflect.get(panel(), field);
        return f == null ? 0 : f;
    }

    // The leader line is the game's rename button (a StringDialog opens).
    // The click opens a modal dialog whose event loop must not run inside the
    // mod's key handling (the mod's pump would wait on it): it is posted.
    private NodeVtable leaderButton(Supplier<String> name) {
        NodeVtable vt = box(() -> Ctl.join(Game.t("RACES_DIPLOMACY_LEADER"), name.get()), "changeLeaderNameBox");
        NodeVtable.Click click = vt.onClick;
        vt.onClick = (button, mods) -> javax.swing.SwingUtilities.invokeLater(() -> click.click(button, mods));
        Runnable act = vt.onActivate;
        vt.onActivate = () -> javax.swing.SwingUtilities.invokeLater(act);
        return vt;
    }

    // A bar the game steps with its arrows (Shift+click: 5, Ctrl+click: 20).
    private NodeVtable slider(Supplier<String> label, Supplier<String> value) {
        NodeVtable vt = Ctl.stepper(label, value, (sign, large) -> Ctl.click(panel(),
                () -> Reflect.get(panel(), sign > 0 ? "buttonIncr" : "buttonDecr"), 1,
                large ? InputEvent.SHIFT_DOWN_MASK : 0));
        Ctl.atFields(vt, this::panel, "buttonDecr", "buttonIncr", "buttonSlider");
        rotpa.module.game.Sliders.withEnds(vt);
        return Ctl.hinted(vt, () -> Hints.of().add("races.hint.shift_arrows", Loc.get("ui", "races.hint.step5"))
                .lines());
    }

    // RacesDiplomacyUI.drawPlayerDiplomaticEvents: every contact's incidents
    // against the player that an action triggered, oldest first.
    private List<String> playerIncidents() {
        Empire pl = Game.player();
        List<DiplomaticIncident> incidents = new ArrayList<DiplomaticIncident>();
        List<Empire> who = new ArrayList<Empire>();
        for (EmpireView view : pl.contacts()) {
            for (DiplomaticIncident inc : view.otherView().embassy().allIncidents()) {
                if (inc.currentSeverity() != 0 && inc.triggeredByAction()) {
                    incidents.add(inc);
                    who.add(view.empireUncut());
                }
            }
        }
        List<Integer> order = new ArrayList<Integer>();
        for (int i = 0; i < incidents.size(); i++) {
            order.add(i);
        }
        order.sort((a, c) -> DiplomaticIncident.DATE.compare(incidents.get(a), incidents.get(c)));
        List<String> out = new ArrayList<String>();
        for (int i : order) {
            out.add(incident(incidents.get(i), who.get(i), true));
        }
        if (out.isEmpty()) {
            out.add(Loc.get("ui", "races.no_events"));
        }
        return out;
    }

    // One row as drawn: the turn (or year), the empire (the player's table
    // only: drawAIDiplomaticEvents has no empire column), the incident, its effect.
    private static String incident(DiplomaticIncident inc, Empire other, boolean raceColumn) {
        boolean year = GameSession.instance().options().displayYear();
        String when = Game.t(year ? "RACES_DIPLOMACY_EVENT_YEAR" : "RACES_DIPLOMACY_EVENT_TURN") + " "
                + (year ? inc.dateOccurred() : inc.turnOccurred());
        String effect = other.masksDiplomacy() ? null
                : Ctl.join(Game.t("RACES_DIPLOMACY_EVENT_EFFECT"),
                        rotp.ui.RotPUI.instance().fmt(inc.currentSeverity(), 1));
        List<String> parts = new ArrayList<String>();
        parts.add(when);
        if (raceColumn && other != null) {
            parts.add(other.raceName());
        }
        parts.add(inc.title() + ": " + inc.description());
        if (effect != null) {
            parts.add(effect);
        }
        return String.join(", ", parts);
    }

    private void buildAI(GraphBuilder b, Empire emp) {
        Empire pl = Game.player();
        EmpireView view = pl.viewForEmpire(emp.id);
        Decl.line(b, "dip-home", () -> Ctl.join(Game.t("RACES_DIPLOMACY_HOMEWORLD"),
                emp.sv.knownName(emp.capitalSysId())));
        Decl.item(b, "dip-leader", leaderButton(() -> emp.replaceTokens(
                Game.t("TITLE_LEADERNAME", emp.raceText("_nameTitle"), emp.leader().name()), "alien")));
        Decl.line(b, "dip-character", () -> Ctl.join(Game.t("RACES_DIPLOMACY_CHARACTER"),
                Game.t("LEADER_PERSONALITY_FORMAT", emp.leader().personality(), emp.leader().objective())));
        Decl.line(b, "dip-status", () -> Ctl.join(Game.t("RACES_DIPLOMACY_STATUS"),
                RacesScreen.treatyLine(view.embassy().treaty())));
        if (emp.lastCouncilVoteEmpId() != Empire.NULL_ID) {
            Decl.line(b, "dip-vote", () -> {
                int last = emp.lastCouncilVoteEmpId();
                String s = last == Empire.ABSTAIN_ID ? Game.t("RACES_DIPLOMACY_ABSTAIN")
                        : last == pl.id ? Game.t("RACES_DIPLOMACY_VOTE_FOR_PLAYER")
                        : GameSession.instance().galaxy().empire(last).name();
                return Ctl.join(Game.t("RACES_DIPLOMACY_LAST_VOTE"), s);
            });
        }
        if (GameSession.instance().options().allowSpeciesDetails()) {
            Decl.item(b, "dip-abilities", box(() -> Game.t("RACES_DIPLOMACY_ABILITY"), "showAbilitiesBox"));
        }
        Decl.line(b, "dip-relations", () -> {
            String meter = Game.t("RACES_DIPLOMACY_RELATIONS_METER");
            if (emp.masksDiplomacy()) {
                return Ctl.join(meter, emp.replaceTokens(Game.t("RACES_DIPLOMACY_RELATIONS_UNKNOWN"), "alien"));
            }
            return Ctl.join(meter, RacesScreen.relations(view));
        });

        Decl.section(b, "dip-events", () -> Game.t("RACES_DIPLOMACY_EVENT_TITLE"));
        Decl.lines(b, "dip-events", () -> aiIncidents(screen.selected()), Scroll.fields(this::panel, "incidentY", "incidentYMax"), panel(), "incidentListBox");
        Decl.end(b);

        Decl.section(b, "dip-bureau", () -> Game.t("RACES_DIPLOMACY_BUREAU"));
        Decl.line(b, "dip-bureau-desc", () -> {
            if (view.embassy().finalWar()) {
                return Game.t("RACES_DIPLOMACY_BUREAU_DESC_FINAL");
            }
            if (!view.inEconomicRange()) {
                return Game.t("RACES_DIPLOMACY_BUREAU_DESC_RANGE");
            }
            return emp.replaceTokens(Game.t("RACES_DIPLOMACY_BUREAU_DESC"), "alien");
        });
        if (!view.embassy().finalWar() && view.inEconomicRange()) {
            BooleanSupplier can = () -> view.diplomats() || view.embassy().diplomatGone();
            Decl.item(b, "dip-audience", Ctl.shapeButton(() -> view.embassy().diplomatGone()
                    ? Game.t("RACES_DIPLOMACY_CONTACT") : Game.t("RACES_DIPLOMACY_AUDIENCE"),
                    panel(), () -> Reflect.get(panel(), "embassyBox"),
                    () -> can.getAsBoolean() && Ctl.drawn(Reflect.<Shape>get(panel(), "embassyBox"))));
        }
        Decl.end(b);

        Decl.section(b, "dip-trade-summary", () -> Game.t("RACES_DIPLOMACY_TRADE_SUMMARY"));
        Decl.line(b, "dip-trade-desc", () -> {
            if (view.embassy().finalWar()) {
                return Game.t("RACES_DIPLOMACY_TRADE_DESC_FINAL");
            }
            if (!view.inEconomicRange()) {
                return Game.t("RACES_DIPLOMACY_TRADE_DESC_RANGE");
            }
            return emp.replaceTokens(Game.t("RACES_DIPLOMACY_TRADE_DESC"), "alien");
        });
        Decl.line(b, "dip-trade-treaty", () -> {
            String label = Game.t("RACES_DIPLOMACY_TRADE_TREATY");
            if (pl.diplomatAI().canOfferTradeTreaty(emp)) {
                label += "*";
            }
            return Ctl.join(label, Game.t("RACES_DIPLOMACY_TRADE_AMT", view.trade().level()));
        });
        Decl.line(b, "dip-trade-profit", () -> Ctl.join(Game.t("RACES_DIPLOMACY_CURRENT_TRADE"),
                Game.t("RACES_DIPLOMACY_TRADE_AMT", (int) view.trade().profit())));
        Decl.end(b);

        Decl.section(b, "dip-foreign", () -> Game.t("RACES_DIPLOMACY_FOREIGN_RELATIONS"));
        Decl.line(b, "dip-foreign-desc", () -> emp.replaceTokens(Game.t(view.inEconomicRange()
                ? "RACES_DIPLOMACY_FOREIGN_DESC" : "RACES_DIPLOMACY_FOREIGN_RANGE"), "alien"));
        if (view.inEconomicRange()) {
            Decl.lines(b, "dip-foreign", () -> foreign(screen.selected()), Scroll.fields(this::panel, "relationsY", "relationsYMax"), panel(), "relationsListBox");
        }
        Decl.end(b);
    }

    private static List<String> aiIncidents(Empire emp) {
        EmpireView view = Game.player().viewForEmpire(emp.id);
        List<DiplomaticIncident> incidents = new ArrayList<DiplomaticIncident>();
        for (DiplomaticIncident inc : view.otherView().embassy().allIncidents()) {
            if (inc.currentSeverity() != 0) {
                incidents.add(inc);
            }
        }
        Collections.sort(incidents, DiplomaticIncident.DATE);
        List<String> out = new ArrayList<String>();
        for (DiplomaticIncident inc : incidents) {
            out.add(incident(inc, emp, false));
        }
        if (out.isEmpty()) {
            out.add(Loc.get("ui", "races.no_events"));
        }
        return out;
    }

    // drawAIForeignRelations: the empire's contacts in range and their treaties with it.
    private static List<String> foreign(Empire emp) {
        List<EmpireView> contacts = emp.contacts();
        Collections.sort(contacts, EmpireView.PLAYER_LIST_ORDER);
        List<String> out = new ArrayList<String>();
        for (EmpireView c : contacts) {
            if (c.inEconomicRange()) {
                DiplomaticTreaty treaty = c.embassy().treaty();
                String s = treaty.status(Game.player());
                if (treaty.isPeace() && GameSession.instance().options().isColdWarMode()) {
                    s += " " + Game.t("RACES_COLD_WAR");
                }
                out.add(Ctl.join(c.raceName(), s));
            }
        }
        return out;
    }
}
