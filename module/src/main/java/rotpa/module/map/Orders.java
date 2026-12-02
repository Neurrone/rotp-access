package rotpa.module.map;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.model.Sprite;
import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.main.FleetPanel;
import rotp.ui.main.MainUI;
import rotp.ui.main.TransportDeploymentPanel;
import rotp.ui.sprites.ShipRelocationSprite;
import rotp.ui.sprites.SystemTransportSprite;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Narrate;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.settings.Events;

/**
 * The orders of the side panel: the fleet panel's ship counts and its move
 * order, the colony's order actions (transports, abandon, rally points), and
 * the order cards the game shows while one is being given (sending
 * transports, setting a rally point). Each control reads the game when
 * spoken, acts through the game's own panel or model call, and confirms by
 * reading the game back. Only what is valid right now is listed.
 */
final class Orders {
    private Orders() {
    }

    static ControlId actionId(Object key) {
        return ControlId.structural(CompositeKey.of("action", key));
    }

    static final ControlId AMOUNT = ControlId.structural(CompositeKey.of("order", "amount"));

    // ---- building blocks ----

    static void action(GraphBuilder b, Object key, Supplier<String> label, Hotspot spot, Runnable run) {
        NodeVtable vt = GameControls.button(label, null, null);
        vt.onActivate = () -> {
            if (GameSession.performingTurn()) {
                Speech.say(Loc.get("ui", "turn.busy"));
                return;
            }
            try {
                run.run();
            } catch (RuntimeException e) {
                ModLog.error("order action " + key + " failed", e);
                Speech.say(Loc.get("ui", "target.failed"));
            }
        };
        vt.hotspot = spot;
        b.addItem(actionId(key), vt);
    }

    private static void line(GraphBuilder b, Object key, Supplier<String> text, Hotspot spot) {
        NodeVtable vt = GameControls.text(text);
        vt.hotspot = spot;
        b.addItem(ControlId.structural(CompositeKey.of("order", key)), vt);
    }

    private static void repaint() {
        MainUI main = GameMap.mainUI();
        if (main != null) {
            main.repaint();
        }
    }

    /** An order given (transports sent, a rally point set or stopped): spoken and logged. */
    private static void said(String text) {
        Narrate.say(Events.RESULT, text);
    }

    /** A readback that changes nothing lasting (a ship count, a cancel, a refusal): spoken only. */
    private static void echoed(String text) {
        Narrate.announce(Events.RESULT, text);
    }

    // ---- fleets ----

    private static FleetPanel fleetPanel() {
        return GameMap.mainUI().displayPanel().fleetPane();
    }

    private static Component fleetDetail() {
        return SidePanes.find("FleetDetailPane");
    }

    /** The fleet panel holds this fleet (its counts and orders are this fleet's). */
    static boolean panelHolds(ShipFleet fl) {
        return Targeting.selectedFleet() == fl;
    }

    // The ships of a design the order would send (the panel's per-design adjustment applied).
    private static int sending(ShipFleet fl, int designId) {
        int[] adj = Reflect.get(fleetPanel(), "stackAdjustment");
        int n = fl.num(designId);
        return adj == null ? n : Math.max(0, n + adj[designId]);
    }

    /** The fleet panel's ship counts (sending of each design), with All and None. */
    /** The fleet's ship counts are controls (the fleet panel shows its adjust arrows). */
    static boolean countsShown(ShipFleet fl) {
        Empire pl = GameMap.player();
        // As FleetPanel: the arrows show whenever the fleet can be adjusted, deployed or in orbit.
        return fl.empId() == pl.id && fl.canBeAdjustedBy(pl) && panelHolds(fl);
    }

    static void fleetCounts(GraphBuilder b, final ShipFleet fl) {
        final Empire pl = GameMap.player();
        if (!countsShown(fl)) {
            return;
        }
        b.beginStop("ships");
        b.pushContext(GameText.t("MAIN_FLEET_DEPLOYMENT"));
        int visible = 0;
        while (fl.visibleDesign(pl.id, visible) != null) {
            visible++;
        }
        for (int i = 0; i < visible; i++) {
            final int index = i;
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.SLIDER;
            Supplier<String> text = () -> {
                ShipDesign d = fl.visibleDesign(pl.id, index);
                if (d == null) {
                    return "";
                }
                // As FleetDetailPane.drawShip writes it: "6", or "3/6" while fewer are chosen.
                int sending = sending(fl, d.id());
                int all = fl.num(d.id());
                return sending == all ? String.valueOf(all)
                        : GameText.t("MAIN_FLEET_SHIP_COUNT", String.valueOf(sending), String.valueOf(all));
            };
            Supplier<String> design = () -> {
                ShipDesign d = fl.visibleDesign(pl.id, index);
                return d == null ? "" : d.name();
            };
            vt.announcements = Arrays.asList(new NodeAnnouncement(design, false, AnnouncementKinds.LABEL),
                    new NodeAnnouncement(text, true, AnnouncementKinds.VALUE));
            vt.stateText = text;
            rotpa.module.game.Sliders.withEnds(vt);
            vt.onAdjust = (sign, large) -> {
                if (GameSession.performingTurn()) {
                    Speech.say(Loc.get("ui", "turn.busy"));
                    return;
                }
                ShipDesign d = fl.visibleDesign(pl.id, index);
                if (d == null || !panelHolds(fl)) {
                    return;
                }
                int now = sending(fl, d.id());
                int next = Math.max(0, Math.min(fl.num(d.id()), now + sign * (large ? 5 : 1)));
                setCounts(fl, index, next);
            };
            final int slot = i;
            vt.hotspot = new Hotspot(GameMap.mainUI().displayPanel(), () -> {
                Component c = fleetDetail();
                Rectangle[] boxes = c == null ? null : Reflect.get(c, "shipBox");
                if (boxes == null || slot >= boxes.length || boxes[slot] == null || boxes[slot].width <= 0) {
                    return null;
                }
                Rectangle r = new Rectangle(boxes[slot]);
                for (String f : new String[] {"minBoxH", "maxBoxH", "downBoxH", "upBoxH"}) {
                    Rectangle[] arr = Reflect.get(c, f);
                    if (arr != null && slot < arr.length && arr[slot] != null && arr[slot].width > 0) {
                        r = r.union(arr[slot]);
                    }
                }
                return javax.swing.SwingUtilities.convertRectangle(c, r, GameMap.mainUI().displayPanel());
            });
            b.addItem(ControlId.structural(CompositeKey.of("order", "count", i)), vt);
        }
        if (visible > 0) {
            action(b, "fleet.all", () -> GameText.t("MAIN_FLEET_SELECT_ALL"),
                    SidePanes.spot(Orders::fleetDetail, "maxAllBoxH"), () -> setAll(fl, true));
            action(b, "fleet.none", () -> Loc.get("ui", "order.select_none"),
                    SidePanes.spot(Orders::fleetDetail, "minAllBoxH"), () -> setAll(fl, false));
        }
        b.popContext();
    }

    // Counts in the panel's visible-design order (FleetPanel.newAdjustedFleet, the VIP console's path).
    private static void setCounts(ShipFleet fl, int index, int count) {
        Empire pl = GameMap.player();
        List<Integer> counts = new ArrayList<Integer>();
        for (int i = 0; fl.visibleDesign(pl.id, i) != null; i++) {
            ShipDesign d = fl.visibleDesign(pl.id, i);
            counts.add(i == index ? count : sending(fl, d.id()));
        }
        fleetPanel().newAdjustedFleet(counts);
        repaint();
    }

    private static void setAll(ShipFleet fl, boolean all) {
        if (!panelHolds(fl)) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        Empire pl = GameMap.player();
        List<Integer> counts = new ArrayList<Integer>();
        int total = 0;
        for (int i = 0; fl.visibleDesign(pl.id, i) != null; i++) {
            int n = all ? fl.num(fl.visibleDesign(pl.id, i).id()) : 0;
            counts.add(n);
            total += n;
        }
        fleetPanel().newAdjustedFleet(counts);
        repaint();
        echoed(Loc.plural("ui", "order.sending", total));
    }

    /** The fleet's move order (orbiting: Move; deployed: change destination; in flight: redirect; retreat). */
    static void fleetMove(GraphBuilder b, final GalaxyMap map, final ShipFleet fl) {
        Empire pl = GameMap.player();
        if (!fl.canBeSentBy(pl) || !panelHolds(fl)) {
            return;
        }
        ShipFleet sending = Targeting.sendingFleet();
        if (sending == null || sending.isEmpty()) {
            return; // no ships chosen: nothing to send
        }
        String key = fl.isRetreatingThisTurn() ? "action.retreat_to" : fl.inTransit() ? "action.redirect"
                : fl.isDeployed() ? "action.change_destination" : "action.move";
        final ControlId back = actionId("fleet.move");
        // While a destination is being chosen and the panel shows a valid one, the
        // game's button is "Deploy Fleet" (FleetButtonPane): it sends to that star.
        java.util.function.BooleanSupplier deploy = () -> {
            StarSystem shown = Examine.displayedDestination();
            return map.targeting() != null && shown != null && fl.canReach(shown) && fl.canSendTo(shown.id);
        };
        action(b, "fleet.move", () -> deploy.getAsBoolean() ? GameText.t("MAIN_FLEET_DEPLOY_FLEET")
                : Loc.get("ui", key), SidePanes.spot(() -> SidePanes.find("FleetButtonPane"),
                "deployBox", "undeployBox"),
                () -> {
                    if (deploy.getAsBoolean()) {
                        map.commitFromPanel();
                    } else {
                        map.startTargeting(new Targeting(Targeting.Kind.FLEET, -1, back, false));
                    }
                });
    }

    /** The colony's order actions (EmpireShipPane's buttons and the map's rally gestures). */
    static void colonyOrders(GraphBuilder b, final GalaxyMap map, final StarSystem sys) {
        final Empire pl = GameMap.player();
        final int id = sys.id;
        Supplier<Component> shipPane = () -> SidePanes.find("EmpireShipPane");
        if (pl.canSendTransportsFrom(sys)) {
            action(b, "transports", () -> GameText.t("MAIN_COLONY_TRANSPORTS_LABEL"),
                    SidePanes.spot(shipPane, "transportBox"), () -> {
                        TransportDeploymentPanel.enableAbandon = false;
                        startOrder(map, sys.transportSprite(), Targeting.Kind.TRANSPORT, id, "transports");
                    });
            action(b, "abandon", () -> GameText.t("MAIN_COLONY_ABANDON_LABEL"),
                    SidePanes.spot(shipPane, "abandonBox"), () -> {
                        TransportDeploymentPanel.enableAbandon = true;
                        startOrder(map, sys.transportSprite(), Targeting.Kind.ABANDON, id, "abandon");
                    });
            if (sys.colony() != null && sys.colony().isGovernor()) {
                // The transport button's Ctrl+click: the governor may (or may not) send transports from here.
                NodeVtable vt = GameControls.check(() -> Loc.get("ui", "order.gov_transport"),
                        () -> sys.colony() != null && !sys.colony().noGovAutoTransport());
                vt.onActivate = () -> {
                    if (GameSession.performingTurn()) {
                        Speech.say(Loc.get("ui", "turn.busy"));
                        return;
                    }
                    sys.colony().toggleGovAutoTransport();
                    repaint();
                };
                vt.hotspot = SidePanes.spot(shipPane, "transportBox");
                b.addItem(actionId("gov_transport"), vt);
            }
        }
        if (pl.canRallyFleetsFrom(id)) {
            action(b, "rally", () -> GameText.t("MAIN_COLONY_RELOCATE_LABEL"), SidePanes.spot(shipPane, "rallyPointBox"),
                    () -> startOrder(map, sys.rallySprite(), Targeting.Kind.RALLY, id, "rally"));
            if (!sys.hasStargate(pl) && pl.stargateCostPerBC() > 0) {
                action(b, "rally.stargate", () -> Loc.get("ui", "order.rally_stargate"),
                        SidePanes.spot(shipPane, "rallyToSGBox"), () -> rallyToStargate(sys));
            }
            if (Targeting.ralliesTo(sys) > 0) {
                final ControlId back = actionId("rally.move");
                action(b, "rally.move", () -> Loc.get("ui", "order.rally_move"), null,
                        () -> map.startTargeting(new Targeting(Targeting.Kind.RALLY_MOVE, id, back, false)));
            }
        } else {
            // Drawn greyed (EmpireSystemPanel.rallyPointEnabled false, e.g. a single colony):
            // read as unavailable (owner ruling 2026-11-29).
            NodeVtable vt = GameControls.button(() -> GameText.t("MAIN_COLONY_RELOCATE_LABEL"), () -> false, null);
            vt.onActivate = () -> Speech.say(Loc.get("ui", "state.unavailable"));
            vt.hotspot = SidePanes.spot(shipPane, "rallyPointBox");
            b.addItem(actionId("rally"), vt);
        }
        if (pl.canRallyFleetsTo(id) && othersRally(sys)) {
            action(b, "rally.all_here", () -> Loc.get("ui", "order.rally_all_here"), null, () -> {
                pl.changeAllExistingRallies(sys);
                repaint();
                said(Loc.plural("ui", "target.rally_move.done", Targeting.ralliesTo(sys), "system",
                        Glance.systemName(sys)));
            });
        }
    }

    // Any other colony with a rally point not already here (Alt+R would change something).
    private static boolean othersRally(StarSystem sys) {
        Empire pl = GameMap.player();
        for (StarSystem s : pl.allColonizedSystems()) {
            if (s != null && s != sys && pl.sv.hasRallyPoint(s.id) && pl.sv.rallySystem(s.id) != sys) {
                return true;
            }
        }
        return false;
    }

    // EmpireShipPane's rally-to-stargate icon (rallyToNearestSG with the chain-rally speed of the design built).
    private static void rallyToStargate(StarSystem sys) {
        Empire pl = GameMap.player();
        Float speed = null;
        Colony c = sys.colony();
        if (c != null && c.shipyard().design() instanceof ShipDesign) {
            speed = GameSession.instance().options().chainRallySpeed(pl, (ShipDesign) c.shipyard().design());
        }
        pl.sv.rallyNearestStarGate(sys.id, rotp.model.empires.SystemView.SET_RALLY, speed);
        repaint();
        StarSystem dest = pl.sv.rallySystem(sys.id);
        said(dest == null ? Loc.get("ui", "target.failed")
                : Loc.get("ui", "target.rally.set", "system", Glance.systemName(sys), "dest", Glance.systemName(dest)));
    }

    // Open the game's order card for the colony (its button's click) and target its destination.
    private static void startOrder(GalaxyMap map, Sprite sprite, Targeting.Kind kind, int sysId, String key) {
        MainUI main = GameMap.mainUI();
        main.clickedSprite(sprite);
        map.selectionMade();
        Targeting t = new Targeting(kind, sysId, actionId(key), true);
        t.syncPanel();
        main.repaint();
        map.startTargeting(t);
    }

    /** Escape on an order card: the game's own cancel (back to the colony). False when no order card is shown. */
    static boolean cancelOrder() {
        MainUI main = GameMap.mainUI();
        Sprite s = main == null ? null : main.clickedSprite();
        if (s instanceof SystemTransportSprite) {
            Object panel = Reflect.get(main.displayPanel(), "transportDeployPane");
            main.displayPanel().selectTransportDeployPanel();
            if (panel instanceof TransportDeploymentPanel) {
                ((TransportDeploymentPanel) panel).cancel();
            }
            if (main.clickedSprite() instanceof SystemTransportSprite) {
                main.clickedSprite(((SystemTransportSprite) s).homeSystem()); // what cancel does, if it did not
            }
            return true;
        }
        if (s instanceof ShipRelocationSprite) {
            Object panel = Reflect.get(main.displayPanel(), "shipRelocationPane");
            main.displayPanel().selectShipRelocationPanel();
            Reflect.call(panel, "cancelRelocation");
            if (main.clickedSprite() instanceof ShipRelocationSprite) {
                main.clickedSprite(((ShipRelocationSprite) s).from());
            }
            return true;
        }
        return false;
    }

    // ---- the transport order card (TransportDeploymentPanel) ----

    static void transportCard(GraphBuilder b, final GalaxyMap map, final SystemTransportSprite spr) {
        final Empire pl = GameMap.player();
        final StarSystem from = spr.homeSystem();
        final boolean abandon = TransportDeploymentPanel.enableAbandon;
        Supplier<Component> detail = () -> SidePanes.find("FromSystemDetailPane");
        Supplier<Component> buttons = () -> SidePanes.find("TransportButtonPane");
        b.beginStop("info");
        b.pushContext(GameText.t(abandon ? "MAIN_TRANSPORT_ABANDON_TITLE" : "MAIN_TRANSPORT_TITLE"));
        // The source's picture pane, which shows its population ("Pop 50/100").
        // In screen order: the source's picture pane (it shows the population,
        // "Pop 50/100", and no heading), the order pane (prompt, amount, travel
        // time), then the destination's picture and the pane under it.
        line(b, "from", () -> Glance.panelLine(from, true, false), SidePanes.spot(() -> SidePanes.nth("SystemGraphicPane", 0), "starCircle", "planetCircle"));
        line(b, "prompt", () -> transportPrompt(spr), SidePanes.whole(detail));
        final StarSystem dest = spr.starSystem();
        if (pl.canSendTransportsTo(dest) && dest != from) {
            if (abandon) {
                line(b, "total", () -> GameText.t("MAIN_TRANSPORT_TOTAL_POP_LABEL",
                        String.valueOf(pl.sv.population(from.id))), null);
            } else {
                amount(b, spr, detail);
            }
            line(b, "eta", () -> spr.starSystem() == null ? "" : GameText.t("MAIN_TRANSPORT_ETA",
                    pl.sv.knownName(spr.starSystem().id),
                    String.valueOf((int) Math.ceil(from.transportTimeTo(spr.starSystem())))), null);
        }
        line(b, "dest", () -> {
            StarSystem d = spr.starSystem();
            return d == null ? GameText.t("MAIN_TRANSPORT_NO_SELECTION")
                    : Loc.get("ui", "order.destination", "system", Glance.panelLine(d, false));
        }, SidePanes.whole(() -> SidePanes.find("ToSystemDetailPane")).with(SidePanes.paneArea(() -> SidePanes.nth("SystemGraphicPane", 1))));
        // The destination pane under it (ToSystemDetailPane): its error, or the colony's figures.
        if (!destDetail(dest).isEmpty()) {
            line(b, "dest.detail", () -> destDetail(spr.starSystem()),
                    SidePanes.whole(() -> SidePanes.find("ToSystemDetailPane")));
        }
        b.popContext();
        b.beginStop("actions");
        b.pushContext(Loc.get("ui", "panel.actions"));
        if (GameSession.performingTurn()) {
            b.popContext();
            return;
        }
        final ControlId back = actionId("order.destination");
        action(b, "order.destination", () -> Loc.get("ui", spr.starSystem() == null ? "order.choose_destination"
                : "order.change_destination"), null,
                () -> map.startTargeting(new Targeting(abandon ? Targeting.Kind.ABANDON : Targeting.Kind.TRANSPORT,
                        from.id, back, false)));
        boolean sendable = pl.canSendTransportsTo(dest) && dest != from;
        if (sendable && spr.canAccept()) {
            action(b, "order.send", () -> GameText.t(abandon ? "MAIN_TRANSPORT_ABANDON" : "MAIN_TRANSPORT_SEND"),
                    SidePanes.spot(buttons, "sendBox"), () -> send(spr));
        } else if (sendable && spr.canClear()) {
            action(b, "order.clear", () -> GameText.t("MAIN_TRANSPORT_CLEAR"), SidePanes.spot(buttons, "clearBox"),
                    () -> {
                        transportPanel().clearTransport();
                        repaint();
                        said(from.colony().transport().size() == 0 ? Loc.get("ui", "order.cleared")
                                : Loc.get("ui", "target.failed"));
                    });
        }
        action(b, "order.cancel", () -> GameText.t("MAIN_TRANSPORT_CANCEL"), SidePanes.spot(buttons, "cancelBox"),
                () -> {
                    cancelOrder();
                    echoed(Loc.get("ui", "order.cancelled"));
                });
        b.popContext();
    }

    private static TransportDeploymentPanel transportPanel() {
        MainUI main = GameMap.mainUI();
        main.displayPanel().selectTransportDeployPanel();
        return Reflect.get(main.displayPanel(), "transportDeployPane");
    }

    // TransportDeploymentPanel's ToSystemDetailPane below the destination's name:
    // the error in red, or the colony's population, factories, shield and bases.
    private static String destDetail(StarSystem sys) {
        Empire pl = GameMap.player();
        boolean abandon = TransportDeploymentPanel.enableAbandon;
        String abandonError = GameText.t("MAIN_TRANSPORT_ABANDON_ERROR", pl.raceName());
        if (sys == null || (!pl.sv.isColonized(sys.id) && !pl.sv.isAbandoned(sys.id))) {
            return abandon ? abandonError : GameText.t("MAIN_TRANSPORT_ERROR");
        }
        int id = sys.id;
        String error = null;
        if (!pl.sv.inShipRange(id)) {
            error = GameText.t("MAIN_TRANSPORT_OUT_OF_RANGE");
        } else if (!pl.sv.isScouted(id)) {
            error = GameText.t("MAIN_TRANSPORT_UNSCOUTED");
        } else if (!pl.canColonize(sys.planet().type())) {
            error = GameText.t("MAIN_TRANSPORT_HOSTILE");
        }
        if (error != null) {
            return abandon ? abandonError : error;
        }
        if (pl.sv.empire(id) == null) {
            return "";
        }
        boolean spied = pl.sv.isSpied(id);
        String unknown = GameText.t("RACES_UNKNOWN_DATA");
        List<String> parts = new ArrayList<String>();
        parts.add(Loc.get("ui", "panel.value", "label", GameText.t("MAIN_COLONY_POPULATION"),
                "value", spied ? String.valueOf(pl.sv.population(id)) : unknown));
        parts.add(Loc.get("ui", "panel.value", "label", GameText.t("MAIN_COLONY_FACTORIES"),
                "value", spied ? String.valueOf(pl.sv.factories(id)) : unknown));
        parts.add(Loc.get("ui", "panel.value", "label", GameText.t("MAIN_COLONY_SHIELD"),
                "value", spied ? String.valueOf(pl.sv.shieldLevel(id)) : unknown));
        parts.add(Loc.get("ui", "panel.value", "label", GameText.t("MAIN_COLONY_BASES"),
                "value", spied ? String.valueOf(pl.sv.bases(id)) : unknown));
        return String.join(", ", parts);
    }

    // The card's prompt, as its paint composes it.
    private static String transportPrompt(SystemTransportSprite spr) {
        Empire pl = GameMap.player();
        StarSystem dest = spr.starSystem();
        StarSystem from = spr.homeSystem();
        boolean abandon = TransportDeploymentPanel.enableAbandon;
        if (!pl.canSendTransportsTo(dest)) {
            return GameText.t(abandon ? "MAIN_TRANSPORT_ABANDON_PROMPT" : "MAIN_TRANSPORT_PROMPT");
        }
        int maxAllowed = pl.maxTransportsAllowed(dest);
        if (spr.amt() > maxAllowed) {
            return maxAllowed == 0 ? GameText.t("MAIN_TRANSPORT_NO_ROOM")
                    : GameText.t("MAIN_TRANSPORT_SIZE_WARNING", String.valueOf(maxAllowed));
        }
        String fromName = pl.sv.knownName(from.id);
        return dest.empire() == pl ? GameText.t("MAIN_TRANSPORT_SELECT_POP", fromName)
                : GameText.t("MAIN_TRANSPORT_SELECT_TROOPS", fromName);
    }

    // The population slider: arrows step (Shift by 5), Delete and Backslash its middle and right clicks.
    private static void amount(GraphBuilder b, final SystemTransportSprite spr, Supplier<Component> detail) {
        final Empire pl = GameMap.player();
        final StarSystem from = spr.homeSystem();
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        Supplier<String> text = () -> {
            // The slider's label and the amount drawn beside it (no maximum is drawn;
            // the prompt above says "up to half").
            String v = String.valueOf(spr.amt());
            return from.transportAutoEco() ? Loc.get("ui", "panel.slider_value", "pct", v, "result",
                    Loc.get("ui", "order.auto_eco")) : v;
        };
        List<String> hints = Hints.of()
                .add("hint.delete", Loc.get("ui", "order.max_no_loss"))
                .add("hint.backslash", Loc.get("ui", "order.max_to_fill"))
                .add("hint.ctrl_enter", Loc.get("ui", "order.toggle_auto_eco")).lines();
        vt.announcements = Arrays.asList(
                new NodeAnnouncement(() -> GameText.t("MAIN_TRANSPORT_POP_LABEL"), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(text, true, AnnouncementKinds.VALUE),
                NodeAnnouncement.kinded(() -> String.join(". ", hints), Hints.KIND));
        vt.details = () -> hints;
        vt.stateText = text;
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            if (GameSession.performingTurn()) {
                Speech.say(Loc.get("ui", "turn.busy"));
                return;
            }
            int n = large ? 5 : 1;
            boolean moved = sign > 0 ? spr.increment(n) : spr.decrement(n);
            if (!moved) {
                Speech.say(Loc.get("ui", sign > 0 ? "order.at_max" : "order.at_min"));
            }
            repaint();
        };
        vt.onClick = (button, modifiers) -> {
            if (GameSession.performingTurn()) {
                Speech.say(Loc.get("ui", "turn.busy"));
                return;
            }
            if (button == 1 && (modifiers & InputEvent.CTRL_DOWN_MASK) != 0) {
                from.toggleTransportAutoEco();
            } else if (button == 2) {
                spr.amt(Math.max(0, pl.sv.maxTransNoLoss(from.id)));
            } else if (button == 3) {
                spr.amt(Math.max(0, pl.sv.maxTransToFill(from.id)));
            }
            repaint();
        };
        vt.hotspot = SidePanes.spot(detail, "sliderBox", "leftArrow", "rightArrow");
        b.addItem(AMOUNT, vt);
    }

    // The card's Send (or Abandon): the game's acceptTransport, read back from the colony's scheduled transport.
    private static void send(SystemTransportSprite spr) {
        StarSystem from = spr.homeSystem();
        StarSystem dest = spr.starSystem();
        int amt = spr.amt();
        transportPanel().acceptTransport();
        repaint();
        Transport tr = from.colony() == null ? null : from.colony().transport();
        if (tr == null || tr.size() <= 0 || tr.destination() != dest) {
            ModLog.error("transport order not applied: " + from.name() + " -> " + (dest == null ? "?" : dest.name()),
                    null);
            Speech.say(Loc.get("ui", "target.failed"));
            return;
        }
        said(Loc.get("ui", "order.transport.sent", "count", tr.size(), "system", Glance.systemName(dest),
                "eta", GameText.t("MAIN_TRANSPORT_ETA", GameMap.player().sv.knownName(dest.id),
                        String.valueOf((int) Math.ceil(from.transportTimeTo(dest))))));
        if (amt != tr.size()) {
            ModLog.info("transport sent " + tr.size() + " of " + amt + " asked");
        }
    }

    // ---- the rally point card (RallyPointPanel) ----

    static void rallyCard(GraphBuilder b, final GalaxyMap map, final ShipRelocationSprite spr) {
        final Empire pl = GameMap.player();
        final StarSystem from = spr.from();
        Supplier<Component> detail = () -> SidePanes.find("FromSystemDetailPane");
        Supplier<Component> buttons = () -> SidePanes.find("RallyPointButtonPane");
        MainUI main = GameMap.mainUI();
        final Object panel = Reflect.get(main.displayPanel(), "shipRelocationPane");
        b.beginStop("info");
        b.pushContext(GameText.t("MAIN_RALLY_TITLE"));
        // In screen order: the source's picture pane, the order pane (prompt, two
        // check boxes), then the destination shown (being chosen or chosen) and
        // the pane under it (RallyPointPanel).
        line(b, "from", () -> Glance.panelLine(from, false, false), SidePanes.spot(() -> SidePanes.nth("SystemGraphicPane", 0), "starCircle", "planetCircle"));
        line(b, "prompt", () -> GameText.t("MAIN_RALLY_PROMPT"), null);
        NodeVtable fwd = GameControls.check(() -> GameText.t("MAIN_RALLY_FORWARD"), spr::forwardRallies);
        fwd.onActivate = () -> {
            spr.toggleForwardRallies();
            repaint();
        };
        fwd.hotspot = SidePanes.spot(detail, "forwardRallyBox");
        b.addItem(ControlId.structural(CompositeKey.of("order", "forward")), fwd);
        NodeVtable chain = GameControls.check(() -> GameText.t("MAIN_RALLY_CHAIN"),
                () -> Boolean.TRUE.equals(Reflect.call(panel, "chainRally")));
        chain.onActivate = () -> {
            Reflect.call(panel, "toggleChainRally");
            repaint();
        };
        chain.hotspot = SidePanes.spot(detail, "chainRallyBox");
        b.addItem(ControlId.structural(CompositeKey.of("order", "chain")), chain);
        line(b, "dest", () -> {
            StarSystem d = spr.starSystem();
            return d == null ? GameText.t("MAIN_RALLY_NO_SELECTION")
                    : Loc.get("ui", "order.destination", "system", Glance.panelLine(d, false, false));
        }, SidePanes.whole(() -> SidePanes.find("ToSystemDetailPane")).with(SidePanes.paneArea(() -> SidePanes.nth("SystemGraphicPane", 1))));
        if (!rallyDetail(spr).isEmpty()) {
            line(b, "dest.detail", () -> rallyDetail(spr), SidePanes.whole(() -> SidePanes.find("ToSystemDetailPane")));
        }
        b.popContext();
        b.beginStop("actions");
        b.pushContext(Loc.get("ui", "panel.actions"));
        if (!GameSession.performingTurn()) {
            final ControlId back = actionId("order.destination");
            StarSystem shown = spr.starSystem();
            boolean cancelling = shown != null && (shown == from || shown == pl.sv.rallySystem(from.id));
            boolean starting = shown != null && !cancelling;
            if (map.targeting() != null && (cancelling || starting)) {
                // RallyPointButtonPane's own button for the star shown: Stop Rally or Start Rally.
                action(b, "order.destination", () -> GameText.t(cancelling ? "MAIN_RALLY_STOP" : "MAIN_RALLY_START"),
                        SidePanes.spot(buttons, cancelling ? "stopBox" : "startBox"), map::commitFromPanel);
            } else {
                action(b, "order.destination", () -> Loc.get("ui", "order.choose_destination"),
                        SidePanes.spot(buttons, "startBox"),
                        () -> map.startTargeting(new Targeting(Targeting.Kind.RALLY, from.id, back, false)));
            }
            if (pl.sv.hasRallyPoint(from.id) && !cancelling) {
                action(b, "order.stop", () -> GameText.t("MAIN_RALLY_STOP"), SidePanes.spot(buttons, "stopBox"), () -> {
                    pl.sv.stopRally(from.id);
                    cancelOrder();
                    repaint();
                    said(Loc.get("ui", "target.rally.stopped", "system", Glance.systemName(from)));
                });
            }
            action(b, "order.cancel", () -> GameText.t("MAIN_RALLY_CANCEL"), SidePanes.spot(buttons, "cancelBox"),
                    () -> {
                        cancelOrder();
                        echoed(Loc.get("ui", "order.cancelled"));
                    });
        }
        b.popContext();
    }

    // RallyPointPanel's ToSystemDetailPane under the destination: its heading, then its
    // error, "will clear", or the travel time (only while the colony builds ships).
    private static String rallyDetail(ShipRelocationSprite spr) {
        Empire pl = GameMap.player();
        StarSystem dest = spr.starSystem();
        StarSystem sys = spr.homeSystemView();
        if (dest == null || sys == null) {
            return "";
        }
        String heading = pl.sv.descriptiveName(dest.id);
        String line;
        if (!pl.canRallyFleetsTo(dest.id)) {
            line = GameText.t("MAIN_RALLY_ERROR");
        } else if (sys == dest) {
            line = GameText.t("MAIN_RALLY_WILL_CANCEL");
        } else if (sys.colony() == null || !sys.colony().isBuildingShip()) {
            line = "";
        } else {
            int turns = (int) Math.ceil(sys.rallyTimeTo(dest));
            String destName = pl.sv.knownName(dest.id);
            line = turns == 0 ? GameText.t("MAIN_RALLY_INSTANT_TIME", destName)
                    : GameText.t("MAIN_RALLY_TRAVEL_TIME", destName, String.valueOf(turns));
        }
        return line.isEmpty() ? heading : heading + ". " + line;
    }

    // ---- transports in flight (TransportPanel) ----

    static void transportInFlight(GraphBuilder b, final Transport tr) {
        Empire pl = GameMap.player();
        if (tr.empId() != pl.id) {
            return;
        }
        if (!GameSession.performingTurn()) {
            NodeVtable vt = GameControls.check(() -> GameText.t("MAIN_TRANSPORT_SURRENDER"), tr::surrenderOnArrival);
            vt.onActivate = () -> {
                if (GameSession.performingTurn()) {
                    Speech.say(Loc.get("ui", "turn.busy"));
                    return;
                }
                tr.toggleSurrenderOnArrival();
                repaint();
            };
            vt.hotspot = new Hotspot(GameMap.mainUI().displayPanel(), () -> {
                Object p = Reflect.get(GameMap.mainUI().displayPanel(), "transportDisplayPane");
                Rectangle r = p == null ? null : Reflect.get(p, "retreatBox");
                Component detail = SidePanes.find("TransportDetailPane");
                return r == null || detail == null || r.width <= 0 ? null
                        : javax.swing.SwingUtilities.convertRectangle(detail, r, GameMap.mainUI().displayPanel());
            });
            b.addItem(actionId("surrender"), vt);
        }
        transportButton(b, tr);
    }

    /**
     * TransportPanel's one button: "ETA to Alnitak: 2 years" where the player knows
     * the destination, else "Cancel"; either selects the destination (the game's click).
     */
    static void transportButton(GraphBuilder b, final Transport tr) {
        Empire pl = GameMap.player();
        if (tr.destination() == null) {
            return;
        }
        boolean know = pl.knowETA(tr);
        action(b, "show_dest", () -> know ? GameText.t("MAIN_TRANSPORTS_SHOW_DEST",
                pl.sv.knownName(tr.destSysId()), String.valueOf(tr.travelTurnsRemainingAdjusted()))
                : GameText.t("MAIN_TRANSPORT_CANCEL"),
                SidePanes.spot(() -> SidePanes.find("TransportButtonPane"), "destBox"),
                () -> GameMap.mainUI().clickedSprite(tr.destination())); // the cursor follows the selection
    }

    static BooleanSupplier always() {
        return () -> true;
    }
}
