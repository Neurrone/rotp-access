package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.model.Sprite;
import rotp.model.empires.Empire;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.ships.ShipDesign;
import rotp.model.ships.ShipDesignLab;
import rotp.ui.BasePanel;
import rotp.ui.ExitButton;
import rotp.ui.fleets.FleetUI;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.map.GalaxyMap;
import rotpa.module.map.MapText;

/**
 * The Fleets screen (FleetUI): the galaxy map with the cursor, where Enter
 * on one of the player's colonies or fleets adds it to the selection or takes
 * it out (the game's click; its right-drag box select becomes these toggles),
 * and in the deploy, rally and transport panels picks the target system; and
 * its side panels (Tab): the system and fleet selections with their filters,
 * the mass actions, and the deploy, rally, transport and spending panels, then
 * help and exit. The glance says which colonies and fleets are selected and
 * which system is the target.
 */
final class FleetsScreen extends MapHostScreen {
    FleetsScreen(GraphNavigator nav, GalaxyMap map) {
        super(FleetUI.class, nav, map);
    }

    @Override
    public String key() {
        return "fleets";
    }

    FleetUI ui() {
        return (FleetUI) panel();
    }

    @Override
    String hotKeysLabel() {
        return "FLEETS_HELP_HK";
    }

    @Override
    String title() {
        return W.join(W.t("FLEETS_TITLE"), mode());
    }

    // What clicking a star does now (FleetUI.clickSystem by its current pane).
    private String mode() {
        FleetUI ui = ui();
        if (ui == null || ui.showingQueryPanel()) {
            return Loc.get("ui", "empire.fleets.mode.select");
        }
        String pane = Reflect.get(ui, "currentPane");
        if ("Spending".equals(pane)) {
            return null; // FleetUI.clickSystem: a star click does nothing while spending is adjusted
        }
        return Loc.get("ui", "empire.fleets.mode.target", "action", W.t(paneTitle(pane)));
    }

    private static String paneTitle(String pane) {
        switch (pane == null ? "" : pane) {
            case "Rally":
                return "FLEETS_SET_RALLY_POINTS";
            case "Transport":
                return "FLEETS_SEND_TRANSPORTS";
            case "Deploy":
                return "FLEETS_FLEET_DEPLOYMENT";
            case "Spending":
                return "FLEETS_ADJUST_SPENDING";
            default:
                return "FLEETS_TITLE";
        }
    }

    // The map is masked (not usable) while the mass-transport dialog is up.
    @Override
    public boolean shown() {
        FleetUI ui = ui();
        return super.shown() && !transportsDialogOpen(ui);
    }

    static boolean transportsDialogOpen(FleetUI ui) {
        Component d = ui == null ? null : Reflect.get(ui, "massTransportDialog");
        return d != null && d.isVisible();
    }

    @Override
    public boolean isActive() {
        return super.isActive() && !transportsDialogOpen(ui());
    }

    // ---- the map ----

    @Override
    public int visibleRight() {
        Component side = Reflect.get(ui(), "dataPanel");
        return side == null || !side.isShowing() ? Integer.MAX_VALUE : side.getX();
    }

    @Override
    public void select(Sprite s) {
        FleetUI ui = ui();
        Empire pl = Empire.thePlayer();
        if (ui.showingQueryPanel() || "Deploy".equals(Reflect.get(ui, "currentPane"))) {
            if (s instanceof ShipFleet) {
                ShipFleet fl = (ShipFleet) s;
                if (!pl.assignableFleets().contains(fl)) {
                    Speech.say(Loc.get("ui", "empire.fleets.not_assignable", "name", MapText.fleetTitle(fl)));
                    return;
                }
                ui.clickingOnSprite(s, 1, false, true, false, null);
                Speech.say(Loc.get("ui", ui.selectedFleets.contains(fl) ? "empire.fleets.added" : "empire.fleets.removed",
                        "name", MapText.fleet(fl), "count", ui.filteredFleets.size()));
                return;
            }
        }
        if (!(s instanceof StarSystem)) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        StarSystem sys = (StarSystem) s;
        if (ui.showingQueryPanel()) {
            if (!(pl.sv.isColonized(sys.id) && pl.sv.empire(sys.id) == pl)) {
                Speech.say(Loc.get("ui", "empire.fleets.not_colony", "name", MapText.systemName(sys)));
                return;
            }
            ui.clickingOnSprite(s, 1, false, true, false, null);
            Speech.say(Loc.get("ui", ui.selectedSystems.contains(sys) ? "empire.fleets.added" : "empire.fleets.removed",
                    "name", MapText.systemName(sys), "count", ui.filteredSystems.size()));
            return;
        }
        if ("Spending".equals(Reflect.get(ui, "currentPane"))) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        ui.clickingOnSprite(s, 1, false, true, false, null);
        String target = ui.targetSystem == null ? Loc.get("ui", "empire.none") : MapText.systemName(ui.targetSystem);
        Speech.say(Loc.get("ui", "empire.fleets.target", "name", target));
    }

    @Override
    public IMappedObject selection() {
        FleetUI ui = ui();
        if (ui == null) {
            return null;
        }
        if (ui.targetSystem != null) {
            return ui.targetSystem;
        }
        Sprite s = ui.clickedSprite();
        return s instanceof IMappedObject ? (IMappedObject) s : null;
    }

    /** Whether the screen has the colony or fleet selected, and whether it is the target. */
    @Override
    public String extra(Object ref) {
        FleetUI ui = ui();
        if (ui == null) {
            return null;
        }
        List<String> parts = new ArrayList<String>();
        if (ref instanceof StarSystem) {
            if (ui.filteredSystems.contains(ref)) {
                parts.add(Loc.get("ui", "state.selected"));
            } else if (ui.selectedSystems.contains(ref)) {
                parts.add(Loc.get("ui", "empire.fleets.filtered_out"));
            }
            if (ui.targetSystem == ref) {
                parts.add(Loc.get("ui", "empire.fleets.is_target"));
            }
        } else if (ref instanceof ShipFleet) {
            if (ui.filteredFleets.contains(ref)) {
                parts.add(Loc.get("ui", "state.selected"));
            } else if (ui.selectedFleets.contains(ref)) {
                parts.add(Loc.get("ui", "empire.fleets.filtered_out"));
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    // ---- the panels ----

    // Entering the screen lands on its Select Fleets panel (owner, 2026-11-30);
    // Tab and Shift+Tab go round in screen order from there.
    @Override
    public Object initialFocusStop() {
        return "fleets.fleets";
    }

    @Override
    public void buildPanels(GraphBuilder b) {
        FleetUI ui = ui();
        Container data = Reflect.get(ui, "dataPanel");
        Component sysQuery = showing(data, "SystemQuery");
        Component sysAction = showing(data, "SystemAction");
        Component fleetQuery = showing(data, "FleetQuery");
        Component fleetAction = showing(data, "FleetAction");

        if (sysQuery != null) {
            b.beginStop("fleets.systems");
            b.pushContext(W.t("FLEETS_SELECT_SYSTEMS"));
            b.addItem(W.id("fleets", "sys.count"), W.line(() -> W.t("FLEETS_SYSTEMS_SELECTED",
                    ui().filteredSystems.size()), sysQuery, above(sysQuery, () -> W.field(sysQuery, "selectAllBox"))));
            button(b, "sys.select_all", sysQuery, "selectAllBox", () -> W.t("FLEETS_SELECT_ALL"),
                    () -> W.t("FLEETS_SYSTEMS_SELECTED", ui().filteredSystems.size()));
            button(b, "sys.deselect_all", sysQuery, "deselectAllBox", () -> W.t("FLEETS_DESELECT_ALL"),
                    () -> W.t("FLEETS_SYSTEMS_SELECTED", ui().filteredSystems.size()));
            b.addItem(W.id("fleets", "sys.filter_by"), W.line(() -> W.t("FLEETS_FILTER_BY"), sysQuery,
                    between(sysQuery, () -> W.field(sysQuery, "selectAllBox"), () -> W.field(ui.resourceFilter, "checkBox"))));
            filter(b, "f.resource", sysQuery, ui.resourceFilter, true);
            filter(b, "f.rally", sysQuery, ui.rallyPointFilter, true);
            filter(b, "f.stargate", sysQuery, ui.stargateFilter, true);
            filter(b, "f.transports", sysQuery, ui.transportsFilter, true);
            b.addItem(W.id("fleets", "sys.cons"), W.line(() -> W.t("FLEETS_CONSTRUCTING_DESIGN"), sysQuery,
                    between(sysQuery, () -> W.field(ui.transportsFilter, "checkBox"),
                            () -> W.field(ui.systemDesignFilters[0], "checkBox"))));
            for (int i = 0; i < ui.systemDesignFilters.length; i++) {
                filter(b, "f.sysdesign." + i, sysQuery, ui.systemDesignFilters[i], true);
            }
            b.popContext();
        }
        if (sysAction != null) {
            b.beginStop("fleets.sysaction");
            systemAction(b, ui, sysAction);
        }
        if (fleetQuery != null) {
            b.beginStop("fleets.fleets");
            b.pushContext(W.t("FLEETS_SELECT_FLEETS"));
            b.addItem(W.id("fleets", "fl.count"), W.line(() -> W.t("FLEETS_FLEETS_SELECTED",
                    ui().filteredFleets.size()), fleetQuery, above(fleetQuery, () -> W.field(fleetQuery, "selectAllBox"))));
            button(b, "fl.select_all", fleetQuery, "selectAllBox", () -> W.t("FLEETS_SELECT_ALL"),
                    () -> W.t("FLEETS_FLEETS_SELECTED", ui().filteredFleets.size()));
            button(b, "fl.deselect_all", fleetQuery, "deselectAllBox", () -> W.t("FLEETS_DESELECT_ALL"),
                    () -> W.t("FLEETS_FLEETS_SELECTED", ui().filteredFleets.size()));
            b.addItem(W.id("fleets", "fl.filter_by"), W.line(() -> W.t("FLEETS_FILTER_BY"), fleetQuery,
                    between(fleetQuery, () -> W.field(fleetQuery, "selectAllBox"), () -> W.field(ui.inTransitFilter, "checkBox"))));
            filter(b, "f.orders", fleetQuery, ui.inTransitFilter, false);
            b.addItem(W.id("fleets", "fl.cons"), W.line(() -> W.t("FLEETS_INCLUDES_SHIP_TYPE"), fleetQuery,
                    between(fleetQuery, () -> W.field(ui.inTransitFilter, "checkBox"),
                            () -> W.field(ui.fleetDesignFilters[0], "checkBox"))));
            for (int i = 0; i < ui.fleetDesignFilters.length; i++) {
                filter(b, "f.fldesign." + i, fleetQuery, ui.fleetDesignFilters[i], false);
            }
            b.popContext();
        }
        if (fleetAction != null) {
            b.beginStop("fleets.flaction");
            b.addItem(W.id("fleets", "fl.ships"), W.line(this::shipsText, fleetAction));
            button(b, "fl.deploy", fleetAction, "deployBox", () -> W.t("FLEETS_DEPLOY_FLEETS"), this::title);
        }
        bottomPanels(b, ui, data);

        b.beginStop("fleets.screen");
        BasePanel titlePanel = Reflect.get(ui, "titlePanel");
        b.addItem(W.id("fleets", "help"), W.hints(W.painted(GameControls.button(() -> Loc.get("ui", "races.help"),
                null, null), titlePanel, () -> W.field(titlePanel, "helpBox"), null),
                () -> Hints.of().add("hint.backslash", Loc.get("ui", "races.hotkeys")).lines()));
        ExitButton exit = Reflect.get(ui, "exitButton");
        if (exit != null) {
            b.addItem(W.id("fleets", "exit"), W.painted(GameControls.button(() -> Reflect.call(exit, "label"), null,
                    null), exit, () -> W.whole(exit), null));
        }
    }

    // FleetMassQueryPanel.FleetAction: the selected ships by design.
    private String shipsText() {
        FleetUI ui = ui();
        List<String> parts = new ArrayList<String>();
        for (int i = 0; i < ShipDesignLab.MAX_DESIGNS; i++) {
            ShipDesign d = Empire.thePlayer().shipLab().design(i);
            if (d == null || !d.active()) {
                continue;
            }
            int n = 0;
            if (ui.allowedDesign(i)) {
                for (ShipFleet fl : ui.filteredFleets) {
                    n += fl.num(i);
                }
            }
            parts.add(Loc.get("ui", "empire.fleets.design_count", "count", n, "design", d.name()));
        }
        return Loc.get("ui", "diplo.pair", "label", W.t("FLEETS_SELECTED_SHIPS"), "value", String.join(", ", parts));
    }

    // SystemMassQueryPanel.SystemAction: by the current pane.
    private void systemAction(GraphBuilder b, FleetUI ui, Component pane) {
        if (ui.showingQueryPanel()) {
            Supplier<String> design = () -> Loc.get("ui", "panel.design", "design", ui().currDesign == null
                    ? W.t("FLEETS_MULTIPLE_DESIGNS") : ui().currDesign.name());
            NodeVtable dvt = GameControls.button(design, null, null);
            W.painted(dvt, pane, () -> W.field(pane, "shipNameBox"), () -> Speech.say(design.get()));
            dvt.onAdjust = (sign, large) -> {
                if (!W.busy()) {
                    W.click(pane, W.field(pane, sign > 0 ? "nextDesign" : "prevDesign"), 1, 0);
                    Speech.say(design.get());
                }
            };
            dvt.controlType = rotpa.core.graph.ControlTypes.SLIDER;
            dvt.hotspot = GameControls.spot(pane, () -> W.field(pane, "shipNameBox"),
                    () -> W.field(pane, "shipDesignBox"), () -> W.field(pane, "prevDesign"),
                    () -> W.field(pane, "nextDesign"));
            b.addItem(W.id("fleets", "sa.design"), dvt);
            button(b, "sa.rally", pane, "rallyPointBox", () -> W.t("FLEETS_RELOCATE_LABEL"), this::title);
            button(b, "sa.spending", pane, "spendingBox", () -> W.t("FLEETS_SPENDING_LABEL"), this::title);
            button(b, "sa.transports", pane, "transportBox", () -> W.t("FLEETS_TRANSPORTS_LABEL"), this::title);
            return;
        }
        String cur = Reflect.get(ui, "currentPane");
        b.addItem(W.id("fleets", "sa.title"), W.drawnLine(() -> W.t(paneTitle(cur))));
        if (ui.showingRallyPanel()) {
            NodeVtable chain = GameControls.check(() -> W.t("MAIN_RALLY_CHAIN"), () -> ui().chainRally());
            W.painted(chain, pane, () -> W.field(pane, "chainRallyBox"), null);
            b.addItem(W.id("fleets", "sa.chain"), chain);
            countLine(b, pane, "sa.rallies", () -> {
                int n = 0;
                for (StarSystem s : ui().filteredSystems) {
                    if (Empire.thePlayer().sv.hasRallyPoint(s.id)) {
                        n++;
                    }
                }
                return n == 0 ? null : W.t("FLEETS_STOP_RALLIES_DESC", n);
            });
            button(b, "sa.stop_rallies", pane, "stopRalliesBox", () -> W.t("FLEETS_STOP_RALLIES"), this::rallies);
        } else if (ui.showingTransportPanel()) {
            countLine(b, pane, "sa.transports_desc", () -> {
                int n = 0;
                for (StarSystem s : ui().filteredSystems) {
                    if (Empire.thePlayer().sv.hasActiveTransport(s.id)) {
                        n++;
                    }
                }
                return n == 0 ? null : W.t("FLEETS_CANCEL_TRANSPORTS_DESC", n);
            });
            button(b, "sa.stop_transports", pane, "stopTransportsBox", () -> W.t("FLEETS_CANCEL_TRANSPORTS"),
                    this::transports);
        } else if (ui.showingSpendingPanel()) {
            b.addItem(W.id("fleets", "sa.spend_desc"), W.line(() -> {
                int n = ui().filteredSystems.size();
                return n == 0 ? W.t("FLEETS_ADJUST_SPENDING_SELECT") : W.t("FLEETS_ADJUST_SPENDING_DESC", n);
            }, pane, () -> null));
        }
    }

    private void countLine(GraphBuilder b, Component pane, String key, Supplier<String> text) {
        if (text.get() != null) {
            b.addItem(W.id("fleets", key), W.line(() -> {
                String t = text.get();
                return t == null ? "" : t;
            }, pane, () -> null));
        }
    }

    // The deploy, rally, transport and spending panels under the selections.
    private void bottomPanels(GraphBuilder b, FleetUI ui, Container data) {
        Component undeploy = showing(data, "FleetUndeployPane");
        Component deployHead = showing(data, "FleetDeployHeaderPane");
        Component deployFoot = showing(data, "FleetDeployFooterPane");
        Component rallyHead = showing(data, "SystemRallyHeaderPane");
        Component rallyFoot = showing(data, "SystemRallyFooterPane");
        Component transHead = showing(data, "SystemTransportHeaderPane");
        Component transFoot = showing(data, "SystemTransportFooterPane");
        Component spending = showing(data, "SystemMassSpendingPanel");
        if (undeploy == null && deployHead == null && rallyHead == null && transHead == null && spending == null) {
            return;
        }
        b.beginStop("fleets.action");
        b.pushContext(W.t(paneTitle(Reflect.get(ui, "currentPane"))));
        if (undeploy != null) {
            countLine(b, undeploy, "undeploy.desc", () -> {
                int n = 0;
                for (ShipFleet fl : ui().filteredFleets) {
                    if (fl.canUndeploy()) {
                        n++;
                    }
                }
                return n == 0 ? null : W.t("FLEETS_UNDEPLOYING_FLEETS", n);
            });
            button(b, "undeploy", undeploy, "stopBox", () -> W.t("FLEETS_CANCEL_DEPLOYMENTS"), this::title);
        }
        Component head = deployHead != null ? deployHead : rallyHead != null ? rallyHead : transHead;
        String desc = deployHead != null ? "FLEETS_DEPLOYING_FLEETS_DESC" : rallyHead != null
                ? "FLEETS_START_RALLIES_DESC" : "FLEETS_DEPLOYING_TRANSPORTS_DESC";
        if (head != null) {
            b.addItem(W.id("fleets", "head.desc"), W.line(() -> W.t(desc), head));
            // The target box is drawn empty until a target is picked.
            if (ui.targetSystem != null) {
                b.addItem(W.id("fleets", "target"), W.line(() -> {
                    StarSystem t = ui().targetSystem;
                    return t == null ? "" : Loc.get("ui", "empire.fleets.target", "name",
                            String.join(", ", ColonyPanes.planetLines(t, false, transHead != null)));
                }, head.getParent()));
            }
        }
        Component foot = deployFoot != null ? deployFoot : rallyFoot != null ? rallyFoot : transFoot;
        if (foot != null) {
            String start = deployFoot != null ? "FLEETS_DEPLOY_FLEETS" : rallyFoot != null ? "FLEETS_START_RALLIES"
                    : "FLEETS_DEPLOY_TRANSPORTS";
            if (rallyFoot != null) {
                // Drawn grey, and doing nothing, while the empire has no stargate (SystemMassRallyPanel).
                if (GameControls.painted(W.field(foot, "toGateBox"))) {
                    NodeVtable gate = GameControls.button(() -> W.t("FLEETS_RALLY_TO_STARGATES"),
                            () -> !Empire.thePlayer().systemsWithStargate().isEmpty(), null);
                    W.painted(gate, foot, () -> W.field(foot, "toGateBox"), () -> Speech.say(rallies()));
                    b.addItem(W.id("fleets", "to_gate"), gate);
                }
            }
            Supplier<String> result = deployFoot != null ? this::deployed : rallyFoot != null ? this::rallies
                    : this::transports;
            buttonAlways(b, "start", foot, "startBox", () -> W.t(start), result);
            button(b, "cancel", foot, "cancelBox", () -> W.t("FLEETS_CANCEL"), this::title);
        }
        if (spending != null) {
            String[] boxes = {"spending0Box", "spending25Box", "spending50Box", "spending75Box", "spendingMaxBox"};
            String[] labels = {"FLEETS_SPENDING_0", "FLEETS_SPENDING_25", "FLEETS_SPENDING_50", "FLEETS_SPENDING_75",
                    "FLEETS_SPENDING_MAX"};
            for (int i = 0; i < boxes.length; i++) {
                final String label = labels[i];
                button(b, "spend." + i, spending, boxes[i], () -> W.t(label), () -> spendingSummary());
            }
            b.addItem(W.id("fleets", "spend.desc"), W.line(() -> {
                String d = W.t("FLEETS_ADJUST_SPENDING_DESC2");
                if (!Empire.thePlayer().ignoresPlanetEnvironment()) {
                    d = d + " " + W.t("FLEETS_ADJUST_SPENDING_DESC3");
                }
                return d;
            }, spending, () -> null));
            button(b, "spend.cancel", spending, "cancelBox", () -> W.t("FLEETS_CANCEL"), this::title);
        }
        b.popContext();
    }

    private String spendingSummary() {
        List<String> parts = new ArrayList<String>();
        for (StarSystem s : ui().filteredSystems) {
            if (s.colony() != null) {
                parts.add(Loc.get("ui", "diplo.pair", "label", MapText.systemName(s), "value",
                        Loc.get("ui", "panel.percent", "pct", Math.round(s.colony().pct(0) * 100))));
            }
        }
        return String.join(", ", parts);
    }

    /** A painted button, declared when the game draws it; after its click, then is said. */
    // What a rally or transport order button changed: the selected systems that now have one (the game's count line).
    private String rallies() {
        int n = 0;
        for (StarSystem s : ui().filteredSystems) {
            if (Empire.thePlayer().sv.hasRallyPoint(s.id)) {
                n++;
            }
        }
        return n == 0 ? Loc.get("ui", "empire.fleets.no_rallies") : W.t("FLEETS_STOP_RALLIES_DESC", n);
    }

    private String deployed() {
        int n = 0;
        for (ShipFleet fl : ui().filteredFleets) {
            if (fl.isDeployed()) {
                n++;
            }
        }
        return W.t("FLEETS_UNDEPLOYING_FLEETS", n);
    }

    private String transports() {
        int n = 0;
        for (StarSystem s : ui().filteredSystems) {
            if (Empire.thePlayer().sv.hasActiveTransport(s.id)) {
                n++;
            }
        }
        return n == 0 ? Loc.get("ui", "empire.fleets.no_transports") : W.t("FLEETS_CANCEL_TRANSPORTS_DESC", n);
    }

    private void button(GraphBuilder b, String key, Component owner, String field, Supplier<String> label,
            Supplier<String> then) {
        if (owner == null || !GameControls.painted(W.field(owner, field))) {
            return;
        }
        buttonAlways(b, key, owner, field, label, then);
    }

    // A button the game may draw grey (no target yet): listed, and unavailable until it is live.
    private void buttonAlways(GraphBuilder b, String key, Component owner, String field, Supplier<String> label,
            Supplier<String> then) {
        if (owner == null) {
            return;
        }
        BooleanSupplier live = () -> GameControls.painted(W.field(owner, field));
        NodeVtable vt = GameControls.button(label, live, null);
        W.painted(vt, owner, () -> W.field(owner, field), () -> {
            if (then != null) {
                Speech.say(then.get());
            }
        });
        // Unavailable, the game draws the button grey with no box of its own: its label places it.
        vt.hotspot = new rotpa.module.game.Hotspot(owner, () -> {
            java.awt.Shape s = W.field(owner, field);
            if (GameControls.painted(s)) {
                return s.getBounds();
            }
            java.awt.Component root = rotpa.module.game.DrawnText.root();
            if (root == null || !owner.isShowing()) {
                return null;
            }
            java.awt.Rectangle area = javax.swing.SwingUtilities.convertRectangle(owner, W.whole(owner), root);
            java.awt.Rectangle r = rotpa.module.game.DrawnText.find(label.get(), area);
            return r == null ? null : javax.swing.SwingUtilities.convertRectangle(root, r, owner);
        });
        b.addItem(W.id("fleets", key), vt);
    }

    // A query filter (FleetUI.QueryFilter): its check box, and its text where clicking it changes the filter.
    private void filter(GraphBuilder b, String key, Component owner, Object filt, boolean systems) {
        if (filt == null || !Reflect.is(filt, "isVisible") || !GameControls.painted(W.field(filt, "checkBox"))) {
            return;
        }
        NodeVtable vt = GameControls.check(() -> {
            String t = Reflect.call(filt, "text");
            return t == null ? "" : t;
        }, () -> Reflect.is(filt, "isChecked"));
        Supplier<String> count = () -> systems ? W.t("FLEETS_SYSTEMS_SELECTED", ui().filteredSystems.size())
                : W.t("FLEETS_FLEETS_SELECTED", ui().filteredFleets.size());
        W.painted(vt, owner, () -> W.field(filt, "checkBox"), () -> Speech.queue(count.get()));
        if (Boolean.TRUE.equals(Reflect.call(filt, "hasAlternateText"))) {
            vt.onSecondary = null;
            NodeVtable.Click box = vt.onClick;
            vt.onClick = (button, mods) -> {
                if (button == 3) {
                    // The game's text click: the filter's other wording (negated, the next level).
                    if (!W.busy() && W.click(owner, W.field(filt, "textBox"), 1, 0)) {
                        String t = Reflect.call(filt, "text");
                        Speech.say(W.join(t, count.get()));
                    }
                    return;
                }
                box.click(button, mods);
            };
            vt.hotspot = GameControls.spot(owner, () -> W.field(filt, "checkBox"), () -> W.field(filt, "textBox"));
            W.hints(vt, () -> Hints.of().add("hint.backslash", Loc.get("ui", "empire.fleets.filter_other")).lines());
        }
        b.addItem(W.id("fleets", key), vt);
    }

    private static Component showing(Container c, String simpleName) {
        if (c == null) {
            return null;
        }
        for (Component child : c.getComponents()) {
            if (child.getClass().getSimpleName().equals(simpleName) && child.isShowing()) {
                return child;
            }
            if (child instanceof Container) {
                Component f = showing((Container) child, simpleName);
                if (f != null) {
                    return f;
                }
            }
        }
        return null;
    }

    static List<String> list(String... s) {
        return Arrays.asList(s);
    }

    // Text the query panes draw with no shape of their own (the selected
    // count, "Filter by:", the design headings): the band of the pane between
    // the shapes drawn just above and just below it.
    private static java.util.function.Supplier<java.awt.Shape> between(Component pane,
            java.util.function.Supplier<? extends java.awt.Shape> above,
            java.util.function.Supplier<? extends java.awt.Shape> below) {
        return () -> {
            java.awt.Shape a = above.get();
            java.awt.Shape c = below.get();
            if (pane == null || a == null || c == null) {
                return null;
            }
            int top = a.getBounds().y + a.getBounds().height;
            int bottom = c.getBounds().y;
            return bottom > top ? new java.awt.Rectangle(0, top, pane.getWidth(), bottom - top) : null;
        };
    }

    // The line drawn just above a shape: a band of its height over it.
    private static java.util.function.Supplier<java.awt.Shape> above(Component pane,
            java.util.function.Supplier<? extends java.awt.Shape> below) {
        return () -> {
            java.awt.Shape c = below.get();
            if (pane == null || c == null) {
                return null;
            }
            java.awt.Rectangle r = c.getBounds();
            return new java.awt.Rectangle(0, Math.max(0, r.y - r.height), pane.getWidth(), r.height);
        };
    }
}
