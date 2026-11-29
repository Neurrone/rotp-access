package rotpa.module;

import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.galaxy.Galaxy;
import rotp.model.game.GameSession;
import rotp.model.game.IConvenienceOptions;
import rotp.model.game.IGameOptions;
import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;

/**
 * The in-game glances: one keypress, one line, about the empire as the map's
 * widgets show it (the year display, the treasury, the research status).
 * Live on in-game screens only: a game is running and the game is not on its
 * front-end screens.
 */
final class Glances {
    private Glances() {
    }

    /** A game is running and one of its in-game screens is showing. */
    static boolean inGame() {
        GameSession session = GameSession.instance();
        if (session == null || session.galaxy() == null || session.galaxy().player() == null
                || !session.status().inProgress()) {
            return false;
        }
        BasePanel panel = RotPUI.instance().selectedPanel();
        return !(panel instanceof rotp.ui.game.GameUI || panel instanceof rotp.ui.game.SetupRaceUI
                || panel instanceof rotp.ui.game.SetupGalaxyUI || panel instanceof rotp.ui.game.LoadGameUI
                || panel instanceof rotp.ui.game.SaveGameUI);
    }

    /** Ctrl+K: the turn and the year, and the next council as the year display shows it. */
    static String turn() {
        Galaxy g = GameSession.instance().galaxy();
        String line = Loc.get("ui", "glance.turn",
                "turn", GameText.t("MAIN_TURN_DISPLAY", String.valueOf(g.currentTurn())),
                "year", GameText.t("MAIN_YEAR_DISPLAY", String.valueOf(g.currentYear())));
        IGameOptions opts = GameSession.instance().options();
        if (IConvenienceOptions.showNextCouncil.get()
                && !opts.selectedCouncilWinOption().equals(IGameOptions.COUNCIL_NONE)) {
            int next = g.council().nextCouncil();
            if (next > 0) {
                line = Loc.plural("ui", "glance.turn_council", next, "line", line);
            }
        }
        return line;
    }

    /** Ctrl+B: the treasury widget: reserve, tax rate, tax revenue per turn (TreasurySprite). */
    static String treasury() {
        Empire pl = GameSession.instance().galaxy().player();
        RotPUI ui = RotPUI.instance();
        String reserve = GameText.t("MAIN_TECH_RESERVE_BC", String.valueOf((int) pl.totalReserve()));
        int tax = pl.empireTaxLevel();
        String detail;
        if (tax == 0) {
            detail = GameText.t("MAIN_TECH_RESERVE_TAX_NONE");
        } else if (pl.empireTaxOnlyDeveloped()) {
            detail = GameText.t("MAIN_TECH_RESERVE_TAX", String.valueOf(tax));
        } else {
            detail = GameText.t("MAIN_TECH_RESERVE_TAX_ALL", String.valueOf(tax));
        }
        float revenue = pl.empireTaxIncome(GameSession.instance().options().shieldAlones());
        if (revenue > 0) {
            detail = Loc.get("ui", "glance.treasury_revenue", "detail", detail,
                    "revenue", ui.compactFmt(revenue, 1, "PLANETS_RESERVE_INCREASE"));
        }
        return Loc.get("ui", "glance.treasury", "reserve", reserve, "detail", detail);
    }

    /** Ctrl+.: each research field: its project, its share of research, and how far it has to go. */
    static String research() {
        Empire pl = GameSession.instance().galaxy().player();
        float totalRP = pl.totalPlanetaryResearch();
        List<String> fields = new ArrayList<String>();
        for (int i = 0; i < 6; i++) {
            TechCategory cat = pl.tech().category(i);
            String name = GameText.t(cat.key());
            int pct = Math.round(cat.allocationPct() * 100);
            fields.add(Loc.get("ui", "glance.research_field", "field", name, "pct", pct,
                    "project", project(cat, totalRP)));
        }
        return String.join(". ", fields);
    }

    // What the field is working on, as the research status widget names it,
    // with the turns left at the current rate (the model's own per-turn
    // research for the field, interest included).
    private static String project(TechCategory cat, float totalRP) {
        if (cat.researchCompleted()) {
            return GameText.t("MAIN_TECH_COMPLETED");
        }
        Tech tech = cat.currentTech() == null ? null : rotp.model.tech.TechLibrary.current().tech(cat.currentTech());
        if (tech == null) {
            return GameText.t("MAIN_TECH_NONE");
        }
        int remaining = (int) Math.ceil(cat.costForTech(tech) - cat.totalBC());
        if (remaining <= 0) {
            return Loc.get("ui", "glance.research_ready", "tech", tech.name(),
                    "status", GameText.t("MAIN_TECH_RP_DISCOVERY"));
        }
        float perTurn = cat.currentResearch(totalRP);
        String rp = GameText.t("MAIN_TECH_RP_REMAINING", String.valueOf(remaining));
        if (perTurn <= 0) {
            return Loc.get("ui", "glance.research_stalled", "tech", tech.name(), "rp", rp);
        }
        int turns = (int) Math.ceil(remaining / perTurn);
        return Loc.plural("ui", "glance.research_turns", turns, "tech", tech.name(), "rp", rp);
    }
}
