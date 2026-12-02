package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.Sprite;
import rotp.model.empires.Empire;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.game.GameSession;
import rotp.ui.main.MainUI;
import rotp.ui.main.SpriteDisplayPanel;
import rotp.ui.main.TransportDeploymentPanel;
import rotp.ui.sprites.ShipRelocationSprite;
import rotp.ui.sprites.SystemTransportSprite;
import rotpa.contracts.ModLog;
import rotpa.core.graph.ControlId;
import rotpa.core.loc.Loc;
import rotpa.core.map.Compass;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * Targeting mode (Civ V's UnitTargetMode): an order that needs a destination
 * star. The actor is read live from the game every time (the fleet the
 * fleet panel holds, the colony whose transport or rally sprite is
 * selected); what is kept is only which order it is, the source system's id
 * and the action to go back to. Validity, travel turns and the preview come
 * from the model calls the game's panels make (never a click); the commit
 * goes through the game's own path: the map click on the star (fleet,
 * transport destination, rally point), or the game's handler for the right
 * click on a second star (moving rally points).
 */
final class Targeting {
    enum Kind {
        /** Send, redirect or retreat a fleet (the fleet panel's adjusted sub-fleet). */
        FLEET,
        /** The destination of a colony's transports (TransportDeploymentPanel). */
        TRANSPORT,
        /** The destination of an abandoned colony's population (the same panel, abandoning). */
        ABANDON,
        /** A colony's rally point (RallyPointPanel). */
        RALLY,
        /** Move the rally points aimed at a colony, and its own, to another (the game's right click). */
        RALLY_MOVE,
        /** A host screen's order (the Fleets screen's rally, deploy and transport panes): its rules are the host's. */
        HOST
    }

    final Kind kind;
    final int sysId; // the source colony; -1 for a fleet
    final ControlId returnTo; // the action that started it
    final boolean fromColony; // started from the colony's action list: Escape also closes the order's panel
    // The fleet the order was started for (FLEET): the game selecting another
    // fleet (F9/F10, a click) ends the order rather than carrying it over.
    private final ShipFleet fleet;
    // The host's order (HOST), else null.
    final HostOrder order;

    Targeting(Kind kind, int sysId, ControlId returnTo, boolean fromColony) {
        this.kind = kind;
        this.sysId = sysId;
        this.returnTo = returnTo;
        this.fromColony = fromColony;
        this.fleet = kind == Kind.FLEET ? selectedFleet() : null;
        this.order = null;
    }

    /** A host screen's order. */
    Targeting(HostOrder order) {
        this.kind = Kind.HOST;
        this.sysId = -1;
        this.returnTo = null;
        this.fromColony = false;
        this.fleet = null;
        this.order = order;
    }

    boolean host() {
        return kind == Kind.HOST;
    }

    // ---- the actor, read live ----

    StarSystem source() {
        return sysId < 0 ? null : GameMap.galaxy().system(sysId);
    }

    /** The fleet being ordered: the fleet panel's selected fleet. */
    static ShipFleet selectedFleet() {
        Object o = GameSession.instance().var("SELECTED_FLEET");
        return o instanceof ShipFleet ? (ShipFleet) o : null;
    }

    /** The fleet the order would send: the panel's adjusted sub-fleet (its ship counts), else the whole fleet. */
    static ShipFleet sendingFleet() {
        ShipFleet fl = selectedFleet();
        if (fl == null) {
            return null;
        }
        Object adj = GameSession.instance().var("ADJUSTED_FLEET");
        if (adj instanceof ShipFleet && !fl.isDeployed() && !fl.inTransit()) {
            return (ShipFleet) adj;
        }
        return fl;
    }

    /** Whether the order's actor is still what the game has selected (else targeting ends). */
    boolean actorPresent() {
        if (kind == Kind.HOST) {
            return order.present();
        }
        MainUI main = GameMap.mainUI();
        if (main == null) {
            return false;
        }
        Sprite clicked = main.clickedSprite();
        switch (kind) {
            case FLEET:
                ShipFleet fl = selectedFleet();
                return fl != null && fl == fleet && clicked == fl && fl.isActive() && fl.canBeSentBy(GameMap.player());
            case TRANSPORT:
            case ABANDON:
                return clicked instanceof SystemTransportSprite
                        && ((SystemTransportSprite) clicked).homeSystem() == source()
                        && TransportDeploymentPanel.enableAbandon == (kind == Kind.ABANDON);
            case RALLY:
                return clicked instanceof ShipRelocationSprite
                        && ((ShipRelocationSprite) clicked).homeSystemView() == source();
            default:
                return clicked == source() && GameMap.player().canRallyFleetsFrom(sysId);
        }
    }

    /** The instruction: the map's label while targeting (no closing full stop: it is joined to the glance). */
    String instruction() {
        String s = instructionText().trim();
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    private String instructionText() {
        switch (kind) {
            case HOST:
                return order.instruction();
            case FLEET:
                ShipFleet fl = sendingFleet();
                String name = fl == null ? "" : Glance.fleetTitle(fl) + ", " + Glance.ships(fl.numShips());
                return Loc.get("ui", "target.fleet", "fleet", name);
            case TRANSPORT:
                return GameText.t("MAIN_TRANSPORT_PROMPT");
            case ABANDON:
                return GameText.t("MAIN_TRANSPORT_ABANDON_PROMPT");
            case RALLY:
                return GameText.t("MAIN_RALLY_PROMPT");
            default:
                return Loc.get("ui", "target.rally_move", "system", Glance.systemName(source()));
        }
    }

    // ---- validity, turns, range ----

    /** Whether the star is a destination the game would accept for this order right now. */
    boolean valid(StarSystem sys) {
        if (sys == null) {
            return false;
        }
        Empire pl = GameMap.player();
        switch (kind) {
            case HOST:
                return order.valid(sys);
            case FLEET:
                ShipFleet sel = selectedFleet();
                ShipFleet fl = sendingFleet();
                if (sel == null || fl == null || fl.isEmpty() || sel.destSysId() == sys.id) {
                    return false;
                }
                return fl.canReach(sys) && fl.canSendTo(sys.id);
            case TRANSPORT:
                return sys != source() && pl.canSendTransportsTo(sys);
            case ABANDON:
                return sys != source() && pl.canAbandonTo(sys);
            case RALLY:
                return pl.canRallyFleetsTo(sys.id);
            default:
                return sys != source() && pl.canRallyFleetsTo(sys.id);
        }
    }

    /** Travel turns to the star for this order, or -1 where the game shows none. */
    int turns(StarSystem sys) {
        switch (kind) {
            case FLEET:
                ShipFleet fl = sendingFleet();
                return fl == null ? -1 : fl.travelTurnsAdjusted(sys);
            case TRANSPORT:
            case ABANDON:
                StarSystem from = source();
                return from == null ? -1 : (int) Math.ceil(from.transportTimeTo(sys));
            case RALLY:
                StarSystem home = source();
                if (home == null || home == sys || home.colony() == null || !home.colony().isBuildingShip()) {
                    return -1;
                }
                return (int) Math.ceil(home.rallyTimeTo(sys));
            default:
                return -1;
        }
    }

    /** The scanner's sort key: travel turns, unknown last. */
    double sortKey(StarSystem sys) {
        if (kind == Kind.HOST) {
            return order.sortKey(sys);
        }
        int t = turns(sys);
        return t < 0 ? Double.NaN : t;
    }

    /**
     * Whether a game point is inside the actor's range, for the range words:
     * the fleet's own range (fuel range of its designs), the empire's ship
     * range for transports; null where the order has no range (rally points).
     */
    Boolean inRange(float x, float y) {
        switch (kind) {
            case HOST:
                return order.inRange(x, y);
            case FLEET:
                ShipFleet fl = sendingFleet();
                return fl == null ? null : GameMap.inRange(x, y, fl.range());
            case TRANSPORT:
                return GameMap.inShipRange(x, y);
            default:
                return null;
        }
    }

    /** What a valid star adds to the glance: its travel turns, or that it is a valid destination. */
    String glancePart(StarSystem sys) {
        if (!valid(sys)) {
            return null;
        }
        if (kind == Kind.HOST) {
            String t = order.turnsText(sys);
            return t == null ? Loc.get("ui", "target.valid") : t;
        }
        int t = turns(sys);
        return t < 0 ? Loc.get("ui", "target.valid") : Loc.plural("ui", "target.turns", t);
    }

    // ---- preview (Space) ----

    /** The preview of sending the order to the star, in the panel's own words; never a click. */
    String preview(StarSystem sys) {
        if (sys == null) {
            return Loc.get("ui", "target.no_star");
        }
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        parts.add(Glance.systemName(sys));
        switch (kind) {
            case HOST: {
                String p = order.preview(sys);
                if (p != null && !p.isEmpty()) {
                    parts.add(p);
                }
                break;
            }
            case FLEET: {
                ShipFleet sel = selectedFleet();
                ShipFleet fl = sendingFleet();
                if (sel == null || fl == null) {
                    return Loc.get("ui", "target.no_actor");
                }
                String known = pl.sv.knownName(sys.id);
                parts.add(Loc.get("ui", "target.distance", "distance",
                        Compass.distanceText(fl.distanceTo(sys))));
                if (fl.isEmpty()) {
                    parts.add(Loc.get("ui", "target.no_ships"));
                } else if (sel.destSysId() == sys.id) {
                    parts.add(Loc.get("ui", "target.current_destination"));
                } else if (!fl.canReach(sys) && !fl.retreating()) {
                    parts.add(GameText.t("MAIN_FLEET_OUT_OF_RANGE_DESC", String.valueOf(pl.rangeTo(sys))));
                } else if (!fl.canSendTo(sys.id)) {
                    parts.add(fl.retreating() ? GameText.t("MAIN_FLEET_INVALID_RETREAT_DESC")
                            : known.isEmpty() ? GameText.t("MAIN_FLEET_INVALID_DESTINATION2")
                            : GameText.t("MAIN_FLEET_INVALID_DESTINATION", known));
                } else {
                    int t = fl.travelTurnsAdjusted(sys);
                    parts.add(known.isEmpty() ? GameText.t("MAIN_FLEET_ETA_UNNAMED", String.valueOf(t))
                            : GameText.t("MAIN_FLEET_ETA_NAMED", known, String.valueOf(t)));
                    if (t > 1 && fl.passesThroughNebula(fl, sys)) {
                        parts.add(GameText.t("MAIN_FLEET_THROUGH_NEBULA", fl.speedInNebulaeStr()));
                    }
                }
                break;
            }
            case TRANSPORT:
            case ABANDON: {
                StarSystem from = source();
                if (from == null) {
                    return Loc.get("ui", "target.no_actor");
                }
                parts.add(Loc.get("ui", "target.distance", "distance", Compass.distanceText(from.distanceTo(sys))));
                String error = transportError(sys);
                if (error != null) {
                    parts.add(error);
                } else {
                    parts.add(GameText.t("MAIN_TRANSPORT_ETA", pl.sv.knownName(sys.id),
                            String.valueOf(turns(sys))));
                    // The card's warning, shown only while the amount chosen is more than the target holds.
                    int room = pl.maxTransportsAllowed(sys);
                    if (kind == Kind.TRANSPORT && from.transportSprite().amt() > room) {
                        parts.add(room == 0 ? GameText.t("MAIN_TRANSPORT_NO_ROOM")
                                : GameText.t("MAIN_TRANSPORT_SIZE_WARNING", String.valueOf(room)));
                    }
                }
                break;
            }
            case RALLY: {
                StarSystem home = source();
                if (home == null) {
                    return Loc.get("ui", "target.no_actor");
                }
                if (!pl.canRallyFleetsTo(sys.id)) {
                    parts.add(GameText.t("MAIN_RALLY_ERROR"));
                } else if (home == sys || pl.sv.rallySystem(home.id) == sys) {
                    parts.add(GameText.t("MAIN_RALLY_WILL_CANCEL"));
                } else {
                    parts.add(Loc.get("ui", "target.distance", "distance",
                            Compass.distanceText(home.distanceTo(sys))));
                    int t = turns(sys);
                    if (t >= 0) {
                        String dest = pl.sv.knownName(sys.id);
                        parts.add(t == 0 ? GameText.t("MAIN_RALLY_INSTANT_TIME", dest)
                                : GameText.t("MAIN_RALLY_TRAVEL_TIME", dest, String.valueOf(t)));
                    }
                }
                break;
            }
            default: {
                if (sys == source()) {
                    parts.add(Loc.get("ui", "target.same_system"));
                } else if (!pl.canRallyFleetsTo(sys.id)) {
                    parts.add(GameText.t("MAIN_RALLY_ERROR"));
                } else {
                    parts.add(Loc.plural("ui", "target.rally_move.count", ralliesTo(source()) + 1));
                }
                break;
            }
        }
        String passes = valid(sys) ? passes(sys) : null;
        if (passes != null) {
            parts.add(passes);
        }
        return String.join(". ", parts);
    }

    /** How far off the drawn route line a star counts as passed (owner, 2026-11-30: fixed, no setting). */
    static final float PASS_DISTANCE = 3f;

    /** Where the drawn route starts for this order (game x, y), or null where there is no single one. */
    private float[] routeOrigin() {
        switch (kind) {
            case HOST:
                return order.routeOrigin();
            case FLEET: {
                ShipFleet fl = sendingFleet();
                return fl == null ? null : new float[] {fl.x(), fl.y()};
            }
            case TRANSPORT:
            case ABANDON:
            case RALLY: {
                StarSystem from = source();
                return from == null ? null : new float[] {from.x(), from.y()};
            }
            default:
                return null; // moving rally points draws no route
        }
    }

    /**
     * The stars the drawn route to the star passes within PASS_DISTANCE ly
     * (not its ends), in the order the route reaches them: "Passes: Errai,
     * 1.2 ly off the route, unexplored; ...". Only stars the map shows the
     * player, named as their cells name them; null when there are none.
     */
    String passes(StarSystem dest) {
        float[] o = routeOrigin();
        if (o == null || dest == null) {
            return null;
        }
        return passes(o[0], o[1], dest);
    }

    static String passes(float ox, float oy, StarSystem dest) {
        double dx = dest.x() - ox;
        double dy = dest.y() - oy;
        double len2 = dx * dx + dy * dy;
        if (len2 <= 0) {
            return null;
        }
        Empire pl = GameMap.player();
        List<double[]> hits = new ArrayList<double[]>();
        List<String> names = new ArrayList<String>();
        for (rotpa.core.map.MapEntity e : GameMap.index().entities()) {
            if (!(e instanceof Thing) || ((Thing) e).kind() != Thing.Kind.SYSTEM) {
                continue;
            }
            StarSystem s = (StarSystem) ((Thing) e).ref();
            if (s == dest || (s.x() == ox && s.y() == oy)) {
                continue;
            }
            double t = ((s.x() - ox) * dx + (s.y() - oy) * dy) / len2;
            if (t < 0 || t > 1) {
                continue; // off either end of the segment
            }
            double off = Math.hypot(ox + t * dx - s.x(), oy + t * dy - s.y());
            if (off > PASS_DISTANCE) {
                continue;
            }
            String text = Loc.get("ui", "target.passes.star", "name", Glance.systemName(s),
                    "distance", String.format(java.util.Locale.ROOT, "%.1f", off));
            if (!pl.sv.isScouted(s.id)) {
                text = Loc.get("ui", "target.passes.unexplored", "star", text);
            }
            hits.add(new double[] {t, names.size()});
            names.add(text);
        }
        if (hits.isEmpty()) {
            return null;
        }
        hits.sort((x, y) -> Double.compare(x[0], y[0]));
        List<String> ordered = new ArrayList<String>();
        for (double[] h : hits) {
            ordered.add(names.get((int) h[1]));
        }
        return Loc.get("ui", "target.passes", "stars", String.join("; ", ordered));
    }

    // The transport panel's destination error (TransportDeploymentPanel's destination pane).
    private String transportError(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        if (sys == source()) {
            return Loc.get("ui", "target.same_system");
        }
        if (kind == Kind.ABANDON) {
            return pl.canAbandonTo(sys) ? null : GameText.t("MAIN_TRANSPORT_ABANDON_ERROR", pl.raceName());
        }
        return transportRefusal(sys);
    }

    /** Why the game refuses transports to the star (the transport panel's destination error), or null. */
    static String transportRefusal(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        if (!pl.sv.isColonized(id) && !pl.sv.isAbandoned(id)) {
            return GameText.t("MAIN_TRANSPORT_ERROR");
        }
        if (!pl.sv.inShipRange(id)) {
            return GameText.t("MAIN_TRANSPORT_OUT_OF_RANGE");
        }
        if (!pl.sv.isScouted(id)) {
            return GameText.t("MAIN_TRANSPORT_UNSCOUTED");
        }
        if (!pl.canSendTransportsTo(sys)) {
            return GameText.t("MAIN_TRANSPORT_HOSTILE");
        }
        return null;
    }

    /** The player's colonies whose rally point is the system. */
    static int ralliesTo(StarSystem sys) {
        Empire pl = GameMap.player();
        int n = 0;
        if (sys == null) {
            return 0;
        }
        for (StarSystem s : pl.allColonizedSystems()) {
            if (s != null && s != sys && pl.sv.rallySystem(s.id) == sys) {
                n++;
            }
        }
        return n;
    }

    // ---- commit (Enter) ----

    /** The game's panel for this order, made current as its paint would (a click goes to the current card). */
    void syncPanel() {
        MainUI main = GameMap.mainUI();
        if (main == null) {
            return;
        }
        SpriteDisplayPanel panel = main.displayPanel();
        switch (kind) {
            case FLEET:
                panel.selectFleetPanel();
                break;
            case TRANSPORT:
            case ABANDON:
                panel.selectTransportDeployPanel();
                break;
            case RALLY:
                panel.selectShipRelocationPanel();
                break;
            default:
                break;
        }
    }

    /**
     * Sends the order to the star through the game's own path. Returns what
     * to read back (from the game's state after it applied), or null when the
     * game refused (already spoken and logged).
     */
    Result commit(StarSystem sys) {
        if (kind == Kind.HOST) {
            String text = order.commit(sys);
            return text == null ? Result.failed("host order to " + sys.name()) : Result.done(text, false);
        }
        MainUI main = GameMap.mainUI();
        Empire pl = GameMap.player();
        if (kind == Kind.RALLY_MOVE) {
            StarSystem from = source();
            pl.changeRalliesFromAToB(from, sys);
            main.repaint();
            if (pl.sv.rallySystem(from.id) != sys) {
                return Result.failed("rally move " + from.name() + " -> " + sys.name());
            }
            int moved = ralliesTo(sys);
            return Result.done(Loc.plural("ui", "target.rally_move.done", moved, "system", Glance.place(sys.id)),
                    false);
        }
        syncPanel();
        // The map's left click on the star, as GalaxyMapPanel's mouse handler sends it.
        switch (kind) {
            case FLEET: {
                ShipFleet sel = selectedFleet();
                boolean redirect = sel.inTransit();
                int[] before = counts(sel);
                main.clickingOnSprite(sys, 1, false, true, false, null);
                main.map().repaint();
                ShipFleet sent = fleetBoundFor(sys, redirect);
                if (sent == null) {
                    return Result.failed("fleet order to " + sys.name());
                }
                // The ships that went, as the game moved them, named as the fleet's
                // readout names them: "Mrrshan Fleet: Fighter" (owner, 2026-12-02).
                // The whole fleet went when the fleet itself is now bound there
                // (or was merged away); else what left it.
                int[] went = before;
                if (!sel.isEmpty() && sel.destSysId() != sys.id) {
                    int[] after = counts(sel);
                    went = new int[before.length];
                    for (int i = 0; i < went.length; i++) {
                        went[i] = Math.max(0, before[i] - after[i]);
                    }
                }
                return Result.done(Loc.get("ui", redirect ? "target.fleet.redirected" : "target.fleet.sent",
                        "fleet", Glance.fleetName(sel.isEmpty() ? sent : sel, went), "system", Glance.place(sys.id),
                        "eta", Glance.eta(sent.isDeployed() ? sent.travelTurnsAdjusted(sys)
                                : sent.travelTurnsRemainingAdjusted())), false);
            }
            case TRANSPORT:
            case ABANDON: {
                SystemTransportSprite spr = (SystemTransportSprite) main.clickedSprite();
                main.clickingOnSprite(sys, 1, false, true, false, null);
                main.repaint();
                if (spr.clickedDest() != sys) {
                    return Result.failed("transport destination " + sys.name());
                }
                StarSystem from = source();
                return Result.done(Loc.get("ui", "target.transport.chosen", "system", Glance.place(sys.id),
                        "eta", GameText.t("MAIN_TRANSPORT_ETA", pl.sv.knownName(sys.id),
                                String.valueOf((int) Math.ceil(from.transportTimeTo(sys))))), true);
            }
            default: {
                StarSystem home = source();
                boolean cancelling = home == sys || pl.sv.rallySystem(home.id) == sys;
                if (cancelling) {
                    // RallyPointPanel's Enter on a cancelling destination: stop the rally.
                    Object panel = Reflect.get(main.displayPanel(), "shipRelocationPane");
                    ((ShipRelocationSprite) main.clickedSprite()).clickedDest(sys);
                    Reflect.call(panel, "cancelRelocationPath");
                    main.repaint();
                    if (pl.sv.hasRallyPoint(home.id)) {
                        return Result.failed("stop rally " + home.name());
                    }
                    return Result.done(Loc.get("ui", "target.rally.stopped", "system", Glance.systemName(home)),
                            false);
                }
                main.clickingOnSprite(sys, 1, false, true, false, null);
                main.repaint();
                StarSystem now = pl.sv.rallySystem(home.id);
                if (now == null) {
                    return Result.failed("rally point " + home.name() + " -> " + sys.name());
                }
                // A chain rally through stargates sets the first stop of the chain.
                return Result.done(Loc.get("ui", "target.rally.set", "system", Glance.systemName(home),
                        "dest", Glance.place(now.id)), false);
            }
        }
    }

    // A fleet's ship counts per design.
    private static int[] counts(ShipFleet fl) {
        int[] out = new int[rotp.model.ships.ShipDesignLab.MAX_DESIGNS];
        for (int i = 0; i < out.length; i++) {
            out[i] = fl.num(i);
        }
        return out;
    }

    // The player's fleet now bound for the star: deployed there, or redirected in flight.
    private static ShipFleet fleetBoundFor(StarSystem sys, boolean redirect) {
        Empire pl = GameMap.player();
        for (ShipFleet fl : GameMap.galaxy().ships.allFleets(pl.id)) {
            if (fl != null && fl.destSysId() == sys.id && (redirect ? fl.inTransit() : fl.isDeployed())) {
                return fl;
            }
        }
        return null;
    }

    /** What a commit did: the read-back, or a refusal; panel = the order continues in the side panel. */
    record Result(String text, boolean panel, boolean ok) {
        static Result done(String text, boolean panel) {
            return new Result(text, panel, true);
        }

        static Result failed(String what) {
            ModLog.error("targeting: the game did not apply " + what, null);
            return new Result(Loc.get("ui", "target.failed"), false, false);
        }
    }
}
