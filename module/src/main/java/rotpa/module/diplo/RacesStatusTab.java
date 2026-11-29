package rotpa.module.diplo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.empires.EmpireStatus;
import rotp.model.game.GameSession;
import rotp.model.game.IGameOptions;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.races.RacesStatusUI;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphSheet;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.game.Reflect;

/**
 * The Races screen's Status tab (RacesStatusUI). For the player: the six
 * rankings of every known empire, as the game's bar lists give them (the
 * value as the game prints it beside the bar, with the report age), plus the
 * history, scale and value-view buttons. For another empire: the six charts
 * of the player against it, as number tables (one row per turn), plus the two
 * history buttons. The buttons are the game's own, clicked where it draws them.
 */
final class RacesStatusTab {
    private static final int[] CATS = {EmpireStatus.FLEET, EmpireStatus.POPULATION, EmpireStatus.TECHNOLOGY,
            EmpireStatus.PLANETS, EmpireStatus.PRODUCTION, EmpireStatus.POWER};

    private final RacesScreen screen;

    RacesStatusTab(RacesScreen screen) {
        this.screen = screen;
    }

    private BasePanel panel() {
        return screen.tabPanel("statusPanel");
    }

    private NodeVtable box(Supplier<String> label, String field) {
        return Ctl.shapeButton(label, panel(), () -> Reflect.get(panel(), field),
                () -> Ctl.drawn(Reflect.<java.awt.Shape>get(panel(), field)));
    }

    private static IGameOptions opts() {
        return GameSession.instance().options();
    }

    void build(GraphBuilder b) {
        Empire emp = screen.selected();
        Empire pl = Game.player();
        b.setRegion("st-head");
        Decl.line(b, "st-title", () -> pl.replaceTokens(Game.t("RACES_STATUS_THE_EMPIRE"), "alien"));
        Decl.line(b, "st-vs", () -> Game.t("RACES_STATUS_VS"));
        if (emp.isPlayer()) {
            Decl.line(b, "st-known", () -> Game.t("RACES_STATUS_KNOWN_EMPIRES", Game.player().contacts().size()));
        } else {
            Decl.line(b, "st-ai",() -> screen.selected().replaceTokens(Game.t("RACES_STATUS_THE_EMPIRE"), "alien"));
        }
        // Left to right as drawn: the player's history, the scale, then the
        // other empire's history (or, for the player, the value view).
        boolean history = GameSession.instance().galaxy().numberTurns() > 0;
        if (history) {
            Decl.item(b, "st-history-pl", box(() -> pl.replaceTokens(Game.t("RACES_STATUS_HISTORY"), "alien"),
                    "playerHistoryButton"));
        }
        Decl.item(b, "st-scale", box(() -> Game.t(opts().selectedRaceStatusLog()
                ? "SETTINGS_MOD_RACE_STATUS_LOG_YES_UI" : "SETTINGS_MOD_RACE_STATUS_LOG_NO_UI"), "scaleButton"));
        if (history && !emp.isPlayer()) {
            Decl.item(b, "st-history-ai", box(() -> screen.selected().replaceTokens(
                    Game.t("RACES_STATUS_HISTORY"), "alien"), "aiHistoryButton"));
        }
        if (emp.isPlayer()) {
            Decl.item(b, "st-value", box(() -> opts().raceStatusViewText(), "valueButton"));
            for (final int cat : CATS) {
                Decl.section(b, "st-rank-" + cat, () -> rankingTitle(cat));
                Decl.lines(b, "st-rank-" + cat, () -> ranking(cat), Scroll.arrays(this::panel, "dataY", "dataYMax", cat), panel(), "dataBoxes[" + cat + "]");
                Decl.end(b);
            }
            return;
        }
        // The charts, as tables: one per category, a row per turn.
        b.beginStop("charts");
        GraphSheet sheet = new GraphSheet(b, "st-chart");
        for (final int cat : CATS) {
            boolean dual = cat == EmpireStatus.TECHNOLOGY;
            String plName = pl.raceName();
            String aiName = emp.raceName();
            String[] cols = dual ? new String[] {plName, aiName,
                    Ctl.join(plName, Game.t("RACES_STATUS_TECHNOLOGY_MAX")),
                    Ctl.join(aiName, Game.t("RACES_STATUS_TECHNOLOGY_MAX"))} : new String[] {plName, aiName};
            sheet.region(pl.status().title(cat), cols);
            int turns = GameSession.instance().galaxy().numberTurns();
            int empTurns = emp.status().lastViewTurn(pl);
            if (empTurns < 0) {
                sheet.line(Ctl.atFields(Ctl.line(() -> Game.t("RACES_STATUS_NO_DATA")), this::panel, "fullBoxes[" + cat + "]"));
            }
            for (int i = 1; i <= turns; i++) {
                final int turn = i;
                List<Supplier<String>> cells = new ArrayList<Supplier<String>>();
                cells.add(() -> value(Game.player(), cat, turn, Integer.MAX_VALUE));
                cells.add(() -> value(screen.selected(), cat, turn, screen.selected().status().lastViewTurn(
                        Game.player())));
                if (dual) {
                    cells.add(() -> value(Game.player(), EmpireStatus.TECHNOLOGY_MAX, turn, Integer.MAX_VALUE));
                    cells.add(() -> value(screen.selected(), EmpireStatus.TECHNOLOGY_MAX, turn,
                            screen.selected().status().lastViewTurn(Game.player())));
                }
                @SuppressWarnings("unchecked")
                Supplier<String>[] arr = cells.toArray(new Supplier[0]);
                // The chart is drawn where the player view draws this category's
                // ranking box (drawVsRankingsLists lays panes out as drawAllRankingsLists).
                NodeVtable first = Ctl.atFields(Ctl.line(() -> Loc.get("ui", "races.turn", "turn", turn)),
                        this::panel, "fullBoxes[" + cat + "]");
                sheet.row(first, cat + "t" + turn, arr);
            }
        }
        sheet.finish();
    }

    // A chart point: the value the game plots for that turn, if the empire's
    // data reaches it.
    private static String value(Empire e, int cat, int turn, int lastTurn) {
        if (turn > lastTurn) {
            return "";
        }
        float[] vals = e.status().values(cat);
        if (vals == null || turn >= vals.length) {
            return "";
        }
        return RotPUI.instance().fmt(vals[turn]);
    }

    private static String rankingTitle(int cat) {
        String title = Game.player().status().title(cat);
        if (cat == EmpireStatus.TECHNOLOGY) {
            title = (opts().raceStatusViewValue() ? "Max " : "Avg ") + title;
        }
        return title;
    }

    // RacesStatusUI.drawRankingPane: each empire, best first, with the value
    // the game prints beside its bar and the report age in brackets.
    private static List<String> ranking(int num) {
        Empire pl = Game.player();
        boolean absolute = opts().raceStatusViewValue();
        boolean maxTech = absolute && num == EmpireStatus.TECHNOLOGY;
        int cat = maxTech ? EmpireStatus.TECHNOLOGY_MAX : num;
        List<RacesStatusUI.RaceValue> vals = new ArrayList<RacesStatusUI.RaceValue>();
        for (Empire emp : pl.contactedEmpires()) {
            vals.add(new RacesStatusUI.RaceValue(emp, emp.status().lastViewValue(pl, cat), emp.status().age(pl)));
        }
        vals.add(new RacesStatusUI.RaceValue(pl, pl.status().lastViewValue(pl, cat), 0));
        Collections.sort(vals);
        float sum = 0;
        for (RacesStatusUI.RaceValue rv : vals) {
            if (rv.value > 0) {
                sum += rv.value;
            }
        }
        float norm = 1;
        if (opts().raceStatusViewPlayer()) {
            norm = 100 / pl.status().lastViewValue(pl, num);
        } else if (opts().raceStatusViewTotal()) {
            norm = 100 / sum;
        }
        float maxValue = vals.get(0).value;
        List<String> out = new ArrayList<String>();
        RotPUI ui = RotPUI.instance();
        for (RacesStatusUI.RaceValue rv : vals) {
            String val;
            if (rv.value < 0) {
                val = Game.t("RACES_STATUS_NO_DATA");
            } else if (maxValue > 0) {
                float pct = rv.value * norm;
                if (absolute) {
                    val = maxTech ? ui.fmt(pct, 1) : String.valueOf(Math.round(pct));
                } else if (pct >= 10) {
                    val = String.valueOf(Math.round(pct));
                } else {
                    val = ui.fmt(pct, 1);
                }
                if (rv.age > 0) {
                    val = val + " (" + rv.age + ")";
                }
            } else {
                val = "";
            }
            out.add(Ctl.join(rv.emp.raceName(), val));
        }
        return out;
    }
}
