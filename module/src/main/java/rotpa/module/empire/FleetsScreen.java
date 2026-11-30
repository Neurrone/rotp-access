package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import rotp.ui.fleets.FleetMassDeployPanel;
import rotp.ui.fleets.FleetUI;
import rotp.ui.fleets.SystemMassRallyPanel;
import rotp.ui.fleets.SystemMassTransportPanel;
import rotp.ui.main.GalaxyMapPanel;
import rotpa.contracts.ModLog;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.map.ScannerCategory;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.map.GalaxyMap;
import rotpa.module.map.HostOrder;
import rotpa.module.map.MapHosts;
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
    // The module's one Fleets screen (a reload makes a new one), for its keys.
    static FleetsScreen current;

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

    // What a click takes on this map now (FleetUI.clickSystem / clickFleet):
    // the query pane takes your colonies and assignable fleets; the deploy
    // pane assignable fleets and stars; the rally and transport panes stars;
    // the spending pane nothing.
    @Override
    public String refusal(Sprite s) {
        FleetUI ui = ui();
        Empire pl = Empire.thePlayer();
        boolean fleetsTaken = ui.showingQueryPanel() || "Deploy".equals(Reflect.get(ui, "currentPane"));
        if (s instanceof ShipFleet && fleetsTaken) {
            ShipFleet fl = (ShipFleet) s;
            return pl.assignableFleets().contains(fl) ? null
                    : Loc.get("ui", "empire.fleets.not_assignable", "name", MapText.fleetTitle(fl));
        }
        if (!(s instanceof StarSystem) || "Spending".equals(Reflect.get(ui, "currentPane"))) {
            return Loc.get("ui", "state.unavailable");
        }
        StarSystem sys = (StarSystem) s;
        if (ui.showingQueryPanel() && !(pl.sv.isColonized(sys.id) && pl.sv.empire(sys.id) == pl)) {
            return Loc.get("ui", "empire.fleets.not_colony", "name", MapText.systemName(sys));
        }
        return null;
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
            // (The one the map counts as the selection says "selected" already.)
            if (ui.filteredSystems.contains(ref)) {
                if (ref != selection()) {
                    parts.add(Loc.get("ui", "state.selected"));
                }
            } else if (ui.selectedSystems.contains(ref)) {
                parts.add(Loc.get("ui", "empire.fleets.filtered_out"));
            }
            if (ui.targetSystem == ref) {
                parts.add(Loc.get("ui", "empire.fleets.is_target"));
            }
            StarSystem rally = rallyDest((StarSystem) ref);
            if (rally != null) {
                parts.add(Loc.get("ui", "empire.fleets.rallying", "place", MapText.place(rally)));
            }
        } else if (ref instanceof ShipFleet) {
            if (ui.filteredFleets.contains(ref)) {
                if (ref != selection()) {
                    parts.add(Loc.get("ui", "state.selected"));
                }
            } else if (ui.selectedFleets.contains(ref)) {
                parts.add(Loc.get("ui", "empire.fleets.filtered_out"));
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    // ---- rally lines ----

    /**
     * Where the colony's rally line goes, as this map draws it (its purple
     * ShipRelocationSprite: FleetUI draws every one), or null: only the
     * player's own colonies have one.
     */
    static StarSystem rallyDest(StarSystem sys) {
        Empire pl = Empire.thePlayer();
        if (sys == null || pl.sv.empire(sys.id) != pl || !pl.sv.isColonized(sys.id)) {
            return null;
        }
        return sys.rallySprite().starSystem();
    }

    // ---- the selection ----

    private static List<String> systemNames(List<StarSystem> systems) {
        List<String> out = new ArrayList<String>();
        for (StarSystem s : new ArrayList<StarSystem>(systems)) {
            out.add(MapText.systemName(s));
        }
        return out;
    }

    private static List<String> fleetNames(List<ShipFleet> fleets) {
        List<String> out = new ArrayList<String>();
        for (ShipFleet fl : new ArrayList<ShipFleet>(fleets)) {
            out.add(MapText.fleetName(fl));
        }
        return out;
    }

    /** What the game draws as selected: the filtered colonies, then the filtered fleets. */
    @Override
    public List<IMappedObject> selectionList() {
        FleetUI ui = ui();
        if (ui == null) {
            return null;
        }
        List<IMappedObject> out = new ArrayList<IMappedObject>(ui.filteredSystems);
        out.addAll(ui.filteredFleets);
        return out;
    }

    /** /: the whole selection when there are several ("5 selected: Fierias, Thuban, ..."). */
    @Override
    public String selectionSummary() {
        FleetUI ui = ui();
        if (ui == null || ui.filteredSystems.size() + ui.filteredFleets.size() < 2) {
            return null;
        }
        List<String> names = systemNames(ui.filteredSystems);
        names.addAll(fleetNames(ui.filteredFleets));
        String text = Loc.get("ui", "empire.fleets.selection_summary", "count", names.size(),
                "names", String.join(", ", names));
        if (ui.targetSystem != null) {
            text = text + ". " + Loc.get("ui", "empire.fleets.target", "name", MapText.place(ui.targetSystem));
        }
        return text;
    }

    /** The scanner's first category here: the selection (what the game draws as selected). */
    @Override
    public ScannerCategory scannerCategory() {
        List<ScannerCategory.Sub> subs = new ArrayList<ScannerCategory.Sub>();
        subs.add(new ScannerCategory.Sub("selection.colonies",
                () -> Loc.get("ui", "scan.sub.selection.colonies"), 0, e -> {
                    StarSystem sys = MapHosts.system(e);
                    FleetUI ui = ui();
                    return sys != null && ui != null && ui.filteredSystems.contains(sys);
                }));
        subs.add(new ScannerCategory.Sub("selection.fleets",
                () -> Loc.get("ui", "scan.sub.selection.fleets"), 1, e -> {
                    ShipFleet fl = MapHosts.fleet(e);
                    FleetUI ui = ui();
                    return fl != null && ui != null && ui.filteredFleets.contains(fl);
                }));
        return ScannerCategory.of("selection", () -> Loc.get("ui", "scan.cat.selection"), subs);
    }

    /** Systems > Rally points: the colonies this map draws a rally line from. */
    @Override
    public List<ScannerCategory.Sub> systemSubcategories() {
        return Collections.singletonList(new ScannerCategory.Sub("rally_points",
                () -> Loc.get("ui", "scan.sub.rally_points"), 8, e -> rallyDest(MapHosts.system(e)) != null));
    }

    // ---- box select ([ and ]: the game's right-drag) ----

    // The first corner ({east, north, size}), or null.
    private int[] corner;

    boolean onMap() {
        return map.cursorActive() && cursorActive();
    }

    void boxStart() {
        corner = map.cursorCell();
        Speech.say(Loc.get("ui", "empire.fleets.box.start", "coords",
                GalaxyMap.coordsText(corner[0], corner[1])));
    }

    /**
     * ] (Shift: deselect): the rectangle of cells between the first corner and
     * the cursor through the game's own FleetUI.dragSelect, one thing at a
     * time at the point the game draws it, so the game's rules apply (its own
     * colonies, its assignable fleets) and the rectangle is the cells'.
     */
    void boxApply(boolean deselect) {
        if (corner == null) {
            Speech.say(Loc.get("ui", "empire.fleets.box.no_corner"));
            return;
        }
        if (W.busy()) {
            return;
        }
        FleetUI ui = ui();
        int[] a = corner;
        corner = null;
        GalaxyMapPanel gm = ui.map();
        Empire pl = Empire.thePlayer();
        Set<Object> eligible = new HashSet<Object>();
        if (deselect) {
            eligible.addAll(ui.selectedSystems);
            eligible.addAll(ui.selectedFleets);
        } else {
            eligible.addAll(pl.allColonizedSystems());
            eligible.addAll(pl.assignableFleets());
        }
        List<StarSystem> sysBefore = new ArrayList<StarSystem>(ui.selectedSystems);
        List<ShipFleet> flBefore = new ArrayList<ShipFleet>(ui.selectedFleets);
        for (Object o : map.thingsBetween(a, map.cursorCell())) {
            if (!eligible.contains(o)) {
                continue;
            }
            Sprite sp = (Sprite) o;
            int x = sp.mapX(gm);
            int y = sp.mapY(gm);
            ui.dragSelect(x - 1, y - 1, x + 1, y + 1, deselect);
        }
        ui.repaint();
        List<StarSystem> sysChanged = new ArrayList<StarSystem>();
        List<ShipFleet> flChanged = new ArrayList<ShipFleet>();
        List<StarSystem> sysFrom = deselect ? sysBefore : ui.selectedSystems;
        List<StarSystem> sysOther = deselect ? ui.selectedSystems : sysBefore;
        for (StarSystem s : sysFrom) {
            if (!sysOther.contains(s)) {
                sysChanged.add(s);
            }
        }
        List<ShipFleet> flFrom = deselect ? flBefore : ui.selectedFleets;
        List<ShipFleet> flOther = deselect ? ui.selectedFleets : flBefore;
        for (ShipFleet f : flFrom) {
            if (!flOther.contains(f)) {
                flChanged.add(f);
            }
        }
        int total = ui.filteredSystems.size() + ui.filteredFleets.size();
        if (sysChanged.isEmpty() && flChanged.isEmpty()) {
            Speech.say(Loc.get("ui", deselect ? "empire.fleets.box.none_removed" : "empire.fleets.box.none_selected",
                    "count", total));
            return;
        }
        List<String> what = new ArrayList<String>();
        if (!sysChanged.isEmpty()) {
            what.add(Loc.plural("ui", "empire.fleets.colonies", sysChanged.size()));
        }
        if (!flChanged.isEmpty()) {
            what.add(Loc.plural("ui", "empire.fleets.fleets", flChanged.size()));
        }
        List<String> names = systemNames(sysChanged);
        names.addAll(fleetNames(flChanged));
        Speech.say(Loc.get("ui", deselect ? "empire.fleets.box.removed" : "empire.fleets.box.selected",
                "what", what.size() == 1 ? what.get(0)
                        : Loc.get("ui", "empire.fleets.and", "a", what.get(0), "b", what.get(1)),
                "names", String.join(", ", names), "count", total));
    }

    @Override
    public String screenName() {
        corner = null; // a fresh visit: no corner from before
        return super.screenName();
    }

    /** The Fleets map's own keys (owner-approved 2026-11-30; the game binds neither): box select. */
    static void registerKeys(InputRegistry keys, FleetsScreen fleets) {
        BooleanSupplier on = fleets::onMap;
        keys.register(InputAction.of("fleets.box.start", "help.fleets.box.start")
                .bind(KeyChord.of(KeyEvent.VK_OPEN_BRACKET, "key.open_bracket"))
                .when(on).handle(d -> fleets.boxStart()));
        keys.register(InputAction.of("fleets.box.select", "help.fleets.box.select")
                .bind(KeyChord.of(KeyEvent.VK_CLOSE_BRACKET, "key.close_bracket"))
                .when(on).handle(d -> fleets.boxApply(false)));
        keys.register(InputAction.of("fleets.box.deselect", "help.fleets.box.deselect")
                .bind(KeyChord.of(KeyEvent.VK_CLOSE_BRACKET, "key.close_bracket").shift())
                .when(on).handle(d -> fleets.boxApply(true)));
    }

    // ---- choosing a destination (targeting on this map) ----

    /** The pane waiting for a destination star (Rally, Deploy, Transport), or null. */
    private String destPane() {
        FleetUI ui = ui();
        if (ui == null) {
            return null;
        }
        String pane = Reflect.get(ui, "currentPane");
        return "Rally".equals(pane) || "Deploy".equals(pane) || "Transport".equals(pane) ? pane : null;
    }

    // A pane button opened a pane: its destination is chosen on the map (its landing says the instruction).
    private String startOrder() {
        if (destPane() == null) {
            return title();
        }
        nav.focusStop(MAP);
        return null;
    }

    @Override
    void onMapFocus() {
        String pane = destPane();
        if (pane != null && !map.hostTargeting() && shown()) {
            map.startHostTargeting(new Order(pane), false);
        }
    }

    /** Escape on the map: a pending box corner drops; an open pane backs out as its Cancel button does. */
    @Override
    public boolean onCancel() {
        if (!inPanels() && nav.screen() == this) {
            if (corner != null) {
                corner = null;
                Speech.say(Loc.get("ui", "empire.fleets.box.cancelled"));
                return true;
            }
            FleetUI ui = ui();
            String pane = ui == null ? null : Reflect.get(ui, "currentPane");
            if (pane != null && !ui.showingQueryPanel()) {
                cancelPane(ui, pane);
                return true;
            }
        }
        return super.onCancel();
    }

    // The pane's own Cancel button (owner-approved override of the game's Escape here, 2026-11-30).
    private void cancelPane(FleetUI ui, String pane) {
        map.endHostTargeting();
        Container data = Reflect.get(ui, "dataPanel");
        String footer = "Rally".equals(pane) ? "SystemRallyFooterPane" : "Deploy".equals(pane)
                ? "FleetDeployFooterPane" : "Transport".equals(pane) ? "SystemTransportFooterPane"
                : "SystemMassSpendingPanel";
        Component c = showing(data, footer);
        if (c == null || !W.click(c, W.field(c, "cancelBox"), 1, 0)) {
            ModLog.error("fleets: no Cancel button drawn for pane " + pane, null);
            return;
        }
        Speech.say(Loc.get("ui", "empire.fleets.pane_cancelled", "pane", W.t(paneTitle(pane))));
    }

    /** The order of a destination pane, read live from FleetUI on every call. */
    private final class Order implements HostOrder {
        private final String pane;

        Order(String pane) {
            this.pane = pane;
        }

        private boolean rally() {
            return "Rally".equals(pane);
        }

        private boolean deploy() {
            return "Deploy".equals(pane);
        }

        private int count() {
            FleetUI ui = ui();
            return deploy() ? ui.filteredFleets.size() : ui.filteredSystems.size();
        }

        @Override
        public boolean present() {
            FleetUI ui = ui();
            return ui != null && shown() && pane.equals(Reflect.get(ui, "currentPane"));
        }

        @Override
        public String instruction() {
            String key = rally() ? "empire.fleets.target.rally" : deploy() ? "empire.fleets.target.deploy"
                    : "empire.fleets.target.transport";
            return Loc.plural("ui", key, count());
        }

        // The game's own check (canStartRallies, canDeployFleets, canDeployTransports), which
        // reads the hovered star first: asked with the star as the hover, then put back.
        @Override
        public boolean valid(StarSystem sys) {
            FleetUI ui = ui();
            if (ui == null || sys == null) {
                return false;
            }
            StarSystem old = ui.hoverSystem;
            ui.hoverSystem = sys;
            try {
                if (rally()) {
                    return ((SystemMassRallyPanel) Reflect.get(ui, "massRallyPanel")).canStartRallies();
                }
                if (deploy()) {
                    return ((FleetMassDeployPanel) Reflect.get(ui, "massDeployPanel")).canDeployFleets();
                }
                return ((SystemMassTransportPanel) Reflect.get(ui, "massTransportPanel")).canDeployTransports();
            } finally {
                ui.hoverSystem = old;
            }
        }

        // Each selected source's travel turns to the star (rallies only from colonies building ships).
        private List<Integer> turns(StarSystem sys) {
            FleetUI ui = ui();
            List<Integer> out = new ArrayList<Integer>();
            if (deploy()) {
                for (ShipFleet fl : new ArrayList<ShipFleet>(ui.filteredFleets)) {
                    if (fl.canSend() && !(!fl.inTransit() && fl.system() == sys)) { // not one already at the star
                        out.add(fl.travelTurnsAdjusted(sys));
                    }
                }
                return out;
            }
            for (StarSystem from : new ArrayList<StarSystem>(ui.filteredSystems)) {
                if (from == sys || from.colony() == null) {
                    continue;
                }
                try {
                    float t = rally() ? from.rallyTimeTo(sys) : from.transportTimeTo(sys);
                    if (t >= 0) {
                        out.add((int) Math.ceil(t));
                    }
                } catch (RuntimeException e) {
                    ModLog.error("fleets: travel time " + from.name() + " -> " + sys.name(), e);
                }
            }
            return out;
        }

        @Override
        public String turnsText(StarSystem sys) {
            List<Integer> t = turns(sys);
            if (t.isEmpty()) {
                return null;
            }
            int min = Collections.min(t);
            int max = Collections.max(t);
            return min == max ? Loc.plural("ui", "target.turns", min)
                    : Loc.get("ui", "empire.fleets.turns.range", "min", min, "max", max);
        }

        @Override
        public double sortKey(StarSystem sys) {
            List<Integer> t = turns(sys);
            return t.isEmpty() ? Double.NaN : Collections.max(t);
        }

        @Override
        public Boolean inRange(float x, float y) {
            return null; // several sources: no one range
        }

        @Override
        public String preview(StarSystem sys) {
            FleetUI ui = ui();
            int n = count();
            if (n == 0) {
                return Loc.get("ui", deploy() ? "empire.fleets.none_fleets" : "empire.fleets.none_systems");
            }
            if (valid(sys)) {
                String what = Loc.plural("ui", deploy() ? "empire.fleets.fleets" : "empire.fleets.colonies", n);
                String t = turnsText(sys);
                return t == null ? what : what + ", " + t;
            }
            if (rally()) {
                return W.t("MAIN_RALLY_ERROR");
            }
            if (deploy()) {
                List<String> out = new ArrayList<String>();
                List<String> retreat = new ArrayList<String>();
                for (ShipFleet fl : new ArrayList<ShipFleet>(ui.filteredFleets)) {
                    if (!fl.canReach(sys)) {
                        out.add(MapText.fleetName(fl));
                    } else if (!fl.canMassDeployTo(sys)) {
                        retreat.add(MapText.fleetName(fl));
                    }
                }
                List<String> why = new ArrayList<String>();
                if (!out.isEmpty()) {
                    why.add(Loc.get("ui", "empire.fleets.cannot_reach", "names", String.join(", ", out)));
                }
                if (!retreat.isEmpty()) {
                    why.add(Loc.get("ui", "empire.fleets.cannot_retreat", "names", String.join(", ", retreat)));
                }
                return why.isEmpty() ? Loc.get("ui", "empire.fleets.invalid") : String.join(". ", why);
            }
            if (ui.filteredSystems.size() == 1 && ui.filteredSystems.contains(sys)) {
                return Loc.get("ui", "target.same_system");
            }
            String why = MapText.transportRefusal(sys);
            return why == null ? Loc.get("ui", "empire.fleets.invalid") : why;
        }

        @Override
        public float[] routeOrigin() {
            FleetUI ui = ui();
            if (deploy()) {
                return ui.filteredFleets.size() == 1
                        ? new float[] {ui.filteredFleets.get(0).x(), ui.filteredFleets.get(0).y()} : null;
            }
            return ui.filteredSystems.size() == 1
                    ? new float[] {ui.filteredSystems.get(0).x(), ui.filteredSystems.get(0).y()} : null;
        }

        @Override
        public String commit(StarSystem sys) {
            FleetUI ui = ui();
            if (!rally() && !deploy()) {
                // The game's click picks the target and opens its transports dialog.
                ui.clickingOnSprite(sys, 1, false, true, false, null);
                ui.repaint();
                return transportsDialogOpen(ui) ? "" : null;
            }
            // As the mouse does it: over the star, the click, then off it (the
            // game then draws the routes to the target it keeps).
            ui.hoveringOverSprite(sys);
            ui.clickingOnSprite(sys, 1, false, true, false, null);
            ui.hoveringOverSprite(null);
            ui.map().clearHoverSprite();
            ui.repaint();
            return ui.targetSystem == sys
                    ? Loc.get("ui", "empire.fleets.target", "name", MapText.place(sys)) : null;
        }

        @Override
        public void after() {
            if (rally() || deploy()) {
                nav.focusNode(W.id("fleets", "start"), true, false); // the game still waits for its confirm
            }
        }

        @Override
        public void endPreview() {
            FleetUI ui = ui();
            if (ui == null) {
                return;
            }
            if (ui.lastHoveringSprite() != null) {
                ui.hoveringOverSprite(null);
            }
            ui.map().clearHoverSprite();
            ui.repaint();
        }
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
            b.addItem(W.id("fleets", "sys.count"), W.details(W.line(() -> W.t("FLEETS_SYSTEMS_SELECTED",
                    ui().filteredSystems.size()), sysQuery, above(sysQuery, () -> W.field(sysQuery, "selectAllBox"))),
                    () -> systemNames(ui().filteredSystems)));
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
            b.addItem(W.id("fleets", "fl.count"), W.details(W.line(() -> W.t("FLEETS_FLEETS_SELECTED",
                    ui().filteredFleets.size()), fleetQuery, above(fleetQuery, () -> W.field(fleetQuery, "selectAllBox"))),
                    () -> fleetNames(ui().filteredFleets)));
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
            // Drawn grey with no fleet selected, yet its click still opens the deploy pane
            // (FleetMassQueryPanel.FleetAction): read as drawn, the click left to the game.
            button(b, "fl.deploy", fleetAction, "deployBox", () -> W.t("FLEETS_DEPLOY_FLEETS"),
                    () -> !ui().filteredFleets.isEmpty(), false, this::startOrder);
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
            // Drawn grey, and doing nothing, while the empire cannot rally or send transports
            // (SystemMassQueryPanel's rallyPointEnabled / transportEnabled).
            button(b, "sa.rally", pane, "rallyPointBox", () -> W.t("FLEETS_RELOCATE_LABEL"),
                    () -> Empire.thePlayer().canRallyFleets(), this::startOrder);
            button(b, "sa.spending", pane, "spendingBox", () -> W.t("FLEETS_SPENDING_LABEL"), this::title);
            button(b, "sa.transports", pane, "transportBox", () -> W.t("FLEETS_TRANSPORTS_LABEL"),
                    () -> Empire.thePlayer().canSendTransports(), this::startOrder);
            return;
        }
        String cur = Reflect.get(ui, "currentPane");
        b.addItem(W.id("fleets", "sa.title"), W.drawnLine(() -> W.t(paneTitle(cur))));
        if (ui.showingRallyPanel()) {
            NodeVtable chain = GameControls.check(() -> W.t("MAIN_RALLY_CHAIN"), () -> ui().chainRally());
            W.painted(chain, pane, () -> W.field(pane, "chainRallyBox"), null);
            b.addItem(W.id("fleets", "sa.chain"), chain);
            countLine(b, pane, "sa.rallies", "stopRalliesBox", () -> {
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
            countLine(b, pane, "sa.transports_desc", "stopTransportsBox", () -> {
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
            }, pane, () -> {
                // drawShipSpendingHeader: the band along the pane's foot.
                int band = rotp.ui.RotPUI.scaledSize(70);
                return new java.awt.Rectangle(0, Math.max(0, pane.getHeight() - band), pane.getWidth(),
                        Math.min(band, pane.getHeight()));
            }));
        }
    }

    // A count the game draws (wrapped, with no shape of its own) just above the button it goes with.
    private void countLine(GraphBuilder b, Component pane, String key, String button, Supplier<String> text) {
        if (text.get() != null) {
            b.addItem(W.id("fleets", key), W.line(() -> {
                String t = text.get();
                return t == null ? "" : t;
            }, pane, () -> {
                Shape box = W.field(pane, button);
                if (!GameControls.painted(box)) {
                    return null;
                }
                int bottom = box.getBounds().y;
                int top = Math.max(0, bottom - rotp.ui.RotPUI.scaledSize(40));
                return new java.awt.Rectangle(0, top, pane.getWidth(), bottom - top);
            }));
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
            countLine(b, undeploy, "undeploy.desc", "stopBox", () -> {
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
            // The system the pane shows (systemViewToDisplay: the hovered star while
            // targeting previews it, else the target); drawn empty with neither.
            if (ui.targetSystem != null || ui.hoverSystem != null) {
                NodeVtable tvt = W.line(() -> {
                    FleetUI u = ui();
                    StarSystem shown = u.hoverSystem != null ? u.hoverSystem : u.targetSystem;
                    if (shown == null) {
                        return "";
                    }
                    String lines = String.join(", ", ColonyPanes.planetLines(shown, false, transHead != null));
                    return shown == u.targetSystem ? Loc.get("ui", "empire.fleets.target", "name", lines) : lines;
                }, head.getParent());
                Component graphic = showing(data, "SystemGraphicPane");
                if (graphic != null) {
                    // Its picture (star and planet: the game's details on hover).
                    tvt.hotspot = GameControls.spot(graphic, () -> W.field(graphic, "planetCircle"),
                            () -> W.field(graphic, "starCircle"));
                }
                b.addItem(W.id("fleets", "target"), tvt);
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
            // The order done, the game shows its query card again: focus to its first line (its selected count).
            buttonAlways(b, "start", foot, "startBox", () -> W.t(start), () -> {
                String r = result.get();
                if (ui().showingQueryPanel()) {
                    Speech.say(r);
                    nav.focusNode(W.id("fleets", "sys.count"), true, false);
                    return null;
                }
                return r;
            });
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

    // A button the game always draws, greyed (and doing nothing) while live is false: listed, read as unavailable.
    private void button(GraphBuilder b, String key, Component owner, String field, Supplier<String> label,
            BooleanSupplier live, Supplier<String> then) {
        button(b, key, owner, field, label, live, true, then);
    }

    // blocks: the game's click does nothing while greyed (said instead); else the click is still the game's.
    private void button(GraphBuilder b, String key, Component owner, String field, Supplier<String> label,
            BooleanSupplier live, boolean blocks, Supplier<String> then) {
        if (owner == null || !GameControls.painted(W.field(owner, field))) {
            return;
        }
        NodeVtable vt = GameControls.button(label, live, null);
        W.painted(vt, owner, () -> W.field(owner, field), () -> {
            if (blocks && !live.getAsBoolean()) {
                return;
            }
            String t = then == null ? null : then.get();
            if (t != null) {
                Speech.say(t);
            }
        });
        NodeVtable.Click click = vt.onClick;
        vt.onClick = (btn, mods) -> {
            if (blocks && btn == 1 && !live.getAsBoolean()) {
                Speech.say(Loc.get("ui", "state.unavailable")); // the game's click does nothing
                return;
            }
            click.click(btn, mods);
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        b.addItem(W.id("fleets", key), vt);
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
            String t = then == null ? null : then.get();
            if (t != null) {
                Speech.say(t);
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
