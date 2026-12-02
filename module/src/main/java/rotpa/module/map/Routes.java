package rotpa.module.map;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import rotp.model.Sprite;
import rotp.model.empires.Empire;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.game.GameSession;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.map.IMapHandler;
import rotp.ui.sprites.FlightPathSprite;
import rotp.ui.sprites.ShipRelocationSprite;
import rotp.ui.sprites.SystemTransportSprite;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.core.map.MapFrame;
import rotpa.module.game.Reflect;

/**
 * The route lines the map the cursor is on draws right now (owner,
 * 2026-11-30: "cells on a drawn route say so"), read afresh on each call by
 * the game's own draw conditions (GalaxyMapPanel.drawWorkingFlightPaths,
 * drawShipsAndPath and drawStarSystems; IMapHandler.shouldDrawSprite;
 * FlightPathSprite.draw, ShipRelocationSprite.draw, SystemTransportSprite.draw):
 * the targeting preview (the working paths), the paths of ships under way as
 * the flight-path display setting shows them, rally lines and transport
 * lines. A cell's readout names the lines that cross its square.
 */
final class Routes {
    private Routes() {
    }

    /**
     * One drawn line: from (x0, y0), where the game draws its start, to a
     * star (game coordinates). (sx, sy): where the route starts in the game,
     * the ship's own position, in the cell the map places the ship; it
     * differs from the drawn start for a fleet drawn beside its star.
     */
    record Route(String name, float x0, float y0, StarSystem dest, float sx, float sy) {
        Route(String name, float x0, float y0, StarSystem dest) {
            this(name, x0, y0, dest, x0, y0);
        }

        /** The distance the route covers in the game. */
        double travel() {
            return Math.hypot(dest.x() - sx, dest.y() - sy);
        }
    }

    /** Every line the map draws now (as its last paint did, minus the debug view). */
    static List<Route> drawn() {
        List<Route> out = new ArrayList<Route>();
        GalaxyMapPanel map = GameMap.mapPanel();
        if (map == null || !GameMap.inGame()) {
            return out;
        }
        IMapHandler ui = map.parent();
        Empire pl = GameMap.player();
        try {
            // drawWorkingFlightPaths: the order previews.
            for (FlightPathSprite fp : new ArrayList<FlightPathSprite>(FlightPathSprite.workingPaths())) {
                if (fp != null && fp.destination() != null && ui.shouldDrawSprite(fp)) {
                    add(out, path(fp, fp.destination()));
                }
            }
            // drawShipsAndPath: ships under way, and the monsters' announced paths.
            if (ui.drawShips()) {
                boolean war = GalaxyMapPanel.isWarView();
                Object target = Reflect.getStatic(GalaxyMapPanel.class, "targetSysId");
                int targetSysId = target instanceof Integer ? (Integer) target : -1;
                for (Ship sh : new ArrayList<Ship>(pl.visibleShips())) {
                    if (sh == null || !sh.displayed()) {
                        continue;
                    }
                    if (war && !((sh.inTransit() || sh.isDeployed()) && sh.destSysId() == targetSysId)) {
                        continue; // the war view draws only the ships heading for its system
                    }
                    if (!(sh.isDeployed() || sh.retreating() || sh.inTransit() || sh.isRallied())
                            || !ui.shouldDrawSprite(sh.pathSprite())) {
                        continue;
                    }
                    if (pl.knowETA(sh) && sh.pathSprite() != null) {
                        add(out, path(sh.pathSprite(), sh.pathSprite().destination()));
                    } else if (!war || pl.knowETA(sh)) {
                        if (GameSession.instance().options().selectedTrackUFOsAcrossTurns()) {
                            StarSystem suspected = pl.suspectedDestinationOfVisibleShip(sh);
                            if (suspected != null) {
                                add(out, ship(sh, suspected));
                            }
                        }
                    }
                }
                for (SpaceMonster m : new ArrayList<SpaceMonster>(pl.visibleMonsters())) {
                    if (m == null || !m.displayed() || (war && !(m.inTransit() && m.destSysId() == targetSysId))) {
                        continue;
                    }
                    if (m.event != null && m.event.notified() && m.pathSprite() != null) {
                        add(out, path(m.pathSprite(), m.pathSprite().destination()));
                    }
                }
            }
            // drawStarSystems: rally lines and colonies' transport lines.
            for (int id = 0; id < GameMap.galaxy().numStarSystems(); id++) {
                StarSystem sys = GameMap.galaxy().system(id);
                SystemTransportSprite ts = sys.transportSprite();
                if (ts != null && ui.shouldDrawSprite(ts) && ts.starSystem() != null && transportDrawn(ui, ts)) {
                    add(out, new Route(Loc.get("ui", "route.transports", "from", Glance.systemName(sys),
                            "dest", where(ts.starSystem())), sys.x(), sys.y(), ts.starSystem()));
                }
                ShipRelocationSprite rs = sys.rallySprite();
                if (rs != null && ui.shouldDrawSprite(rs) && rs.starSystem() != null && sys.colony() != null) {
                    add(out, new Route(Loc.get("ui", "route.rally", "from", Glance.systemName(sys),
                            "dest", where(rs.starSystem())), sys.x(), sys.y(), rs.starSystem()));
                }
            }
        } catch (RuntimeException e) {
            ModLog.error("routes: reading the drawn lines failed", e);
        }
        return out;
    }

    // SystemTransportSprite's line has a colour (is drawn) while hovered or
    // clicked at either end, or while the colony sends at least the
    // minimum shown (FlightPathSprite.systemTransportLineColor, default 1).
    private static boolean transportDrawn(IMapHandler ui, SystemTransportSprite ts) {
        StarSystem from = ts.homeSystem();
        StarSystem dest = ts.starSystem();
        return ui.isHovering(from) || ui.isClicked(from) || ui.isHovering(dest) || ui.isClicked(dest)
                || from.transportAmt() >= 1;
    }

    private static void add(List<Route> out, Route r) {
        if (r == null || r.travel() < 0.05) {
            return; // none, or a line from a star to itself (nothing drawn)
        }
        for (Route o : out) {
            if (o.name().equals(r.name()) && o.dest() == r.dest() && o.x0() == r.x0() && o.y0() == r.y0()) {
                return; // the same line drawn twice (a working path over the ship's own)
            }
        }
        out.add(r);
    }

    // A FlightPathSprite's line: from its ship, or from its source star (rally or transports).
    private static Route path(FlightPathSprite fp, StarSystem dest) {
        if (dest == null) {
            return null;
        }
        Ship sh = fp.ship();
        if (sh != null) {
            if (sh instanceof ShipFleet && !sh.displayed()
                    && !FlightPathSprite.workingPaths().contains(fp)) {
                return null; // FlightPathSprite.draw: never without its fleet
            }
            return ship(sh, dest);
        }
        Object from = Reflect.get(fp, "from");
        if (!(from instanceof StarSystem)) {
            return null;
        }
        StarSystem src = (StarSystem) from;
        boolean rally = Boolean.TRUE.equals(Reflect.get(fp, "isColonyRelocation"));
        return new Route(Loc.get("ui", rally ? "route.rally" : "route.transports", "from", Glance.systemName(src),
                "dest", where(dest)), src.x(), src.y(), dest);
    }

    private static Route ship(Ship sh, StarSystem dest) {
        String name;
        if (sh instanceof Transport) {
            name = Glance.transportTitle((Transport) sh);
        } else if (sh instanceof ShipFleet) {
            name = Glance.fleetName((ShipFleet) sh);
        } else {
            return null;
        }
        // FlightPathSprite.drawShipPath starts the line at the ship's icon
        // (centerMapX/Y). A fleet that orbits, leaves or rallies is drawn
        // beside its star (ShipFleet.mapX/mapY), so its line starts there; a
        // ship in transit is drawn at its position, which its icon covers.
        float x0 = sh.x();
        float y0 = sh.y();
        GalaxyMapPanel map = GameMap.mapPanel();
        if (map != null && !sh.inTransit() && sh instanceof Sprite) {
            Float gx = Reflect.call(map, "objX", new Class<?>[] {int.class}, ((Sprite) sh).centerMapX(map));
            Float gy = Reflect.call(map, "objY", new Class<?>[] {int.class}, ((Sprite) sh).centerMapY(map));
            if (gx != null && gy != null) {
                x0 = gx;
                y0 = gy;
            } else {
                ModLog.error("routes: cannot place the start of " + name + "'s line as drawn; using its position",
                        null);
            }
        }
        return new Route(Loc.get("ui", "route.fleet", "fleet", name, "dest", where(dest)),
                x0, y0, dest, sh.x(), sh.y());
    }

    /**
     * What a cell adds for routes (owner, 2026-12-02, replacing the drawn
     * line's "route start" / "ly along" / "route end"): a cell holding a star
     * names the ships bound for it whose destination the player can know
     * (their own; another's only while Empire.knowETA, as the fleet panel
     * shows it), with the turns left: "Psilon Fleet: Colony Ship, arrives in
     * 2 turns; Alkari Fleet: 3 Fighters, Enemy, arrives in 5 turns". A cell
     * part-way along a drawn line says "On route: Psilon Fleet: Colony Ship
     * to orange star (0, -3)". The cells a line starts or ends in add
     * nothing for it (the ship and its destination say it). Null when
     * nothing applies.
     */
    static String cellPart(int east, int north, int size) {
        MapFrame f = GameMap.frame();
        float[] box = GameMap.box(f, east, north, size);
        double minX = Math.min(box[0], box[2]);
        double maxX = Math.max(box[0], box[2]);
        double minY = Math.min(box[1], box[3]);
        double maxY = Math.max(box[1], box[3]);
        List<String> out = new ArrayList<String>();
        String arriving = arrivals(minX, maxX, minY, maxY);
        if (arriving != null) {
            out.add(arriving);
        }
        String along = along(minX, maxX, minY, maxY);
        if (along != null) {
            out.add(along);
        }
        return out.isEmpty() ? null : String.join(". ", out);
    }

    // The ships bound for a star in the cell, as far as the player can know.
    private static String arrivals(double minX, double maxX, double minY, double maxY) {
        if (!GameMap.inGame()) {
            return null;
        }
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        try {
            for (int id = 0; id < GameMap.galaxy().numStarSystems(); id++) {
                StarSystem sys = GameMap.galaxy().system(id);
                if (sys == null || pl.hiddenSystem(sys) || !in(minX, maxX, minY, maxY, sys.x(), sys.y())) {
                    continue;
                }
                List<Ship> bound = new ArrayList<Ship>();
                for (ShipFleet fl : GameMap.galaxy().ships.allFleets(pl.id)) {
                    bound.add(fl);
                }
                for (Ship sh : new ArrayList<Ship>(pl.visibleShips())) {
                    if (sh != null && sh.empId() != pl.id) {
                        bound.add(sh);
                    }
                }
                for (SpaceMonster m : new ArrayList<SpaceMonster>(pl.visibleMonsters())) {
                    bound.add(m);
                }
                for (Transport tr : ownTransports(pl)) {
                    bound.add(tr);
                }
                java.util.Set<Ship> said = new java.util.HashSet<Ship>();
                for (Ship sh : bound) {
                    if (sh == null || !said.add(sh) || sh.destSysId() != id || !pl.knowETA(sh)) {
                        continue;
                    }
                    String line = arrival(sh, sys);
                    if (line != null) {
                        parts.add(line);
                    }
                }
            }
        } catch (RuntimeException e) {
            ModLog.error("routes: reading the ships bound for a cell failed", e);
        }
        return parts.isEmpty() ? null : String.join("; ", parts);
    }

    // The player's own transports under way (Galaxy.transports holds every empire's).
    private static List<Transport> ownTransports(Empire pl) {
        List<Transport> out = new ArrayList<Transport>();
        for (Transport tr : new ArrayList<Transport>(GameMap.galaxy().transports())) {
            if (tr != null && tr.empId() == pl.id) {
                out.add(tr);
            }
        }
        return out;
    }

    // "Psilon Fleet: Colony Ship, arrives in 2 turns", or null for a ship not under way to it.
    private static String arrival(Ship sh, StarSystem dest) {
        String name;
        int turns;
        if (sh instanceof SpaceMonster) {
            SpaceMonster m = (SpaceMonster) sh;
            if (!m.inTransit() || m.event == null || !m.event.notified()) {
                return null;
            }
            name = m.name();
            turns = m.travelTurnsRemainingAdjusted();
        } else if (sh instanceof ShipFleet) {
            ShipFleet fl = (ShipFleet) sh;
            if (fl.isEmpty() || !(fl.launched() || fl.isDeployed())) {
                return null;
            }
            String relation = Glance.relation(fl);
            name = relation == null ? Glance.fleetName(fl)
                    : Loc.get("ui", "route.arrival.relation", "name", Glance.fleetName(fl), "relation", relation);
            turns = fl.isDeployed() ? fl.travelTurnsAdjusted(dest) : fl.travelTurnsRemainingAdjusted();
        } else if (sh instanceof Transport) {
            Transport tr = (Transport) sh;
            if (!tr.inTransit()) {
                return null;
            }
            name = Glance.transportTitle(tr);
            turns = tr.travelTurnsRemainingAdjusted();
        } else {
            return null;
        }
        return Loc.get("ui", "route.arrival", "name", name, "eta", Glance.eta(turns));
    }

    // The drawn lines passing through the cell, neither starting nor ending in it.
    private static String along(double minX, double maxX, double minY, double maxY) {
        List<Route> routes = drawn();
        if (routes.isEmpty()) {
            return null;
        }
        Rectangle2D cell = new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
        List<String> parts = new ArrayList<String>();
        for (Route r : routes) {
            double x1 = r.dest().x();
            double y1 = r.dest().y();
            if (in(minX, maxX, minY, maxY, r.sx(), r.sy()) || in(minX, maxX, minY, maxY, x1, y1)) {
                continue; // the start (the ship's own cell) or the end (its arrivals): said there
            }
            if (!cell.intersectsLine(r.x0(), r.y0(), x1, y1) && !cell.contains(r.x0(), r.y0())) {
                continue;
            }
            double[] span = clip(minX, maxX, minY, maxY, r.x0(), r.y0(), x1, y1);
            double len = Math.hypot(x1 - r.x0(), y1 - r.y0());
            if (span != null && len > 0) {
                // The line drawn from a fleet's icon beside its star, up to
                // where it passes the star, is the fleet still at the star (the
                // route start's cell), not a stretch of the route.
                double tShip = ((r.sx() - r.x0()) * (x1 - r.x0()) + (r.sy() - r.y0()) * (y1 - r.y0())) / (len * len);
                span[0] = Math.max(span[0], Math.min(1, Math.max(0, tShip)));
                if (span[0] > span[1]) {
                    span = null;
                }
            }
            if (span == null || (span[1] - span[0]) * len < GRAZE * (maxX - minX)) {
                continue; // a corner graze, or the line beside the star it leaves
            }
            parts.add(r.name());
        }
        if (parts.isEmpty()) {
            return null;
        }
        return Loc.get("ui", parts.size() == 1 ? "route.one" : "route.many", "routes", String.join("; ", parts));
    }

    // A destination named as its cell names it, with its coordinates.
    private static String where(StarSystem sys) {
        String place = Glance.place(sys.id);
        return place == null ? Glance.systemName(sys) : place;
    }

    // A line crossing less of a cell than this share of its width grazes it.
    private static final double GRAZE = 0.1;

    // Liang-Barsky: the part [t0, t1] of the segment inside the box, or null.
    private static double[] clip(double minX, double maxX, double minY, double maxY, double x0, double y0, double x1,
            double y1) {
        double t0 = 0;
        double t1 = 1;
        double dx = x1 - x0;
        double dy = y1 - y0;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x0 - minX, maxX - x0, y0 - minY, maxY - y0};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) {
                    return null;
                }
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0) {
                    t0 = Math.max(t0, t);
                } else {
                    t1 = Math.min(t1, t);
                }
            }
        }
        return t0 <= t1 ? new double[] {t0, t1} : null;
    }

    // The cell's own half-open square (its west and south edges in, as cells hold things).
    private static boolean in(double minX, double maxX, double minY, double maxY, double x, double y) {
        return x >= minX && x < maxX && y > minY && y <= maxY;
    }

    private static String oneDecimal(double d) {
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }
}
