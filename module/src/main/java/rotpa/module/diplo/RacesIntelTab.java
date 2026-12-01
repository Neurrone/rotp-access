package rotpa.module.diplo;

import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.empires.DiplomaticEmbassy;
import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.empires.SpyNetwork;
import rotp.model.game.GovernorOptions;
import rotp.model.tech.TechCategory;
import rotp.model.tech.TechLibrary;
import rotp.ui.BasePanel;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The Races screen's Intelligence tab (RacesIntelligenceUI). For the player:
 * counter-intelligence (security bonus, spending, the security tax bar), the
 * intelligence bureau with its manage-spies button, and the six fields' lists
 * of techs others know and the player does not, each with who knows it. For
 * another empire: the report age, the spy network (its target count stepped
 * with the game's arrows), the spending bar, the governor's instruction, the
 * spy orders (mission stepped with the game's arrows), and the six fields'
 * known techs. The lists are the game's own (computed when the tab opened),
 * every tech marked as the game colours it (obsolete, stealable).
 */
final class RacesIntelTab {
    private final RacesScreen screen;

    RacesIntelTab(RacesScreen screen) {
        this.screen = screen;
    }

    private BasePanel panel() {
        return screen.tabPanel("intelPanel");
    }

    private NodeVtable arrows(Supplier<String> label, Supplier<String> value, String decr, String incr) {
        NodeVtable vt = Ctl.stepper(label, value, (sign, large) -> Ctl.click(panel(),
                () -> Reflect.get(panel(), sign > 0 ? incr : decr), 1, large ? InputEvent.SHIFT_DOWN_MASK : 0));
        String box = "buttonDecr".equals(decr) ? "buttonSlider" : "missionDecr".equals(decr) ? "spyMissionBox"
                : "maxSpyBox";
        return Ctl.atFields(vt, this::panel, decr, incr, box);
    }

    private NodeVtable bar(Supplier<String> label, Supplier<String> value) {
        NodeVtable vt = rotpa.module.game.Sliders.withEnds(arrows(label, value, "buttonDecr", "buttonIncr"));
        return Ctl.hinted(vt, () -> Hints.of().add("races.hint.shift_arrows", Loc.get("ui", "races.hint.step5"))
                .lines());
    }

    void build(GraphBuilder b) {
        Empire emp = screen.selected();
        if (emp.isPlayer()) {
            buildPlayer(b);
        } else {
            buildAI(b, emp);
        }
    }

    private void buildPlayer(GraphBuilder b) {
        Empire pl = Game.player();
        Decl.section(b, "int-counter", () -> Game.t("RACES_COUNTER_INTEL_TITLE"));
        Decl.line(b, "int-bonus", () -> Ctl.join(Game.t("RACES_INTEL_SECURITY_BONUS"),
                RacesDiplomacyTab.securityBonus()));
        Decl.line(b, "int-spend", () -> {
            Float cost = Reflect.get(panel(), "internalSecurityCost");
            return Ctl.join(Game.t("RACES_INTEL_TOTAL_SPENDING"),
                    Game.t("RACES_INTEL_SPENDING_ANNUAL", cost == null ? 0 : (int) (float) cost));
        });
        Decl.item(b, "int-tax", bar(() -> Game.t("RACES_INTEL_SECURITY_TAX"),
                () -> Loc.get("ui", "races.bar", "value", Game.t("RACES_INTEL_PERCENT_AMT", pl.internalSecurity()),
                        "fill", Math.round(pl.internalSecurityPct() * 100))));
        Decl.line(b, "int-tax-desc", () -> {
            String desc = Game.t("RACES_INTEL_TAX_DESC");
            return pl.inRangeOfAnyEmpire() ? desc : desc + " " + Game.t("RACES_INTEL_TAX_OUT_OF_RANGE");
        });
        Decl.end(b);

        Decl.section(b, "int-bureau", () -> Game.t("RACES_INTEL_BUREAU_TITLE"));
        Decl.line(b, "int-bureau-desc", () -> Game.t("RACES_INTEL_BUREAU_DESC"));
        Decl.line(b, "int-spies", () -> Ctl.join(Game.t("RACES_INTEL_BUREAU_SPIES"),
                String.valueOf(pl.totalActiveSpies())));
        Decl.line(b, "int-spying", () -> {
            Float c = Reflect.get(panel(), "externalSpyingCost");
            int amt = c == null ? 0 : (int) (float) c;
            return Ctl.join(Game.t("RACES_INTEL_BUREAU_SPENDING"), amt == 0
                    ? Game.t("RACES_INTEL_SECURITY_BONUS_NONE") : Game.t("RACES_INTEL_SPENDING_ANNUAL", amt));
        });
        Decl.item(b, "int-manage", Ctl.shapeButton(() -> Game.t("RACES_INTEL_BUREAU_MANAGE"), panel(),
                () -> Reflect.get(panel(), "manageSpiesBox"), null));
        Decl.end(b);

        techSections(b, pl, true);
    }

    private void buildAI(GraphBuilder b, Empire emp) {
        EmpireView view = Game.player().viewForEmpire(emp.id);
        Decl.section(b, "int-title", () -> screen.selected().replaceTokens(Game.t("RACES_INTEL_TITLE"), "alien"));
        Decl.line(b, "int-age", () -> {
            int age = view.spies().reportAge();
            String s = age < 0 ? Game.t("RACES_INTEL_NO_DATA") : age == 0 ? Game.t("RACES_INTEL_CURRENT")
                    : Game.t("RACES_INTEL_YEARS", age);
            return Ctl.join(Game.t("RACES_INTEL_REPORT_AGE"), s);
        });
        Supplier<String> network = () -> {
            int num = view.spies().numActiveSpies();
            int max = view.spies().maxSpies();
            return num == max ? String.valueOf(num) : Game.t("RACES_INTEL_SPIES", num, max);
        };
        if (!view.embassy().unity()) {
            Decl.item(b, "int-network", rotpa.module.game.Sliders.withEnds(arrows(
                    () -> Game.t("RACES_INTEL_SPY_NETWORK"), network, "spyMaxDecr", "spyMaxIncr")));
            Decl.item(b, "int-spending", bar(() -> Game.t("RACES_INTEL_SPENDING"), () -> {
                Float c = Reflect.get(panel(), "externalSpyingCost");
                return Loc.get("ui", "races.spending", "expected", view.spies().newSpiesExpected(),
                        "cost", Game.t("RACES_INTEL_SPENDING_ANNUAL", c == null ? 0 : (int) (float) c), "fill", Math.round(view.spies().allocationPct() * 100));
            }));
        } else {
            Decl.line(b, "int-network", () -> Ctl.join(Game.t("RACES_INTEL_SPY_NETWORK"), network.get()));
            Decl.line(b, "int-spending", () -> Ctl.join(Game.t("RACES_INTEL_SPENDING"),
                    view.spies().newSpiesExpected()));
        }
        Decl.line(b, "int-spend-desc", () -> {
            float spyMod = Game.player().spySpendingModifier();
            if (view.embassy().unity()) {
                return Game.t("RACES_INTEL_SPENDING_DESC_UNITY");
            }
            if (!view.inEconomicRange()) {
                return Game.t("RACES_INTEL_SPENDING_RANGE");
            }
            if (spyMod < 1) {
                return Game.t("RACES_INTEL_SPENDING_CAPPED", (int) Math.ceil((1 - spyMod) * 100));
            }
            return Game.t("RACES_INTEL_SPENDING_DESC");
        });
        if (governorShown(view)) {
            Decl.item(b, "int-governor", Ctl.shapeButton(() -> Ctl.join(Game.t("RACES_INTEL_GOVERNOR_INSTRUCTIONS"),
                    governor(view)), panel(), () -> Reflect.get(panel(), "governorBox"), null));
        }
        Decl.end(b);

        if (!view.embassy().unity()) {
            Decl.section(b, "int-orders", () -> Game.t("RACES_INTEL_SPY_ORDERS"));
            // A dropdown of the game's three missions; choosing steps its right arrow (nextSpyMission).
            NodeVtable arrows = arrows(() -> Game.t("RACES_INTEL_SPY_ORDERS"), () -> view.spies().missionName(),
                    "missionDecr", "missionIncr");
            Decl.choice(b, "int-mission", () -> Game.t("RACES_INTEL_SPY_ORDERS"), () -> view.spies().missionName(),
                    arrows.hotspot, SpyMissions.source(() -> view.spies(), () -> arrows.onAdjust.adjust(1, false)));
            Decl.line(b, "int-efficiency", () -> Ctl.join(Game.t("RACES_INTEL_SPY_EFFICIENCY"),
                    efficiency(view.spies())));
            Decl.line(b, "int-orders-desc", () -> emp.replaceTokens(Game.t("RACES_INTEL_SPY_ORDERS_DESC"), "alien"));
            Decl.lines(b, "int-warning", () -> warning(view));
            Decl.end(b);
        }

        techSections(b, emp, false);
    }

    private static boolean governorShown(EmpireView view) {
        GovernorOptions gov = rotp.model.game.GameSession.instance().getGovernorOptions();
        boolean govOn = gov.respectPromises() && (gov.isAutoSpy() || gov.isAutoInfiltrate());
        return view.timerIsActive() && govOn;
    }

    private static String governor(EmpireView view) {
        switch (view.spies().lastSpyThreatReply()) {
            case 0:
                return Game.t("RACES_INTEL_GOVERNOR_IGNORE");
            case 1:
                return Game.t("RACES_INTEL_GOVERNOR_HIDE");
            default:
                return Game.t("RACES_INTEL_GOVERNOR_SHUTDOWN");
        }
    }

    private static String efficiency(SpyNetwork spies) {
        Float spyBonus = spies.lastSpyBonus();
        Float missionBonus = spies.lastMissionBonus();
        Float last = spies.isSabotage() ? missionBonus : spyBonus;
        if (last == null) {
            return Game.t("RACES_INTEL_NO_DATA");
        }
        if (spies.isEspionage()) {
            return (int) (100 * missionBonus) + "% / " + (int) (100 * spyBonus) + "%";
        }
        return (int) (100 * last) + "%";
    }

    // RacesIntelligenceUI.drawAISpyOrders' warnings.
    private static List<String> warning(EmpireView view) {
        Empire pl = Game.player();
        SpyNetwork spies = view.spies();
        Empire emp = view.empireUncut();
        boolean treatyBreak = false;
        boolean triggerWar = false;
        if (spies.maxSpies() > 0) {
            if (!spies.isHide() && pl.alliedWith(emp.id)) {
                treatyBreak = true;
            } else if (spies.isSabotage() && pl.pactWith(emp.id)) {
                treatyBreak = true;
            }
        }
        if (!view.embassy().anyWar() && spies.maxSpies() > 0
                && view.otherView().embassy().timerIsActive(DiplomaticEmbassy.TIMER_SPY_WARNING)
                && (!spies.isHide() || view.leader().isXenophobic())) {
            triggerWar = true;
        }
        List<String> out = new ArrayList<String>();
        if (triggerWar) {
            out.add(emp.replaceTokens(Game.t("RACES_INTEL_SPY_WARNING_WAR"), "alien"));
        } else if (treatyBreak) {
            out.add(emp.replaceTokens(Game.t("RACES_INTEL_SPY_WARNING"), "alien"));
        }
        return out;
    }

    private void techSections(GraphBuilder b, Empire emp, boolean player) {
        String title = emp.replaceTokens(Game.t(player ? "RACES_INTEL_UNKNOWN_TECHNOLOGY"
                : "RACES_INTEL_KNOWN_TECHNOLOGY"), "alien");
        Decl.section(b, "int-techs", () -> title);
        boolean unity = !player && Game.player().viewForEmpire(emp.id).embassy().unity();
        if (!unity) {
            Decl.line(b, "int-techs-desc", () -> emp.replaceTokens(Game.t(player ? "RACES_INTEL_UNKNOWN_TECH_DESC"
                    : "RACES_INTEL_KNOWN_TECH_DESC"), "alien"));
        }
        Decl.end(b);
        for (int i = 0; i < rotp.model.tech.TechTree.NUM_CATEGORIES; i++) {
            final int cat = i;
            Decl.section(b, "int-cat-" + i, () -> Game.t(TechCategory.id(cat)));
            List<String> now = techLines(screen.selected(), cat);
            final int count = now.size();
            Scroll.To scroll = Scroll.arrays(this::panel, "techY", "techYMax", cat);
            for (int n = 0; n < count; n++) {
                final int row = n;
                NodeVtable vt = Ctl.line(() -> {
                    List<String> live = techLines(screen.selected(), cat);
                    return row < live.size() ? live.get(row) : "";
                });
                // Focus scrolls the row into view and hovers it, as the mouse
                // would: with the game's tech tips on (H) it draws the tech's
                // description, which is then the line's tooltip.
                vt.onFocus = () -> {
                    scroll.to(row, count);
                    hoverTech(cat, row);
                };
                vt.tooltip = () -> {
                    Boolean tips = Reflect.get(panel(), "showTips");
                    String id = techId(screen.selected(), cat, row);
                    if (tips == null || !tips || id == null) {
                        return Collections.<String>emptyList();
                    }
                    return Collections.singletonList(TechLibrary.current().tech(id).detail());
                };
                Ctl.at(vt, panel(), () -> Decl.area(panel(), "techBoxes[" + cat + "]"));
                b.addItem(rotpa.core.graph.ControlId.structural(rotpa.core.graph.CompositeKey.of(
                        "int-cat-" + cat, "line", n)), vt);
            }
            Decl.end(b);
        }
    }

    // The tech on row n of a field's list, as RacesIntelligenceUI.updateTips
    // counts rows: unknown techs, then (another empire) known ones.
    private String techId(Empire emp, int cat, int n) {
        Map<Integer, List<String>> unknown = Reflect.get(panel(), "unknownTechs");
        Map<Integer, List<String>> known = Reflect.get(panel(), "knownTechs");
        List<String> u = unknown == null ? null : unknown.get(cat);
        if (u == null) {
            return null;
        }
        if (n < u.size()) {
            return u.get(n);
        }
        List<String> k = emp.isPlayer() || known == null ? null : known.get(cat);
        int i = n - u.size();
        return k != null && i < k.size() ? k.get(i) : null;
    }

    // The mouse over row n of the field's list (updateTips: row = (y - box.y
    // - s4 + techY) / rowH), after the list was scrolled to it.
    private void hoverTech(int cat, int n) {
        java.awt.Shape box = Decl.area(panel(), "techBoxes[" + cat + "]");
        int[] techY = Reflect.get(panel(), "techY");
        if (!Ctl.drawn(box) || techY == null || techId(screen.selected(), cat, n) == null) {
            return;
        }
        java.awt.Rectangle r = box.getBounds();
        int rowH = rotp.ui.RotPUI.scaledSize(16);
        int y = r.y + rotp.ui.RotPUI.scaledSize(4) + n * rowH - techY[cat] + rowH / 2;
        if (y > r.y && y < r.y + r.height) {
            rotpa.module.game.Mouse.hover(panel(), new java.awt.Point(r.x + r.width / 2, y));
        }
    }

    // The tab's own lists (setValues, read from its fields): unknown techs
    // first (with who knows them, for the player), then known ones.
    private List<String> techLines(Empire emp, int cat) {
        Empire pl = Game.player();
        List<String> out = new ArrayList<String>();
        Map<Integer, List<String>> unknown = Reflect.get(panel(), "unknownTechs");
        Map<Integer, List<String>> known = Reflect.get(panel(), "knownTechs");
        Map<String, List<Empire>> owners = Reflect.get(panel(), "techOwners");
        if (unknown == null || unknown.get(cat) == null) {
            return out;
        }
        if (owners == null) {
            owners = new HashMap<String, List<Empire>>();
        }
        for (String id : unknown.get(cat)) {
            String name = TechLibrary.current().tech(id).name();
            String state;
            if (emp.isPlayer()) {
                List<Empire> emps = owners.containsKey(id) ? owners.get(id) : Collections.<Empire>emptyList();
                boolean couldSteal = false;
                List<String> races = new ArrayList<String>();
                for (Empire e : emps) {
                    races.add(e.raceName());
                    if (pl.viewForEmpire(e.id).spies().possibleTechs().contains(id)) {
                        couldSteal = true;
                    }
                }
                state = pl.tech(id).isObsolete(pl) ? "races.tech.obsolete"
                        : couldSteal ? "races.tech.stealable" : null;
                name = Ctl.join(name, String.join(", ", races));
            } else {
                state = pl.tech(id).isObsolete(pl) ? "races.tech.obsolete"
                        : pl.viewForEmpire(emp.id).spies().possibleTechs().contains(id) ? "races.tech.stealable"
                        : "races.tech.unknown";
            }
            out.add(state == null ? name : Loc.get("ui", "races.tech.state", "tech", name,
                    "state", Loc.get("ui", state)));
        }
        if (!emp.isPlayer() && known != null && known.get(cat) != null) {
            for (String id : known.get(cat)) {
                out.add(TechLibrary.current().tech(id).name());
            }
        }
        if (out.isEmpty()) {
            out.add(Loc.get("ui", "races.none"));
        }
        return out;
    }
}
