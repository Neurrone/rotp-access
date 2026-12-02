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
        // Where RacesStatusUI.paintPlayerData / paintAIData draw them: the player's
        // title and "vs." along the top, the other title right-aligned under its emblem.
        header(b, "st-title", () -> pl.replaceTokens(Game.t("RACES_STATUS_THE_EMPIRE"), "alien"),
                p -> new java.awt.Rectangle(p.scaled(160), p.scaled(30), p.scaled(370), p.scaled(50)));
        header(b, "st-vs", () -> Game.t("RACES_STATUS_VS"),
                p -> new java.awt.Rectangle(p.scaled(160), p.scaled(40), p.getWidth() - p.scaled(380), p.scaled(50)));
        java.util.function.Function<BasePanel, java.awt.Rectangle> right = p -> new java.awt.Rectangle(
                p.getWidth() - p.scaled(160) - p.scaled(370), p.scaled(85), p.scaled(370), p.scaled(40));
        if (emp.isPlayer()) {
            header(b, "st-known", () -> Game.t("RACES_STATUS_KNOWN_EMPIRES", Game.player().contacts().size()), right);
        } else {
            header(b, "st-ai", () -> screen.selected().replaceTokens(Game.t("RACES_STATUS_THE_EMPIRE"), "alien"),
                    right);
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
                b.beginStop("st-rank-" + cat); // each ranking its own stop (owner, 2026-12-02)
                Decl.section(b, "st-rank-" + cat, () -> rankingTitle(cat));
                Decl.lines(b, "st-rank-" + cat, () -> ranking(cat), Scroll.arrays(this::panel, "dataY", "dataYMax", cat), panel(), "dataBoxes[" + cat + "]");
                Decl.end(b);
            }
            return;
        }
        // The charts, as tables: one per category, each its own stop (owner,
        // 2026-12-02), a row per turn; Home and End go to its first and last turn.
        for (int ci = 0; ci < CATS.length; ci++) {
            b.beginStop("chart-" + ci);
            GraphSheet sheet = new GraphSheet(b, "st-chart-" + ci);
            final int cat = CATS[ci];
            final int pane = ci; // its place in the game's 3 by 2 grid of charts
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
                NodeVtable none = Ctl.line(() -> Game.t("RACES_STATUS_NO_DATA"));
                none.hotspot = chartSpot(pane, 0);
                sheet.line(none);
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
                // Every cell of the row is the turn's slice of its chart, where the game plots it.
                NodeVtable first = Ctl.line(() -> Loc.get("ui", "races.turn", "turn", turn));
                first.hotspot = chartSpot(pane, turn);
                List<GraphSheet.CellAt> at = new ArrayList<GraphSheet.CellAt>();
                for (int c = 0; c < cells.size(); c++) {
                    NodeVtable cell = Ctl.line(cells.get(c));
                    cell.hotspot = chartSpot(pane, turn);
                    at.add(new GraphSheet.CellAt(c + 1, cell));
                }
                sheet.rowAt(first, cat + "t" + turn, at);
            }
            sheet.finish();
        }
    }

    // A heading line where the status page draws it.
    private void header(GraphBuilder b, String key, Supplier<String> text,
            java.util.function.Function<BasePanel, java.awt.Rectangle> where) {
        NodeVtable vt = Ctl.line(text);
        vt.hotspot = new rotpa.module.game.Hotspot(panel(), () -> {
            BasePanel p = panel();
            return p == null || !p.isShowing() ? null : where.apply(p);
        });
        b.addItem(rotpa.core.graph.ControlId.structural(rotpa.core.graph.CompositeKey.of(key, "l")), vt);
    }

    /**
     * Where RacesStatusUI draws a chart of the vs view (drawVsRankingsLists:
     * a 3 by 2 grid from (s55, s170); drawHistoryPane: the plot inset s20 left
     * and right, s50 top, s10 bottom; turn i plotted at startX +
     * displayW * i / turns, no more than s20 after the turn before). Turn 0:
     * the whole plot; otherwise that turn's slice, halfway to its neighbours.
     */
    private rotpa.module.game.Hotspot chartSpot(final int pane, final int turn) {
        return new rotpa.module.game.Hotspot(panel(), () -> {
            BasePanel p = panel();
            if (p == null || !p.isShowing()) {
                return null;
            }
            int x = p.scaled(55);
            int y = p.scaled(170);
            int w = p.getWidth() - 2 * p.scaled(55);
            int h = p.getHeight() - y - p.scaled(10);
            int pw = (w - p.scaled(20)) / 3;
            int ph = h / 2;
            int px = x + p.scaled(10) + (pane % 3) * pw;
            int py = y + (pane / 3) * ph;
            int x1 = px + p.scaled(20);
            int w1 = pw - p.scaled(40);
            int y1 = py + p.scaled(50);
            int h1 = ph - p.scaled(60);
            if (w1 <= 0 || h1 <= 0) {
                return null;
            }
            int turns = GameSession.instance().galaxy().numberTurns();
            if (turn <= 0 || turns <= 0) {
                return new java.awt.Rectangle(x1, y1, w1, h1);
            }
            int startX = x1 + p.scaled(5);
            int displayW = w1 - p.scaled(25) - p.scaled(5);
            int maxStep = p.scaled(20);
            int prev = startX;
            int before = startX;
            int at = startX;
            int after = startX;
            for (int i = 1; i <= Math.min(turns, turn + 1); i++) {
                int pt = Math.min(startX + displayW * i / turns, prev + maxStep);
                if (i == turn - 1) {
                    before = pt;
                }
                if (i == turn) {
                    at = pt;
                }
                if (i == turn + 1) {
                    after = pt;
                }
                prev = pt;
            }
            if (turn == 1) {
                before = startX;
            }
            if (turn >= turns) {
                after = at + (at - before);
            }
            int left = (before + at) / 2;
            int right = Math.max(left + 1, (at + after) / 2);
            return new java.awt.Rectangle(left, y1, right - left, h1);
        });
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
