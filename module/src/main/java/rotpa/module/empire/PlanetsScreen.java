package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Shape;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.text.JTextComponent;

import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.ExitButton;
import rotp.ui.SystemViewer;
import rotp.ui.fleets.SystemListingUI;
import rotp.ui.planets.PlanetsUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameKeys;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;
import rotpa.module.map.MapText;
import rotpa.module.screens.GameScreen;

/**
 * The Planets (Colonies) screen, PlanetsUI: its four view tabs, the colony
 * table of the selected view (sortable by any column; Enter selects a colony,
 * Shift+Enter a range, Ctrl+Enter adds or removes one, Delete opens the
 * funds transfer in the Budget view, as the game's clicks do), the selected
 * colony's name and notes fields, the right-hand panel for the selection
 * (one colony's panes, or the multi-colony spending pane), the empire's
 * income, spending costs and treasury with the tax slider, the game's
 * quick-select groups, help and exit.
 */
final class PlanetsScreen extends GameScreen {
    private static final int[] MODES = {1, 2, 3, 4};
    private static final String[] TAB_LABELS = {"PLANETS_VIEW_ECOLOGY", "PLANETS_VIEW_INDUSTRY",
            "PLANETS_VIEW_BUDGET", "PLANETS_VIEW_MILITARY"};
    private static final String[] TAB_BOXES = {"ecologyBox", "industryBox", "budgetBox", "militaryBox"};

    PlanetsScreen() {
        super(PlanetsUI.class);
    }

    @Override
    public String key() {
        return "planets";
    }

    PlanetsUI ui() {
        return (PlanetsUI) panel();
    }

    @Override
    public String screenName() {
        PlanetsUI ui = ui();
        String title = W.t("PLANETS_TITLE", Empire.thePlayer().raceName());
        title = Empire.thePlayer().replaceTokens(title, "player");
        return Loc.get("ui", "empire.title_tab", "title", title, "tab", W.t(TAB_LABELS[modeIndex()]));
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public Object initialFocusStop() {
        return "planets.table";
    }

    static int modeIndex() {
        Integer m = Reflect.getStatic(PlanetsUI.class, "selectedMode");
        int mode = m == null ? 1 : m;
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i] == mode) {
                return i;
            }
        }
        return 0;
    }

    SystemListingUI listing() {
        return Reflect.get(ui(), "listingUI");
    }

    @SuppressWarnings("unchecked")
    List<StarSystem> selected() {
        List<StarSystem> s = (List<StarSystem>) Reflect.call(ui(), "selectedSystems");
        return s == null ? new ArrayList<StarSystem>() : s;
    }

    StarSystem anchor() {
        return Reflect.call(ui(), "lastSelectedSystem");
    }

    @Override
    public void build(GraphBuilder b) {
        PlanetsUI ui = ui();
        BasePanel tabsPane = Reflect.get(ui, "viewSelectionPane");

        b.beginStop("planets.tabs");
        b.startRow("planets.tabs");
        for (int i = 0; i < MODES.length; i++) {
            b.addItem(W.id("planets", "tab", i), tabNode(ui, tabsPane, i));
        }
        b.endRow();

        b.beginStop("planets.table");
        SystemListingUI listing = listing();
        ColonyTable.build(b, "planets", W.t(TAB_LABELS[modeIndex()]), listing, this::rowClick, this::rowState,
                () -> rowHints(), null, null, anchor());

        b.beginStop("planets.colony");
        fields(b, listing);
        BasePanel single = Reflect.get(ui, "planetDisplayPane");
        BasePanel multi = Reflect.get(ui, "multiPlanetDisplayPane");
        boolean isMulti = multi != null && multi.isShowing();
        BasePanel pane = isMulti ? multi : single;
        SystemViewer viewer = (SystemViewer) pane;
        if (pane != null) {
            b.pushContext(Loc.get("ui", "empire.planets.colony"));
            ColonyPanes.graphic(b, "planets", viewer, Reflect.get(pane, "graphicPane"));
            ColonyPanes.founded(b, "planets", viewer, W.find(pane, "EmpireColonyFoundedPane"));
            ColonyPanes.info(b, "planets", viewer, (Container) W.find(pane, "EmpireColonyInfoPane"));
            if (isMulti) {
                ColonyPanes.multiSpending(b, "planets", viewer, W.find(pane, "MultiColonySpendingPane"));
            } else {
                ColonyPanes.spending(b, "planets", viewer, (Container) W.find(pane, "EmpireColonySpendingPane"));
            }
            b.addItem(W.id("planets", "ship.title"), W.line(() -> W.t("MAIN_COLONY_SHIPYARD_CONSTRUCTION"),
                    W.find(pane, "ColonyShipPane"), () -> null));
            ColonyPanes.ships(b, "planets", viewer, W.find(pane, "ColonyShipPane"));
            if (!isMulti) {
                ColonyPanes.transfer(b, "planets", W.find(pane, "ColonyTransferFunds"));
            }
            b.popContext();
        }

        b.beginStop("planets.empire");
        income(b, ui);
        costs(b, ui);
        treasury(b, ui);

        b.beginStop("planets.select");
        b.pushContext(Loc.get("ui", "empire.planets.select"));
        quick(b, "all", "empire.select.all", KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK);
        quick(b, "full", "empire.select.full", KeyEvent.VK_Q, 0);
        quick(b, "lacking", "empire.select.lacking", KeyEvent.VK_Y, 0);
        b.popContext();

        b.beginStop("planets.screen");
        b.addItem(W.id("planets", "help"), W.hints(W.painted(GameControls.button(() -> Loc.get("ui", "races.help"),
                null, null), tabsPane, () -> W.field(tabsPane, "helpBox"), null),
                () -> Hints.of().add("hint.backslash", Loc.get("ui", "races.hotkeys")).lines()));
        ExitButton exit = GameControls.find(ui, ExitButton.class);
        if (exit != null) {
            b.addItem(W.id("planets", "exit"), W.painted(GameControls.button(() -> Reflect.call(exit, "label"),
                    null, null), exit, () -> W.whole(exit), null));
        }
    }

    // ---- tabs ----

    private NodeVtable tabNode(PlanetsUI ui, BasePanel tabsPane, int i) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TAB;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(() -> W.t(TAB_LABELS[i]), false, AnnouncementKinds.LABEL));
        vt.selected = () -> modeIndex() == i;
        Runnable select = () -> {
            if (modeIndex() != i) {
                W.click(tabsPane, W.field(ui(), TAB_BOXES[i]), 1, 0);
            }
        };
        vt.onFocus = select;
        vt.onActivate = select;
        W.details(vt, () -> Arrays.asList(W.clean(W.t(new String[] {"PLANETS_HELP_1A", "PLANETS_HELP_1B",
                "PLANETS_HELP_1BUD", "PLANETS_HELP_1C"}[i]))));
        return W.at(vt, tabsPane, () -> W.field(ui(), TAB_BOXES[i]));
    }

    // ---- the table's rows ----

    private void rowClick(StarSystem sys, int button, int mods) {
        SystemListingUI listing = listing();
        Class<?>[] types = {StarSystem.class, boolean.class};
        if (button == 2) {
            // The middle button is the game's double click: the funds transfer in the Budget view.
            if (modeIndex() != 2) {
                Speech.say(Loc.get("ui", "empire.planets.transfer_budget_only"));
                return;
            }
            Reflect.call(listing, "doubleClickSelectedSystem", new Class<?>[] {StarSystem.class}, sys);
            ui().repaint();
            return;
        }
        if ((mods & InputEvent.SHIFT_DOWN_MASK) != 0) {
            Reflect.call(listing, "shiftSelectedSystem", types, sys, true);
        } else if ((mods & InputEvent.CTRL_DOWN_MASK) != 0) {
            Reflect.call(listing, "controlSelectedSystem", types, sys, true);
        } else {
            Reflect.call(listing, "selectedSystem", types, sys, true);
        }
        ui().repaint();
        Speech.say(selectionText());
    }

    private String selectionText() {
        List<StarSystem> sel = selected();
        if (sel.size() == 1) {
            return Loc.get("ui", "map.select.done", "name", MapText.systemName(sel.get(0)));
        }
        return Loc.plural("ui", "empire.planets.selected", sel.size());
    }

    private List<String> rowState(StarSystem sys) {
        List<String> out = new ArrayList<String>();
        if (selected().contains(sys)) {
            out.add(Loc.get("ui", "state.selected"));
        }
        if (sys.colony() != null && sys.colony().isGovernor()) {
            out.add(W.t("GOVERNOR_IS_ON_BUTTON"));
        }
        if (Empire.thePlayer().sv.view(sys.id).isAlert()) {
            out.add(Loc.get("ui", "empire.alert"));
        }
        return out;
    }

    private List<String> rowHints() {
        Hints h = Hints.of().add("hint.shift_enter", Loc.get("ui", "empire.select.range"))
                .add("hint.ctrl_enter", Loc.get("ui", "empire.select.toggle"));
        if (modeIndex() == 2) {
            h.add("hint.delete", W.t("PLANETS_COLONY_TRANSFER_BUTTON"));
        }
        return h.lines();
    }

    // ---- the colony name and notes fields (on the selected row, when it is drawn) ----

    private void fields(GraphBuilder b, SystemListingUI listing) {
        field(b, listing, "nameField", "PLANETS_LIST_NAME");
        field(b, listing, "notesField", "PLANETS_LIST_NOTES");
    }

    private void field(GraphBuilder b, SystemListingUI listing, String name, String labelKey) {
        JTextComponent f = Reflect.getStatic(PlanetsUI.class, name);
        if (f == null) {
            return;
        }
        Supplier<String> label = () -> {
            StarSystem a = anchor();
            return a == null ? W.t(labelKey) : W.join(MapText.systemName(a), W.t(labelKey));
        };
        NodeVtable vt = TextEdit.node(f, new TextEdit.Spec(label, null,
                () -> Reflect.call(ui(), "setFieldValues", new Class<?>[] {StarSystem.class}, anchor()), true), null);
        Runnable edit = vt.onActivate;
        // The game shows the field over the selected row only while that row is drawn: scroll to it first.
        vt.onActivate = () -> {
            if (W.busy()) {
                return;
            }
            StarSystem a = anchor();
            if (a != null) {
                ColonyTable.scrollTo(listing, a);
                listing.paintImmediately(0, 0, listing.getWidth(), listing.getHeight());
            }
            edit.run();
        };
        vt.hotspot = GameControls.spot(f);
        b.addItem(W.id("planets", name), vt);
    }

    // ---- the empire's totals: income, spending costs, treasury ----

    private void income(GraphBuilder b, PlanetsUI ui) {
        Component pane = W.find(ui, "TotalIncomeUI");
        if (pane == null) {
            return;
        }
        b.pushContext(W.t("PLANETS_TOTAL_INCOME"));
        line(b, pane, "trade", () -> pair("PLANETS_INCOME_TRADE", bc(Empire.thePlayer().netTradeIncome())));
        line(b, pane, "planets", () -> pair("PLANETS_INCOME_PLANETS", bc(Empire.thePlayer().totalPlanetaryIncome())));
        line(b, pane, "species", () -> pair("PLANETS_INCOME_SPECIES", bc(Empire.thePlayer().populationBonusIncome())));
        line(b, pane, "total", () -> pair("PLANETS_INCOME_TOTAL", bc(Empire.thePlayer().totalIncome())));
        W.details(lastNode, () -> Arrays.asList(W.clean(W.t("PLANET_TOTALINCOME_UI_HELP"))));
        b.popContext();
    }

    private void costs(GraphBuilder b, PlanetsUI ui) {
        Component pane = W.find(ui, "SpendingCostsUI");
        if (pane == null) {
            return;
        }
        b.pushContext(W.t("PLANETS_SPENDING_COSTS"));
        line(b, pane, "desc", () -> W.t("PLANETS_COSTS_DESC"));
        line(b, pane, "ships", () -> pair("PLANETS_COSTS_SHIPS", pct(Empire.thePlayer().shipMaintCostPerBC())));
        line(b, pane, "bases", () -> pair("PLANETS_COSTS_BASES", pct(Empire.thePlayer().missileBaseCostPerBC())));
        line(b, pane, "gates", () -> pair("PLANETS_COSTS_STARGATES", pct(Empire.thePlayer().stargateCostPerBC())));
        line(b, pane, "spying", () -> pair("PLANETS_COSTS_SPYING", pct(Empire.thePlayer().totalSpyCostPct())));
        line(b, pane, "security", () -> pair("PLANETS_COSTS_SECURITY",
                pct(Empire.thePlayer().internalSecurityCostPct())));
        W.details(lastNode, () -> Arrays.asList(W.clean(W.t("PLANET_SPENDING_COST_UI_HELP"))));
        b.popContext();
    }

    // ReserveUI: the treasury, the tax slider and its result, the budget lines, the developed-only check box.
    private void treasury(GraphBuilder b, PlanetsUI ui) {
        Component pane = W.find(ui, "ReserveUI");
        if (pane == null) {
            return;
        }
        b.pushContext(W.t("PLANETS_TREASURY"));
        line(b, pane, "funds", () -> pair("PLANETS_TREASURY_FUNDS", bc(Empire.thePlayer().totalReserve())));
        W.details(lastNode, () -> Arrays.asList(W.clean(W.t("PLANETS_TAX_DESC")),
                W.clean(W.t("PLANET_RESERVE_UI_HELP"))));
        Supplier<String> tax = () -> {
            Empire pl = Empire.thePlayer();
            float taxOnly = pl.empireTaxOnlyIncome(rotp.model.game.GameSession.instance().options().shieldAlones());
            String result = taxOnly > 0 ? ui.compactFmt(taxOnly, 0, "PLANETS_RESERVE_INCREASE")
                    : W.t("PLANETS_RESERVE_NO_TAX");
            return W.join(Loc.get("ui", "diplo.pair", "label", W.t("PLANETS_RESERVE_TAX"), "value",
                    W.t("PLANETS_AMT_PCT", pl.empireTaxLevel())), result);
        };
        NodeVtable slider = new NodeVtable();
        slider.controlType = ControlTypes.SLIDER;
        slider.announcements = new ArrayList<NodeAnnouncement>(
                Arrays.asList(new NodeAnnouncement(tax, true, AnnouncementKinds.LABEL)));
        slider.stateText = tax;
        Supplier<Shape> box = () -> W.field(pane, "sliderBox");
        slider.onFocus = () -> W.hover(pane, box.get());
        rotpa.module.game.Sliders.withEnds(slider);
        slider.onAdjust = (sign, large) -> {
            if (W.busy()) {
                return;
            }
            for (int i = 0; i < (large ? 5 : 1); i++) {
                W.click(pane, W.field(pane, sign > 0 ? "rightArrow" : "leftArrow"), 1, 0);
            }
        };
        slider.hotspot = GameControls.spot(pane, box, () -> W.field(pane, "leftArrow"),
                () -> W.field(pane, "rightArrow"));
        W.details(slider, () -> Arrays.asList(W.clean(W.t("PLANETS_TRANSFER_DESC_HELP"))));
        b.addItem(W.id("planets", "tax"), slider);
        line(b, pane, "subsidies", () -> {
            float s = Empire.thePlayer().budget().subsidized();
            return s > 0 ? ui.compactFmt(s, 0, "PLANETS_BUDGET_SUBSIDIES") : W.t("PLANETS_BUDGET_NO_SUBSIDIES");
        });
        line(b, pane, "income", () -> {
            Empire pl = Empire.thePlayer();
            float total = pl.empireTaxOnlyIncome(rotp.model.game.GameSession.instance().options().shieldAlones())
                    + pl.empireExcessSpendingIncome();
            float requested = pl.budget().requestedReserves();
            String req = requested > 0 ? " / " + ui.compactFmt(requested, 0, "NUM_FORMAT_BC") : "";
            return (total > 0 ? ui.compactFmt(total, 0, "PLANETS_BUDGET_TOTAL_INCOME")
                    : W.t("PLANETS_BUDGET_NO_INCOME")) + req;
        });
        line(b, pane, "unused", () -> {
            float u = Empire.thePlayer().budget().unusedReserves();
            return u > 0 ? ui.compactFmt(u, 0, "PLANETS_BUDGET_UNUSED") : W.t("PLANETS_BUDGET_UNUSED_NONE");
        });
        line(b, pane, "unused.player", () -> {
            float u = Empire.thePlayer().budget().unusedPlayerReserves();
            return u > 0 ? ui.compactFmt(u, 0, "PLANETS_BUDGET_UNUSED_PLAYER")
                    : W.t("PLANETS_BUDGET_ALL_USED_PLAYER");
        });
        Object reserveBox = Reflect.get(pane, "reserveBox");
        NodeVtable check = GameControls.check(() -> W.t("PLANETS_RESERVE_ONLY_DEVELOPED"), () -> {
            Object param = Reflect.call(reserveBox, "getParam");
            Object v = param instanceof rotp.ui.util.IParam ? ((rotp.ui.util.IParam<?>) param).get() : null;
            return Boolean.TRUE.equals(v);
        });
        W.painted(check, pane, () -> reserveBox instanceof Shape ? (Shape) reserveBox : null,
                null);
        b.addItem(W.id("planets", "developed"), check);
        b.popContext();
    }

    private NodeVtable lastNode;

    private void line(GraphBuilder b, Component pane, String key, Supplier<String> text) {
        lastNode = W.line(text, pane);
        b.addItem(W.id("planets", "line", key), lastNode);
    }

    private static String pair(String labelKey, String value) {
        return Loc.get("ui", "diplo.pair", "label", W.t(labelKey), "value", value);
    }

    private String bc(float v) {
        return ui().compactFmt(v, 1, "NUM_FORMAT_BC");
    }

    private static String pct(float v) {
        return W.t("PLANETS_AMT_PCT", ui0().fmt(100 * v, 1));
    }

    private static PlanetsUI ui0() {
        return (PlanetsUI) rotp.ui.RotPUI.instance().selectedPanel();
    }

    // The game's selection hot keys, as buttons; the result is read back.
    private void quick(GraphBuilder b, String key, String labelKey, int code, int mods) {
        b.addItem(W.id("planets", "quick", key), W.button(() -> Loc.get("ui", labelKey), null, () -> {
            GameKeys.press(code, mods);
            Speech.say(selectionText());
        }));
    }

    // ---- keys ----

    /** The game's own hot keys on this screen (PLANETS_HELP_HK), in its words. */
    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        String help = GameText.t("PLANETS_HELP_HK");
        rotpa.core.nav.KeyOffer advisorRow = rotpa.module.game.GameKeys.advisor();
        if (advisorRow != null) {
            out.add(advisorRow);
        }
        int n = 0;
        for (String raw : help.split("(?i)<br>|<hr>")) {
            String line = raw.replaceAll("<[^>]*>", "").trim();
            int colon = line.indexOf(":");
            if (colon <= 0) {
                continue;
            }
            String keys = line.substring(0, colon).trim();
            String label = line.substring(colon + 1).trim();
            String k = keys.toLowerCase();
            if (label.isEmpty() || k.startsWith("arrows") || k.startsWith("f1") || k.startsWith("tab")
                    || k.startsWith("hotkeys")) {
                continue;
            }
            out.add(new KeyOffer("planets.game." + n++, keys, label, GameKeys.chord(keys)));
        }
        return out;
    }
}
