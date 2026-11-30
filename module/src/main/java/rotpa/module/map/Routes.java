package rotpa.module.map;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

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

    /** One drawn line: from a point (game coordinates) to a star. */
    record Route(String name, float x0, float y0, StarSystem dest) {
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
                            "dest", Glance.systemName(ts.starSystem())), sys.x(), sys.y(), ts.starSystem()));
                }
                ShipRelocationSprite rs = sys.rallySprite();
                if (rs != null && ui.shouldDrawSprite(rs) && rs.starSystem() != null && sys.colony() != null) {
                    add(out, new Route(Loc.get("ui", "route.rally", "from", Glance.systemName(sys),
                            "dest", Glance.systemName(rs.starSystem())), sys.x(), sys.y(), rs.starSystem()));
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
        if (r == null || Math.hypot(r.dest().x() - r.x0(), r.dest().y() - r.y0()) < 0.05) {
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
                "dest", Glance.systemName(dest)), src.x(), src.y(), dest);
    }

    private static Route ship(Ship sh, StarSystem dest) {
        String name;
        if (sh instanceof Transport) {
            name = Glance.transportTitle((Transport) sh);
        } else if (sh instanceof ShipFleet) {
            name = Glance.fleetTitle((ShipFleet) sh);
        } else {
            return null;
        }
        return new Route(Loc.get("ui", "route.fleet", "fleet", name, "dest", Glance.systemName(dest)),
                sh.x(), sh.y(), dest);
    }

    /**
     * What a cell adds for the drawn lines crossing its square: "On route:
     * Mrrshan Fleet to Mirak, 1.4 ly along, 2.1 ly to go"; the start and end
     * cells say "route start" / "route end". Null when no line crosses it.
     */
    static String cellPart(int east, int north, int size) {
        List<Route> routes = drawn();
        if (routes.isEmpty()) {
            return null;
        }
        MapFrame f = GameMap.frame();
        float[] box = GameMap.box(f, east, north, size);
        double minX = Math.min(box[0], box[2]);
        double maxX = Math.max(box[0], box[2]);
        double minY = Math.min(box[1], box[3]);
        double maxY = Math.max(box[1], box[3]);
        Rectangle2D cell = new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
        double cx = f.gameX(east);
        double cy = f.gameY(north);
        List<String> parts = new ArrayList<String>();
        for (Route r : routes) {
            double x1 = r.dest().x();
            double y1 = r.dest().y();
            if (!cell.intersectsLine(r.x0(), r.y0(), x1, y1) && !cell.contains(r.x0(), r.y0())) {
                continue;
            }
            boolean start = in(minX, maxX, minY, maxY, r.x0(), r.y0());
            boolean end = in(minX, maxX, minY, maxY, x1, y1);
            if (start && end) {
                parts.add(Loc.get("ui", "route.both", "name", r.name()));
            } else if (start) {
                parts.add(Loc.get("ui", "route.start", "name", r.name()));
            } else if (end) {
                parts.add(Loc.get("ui", "route.end", "name", r.name()));
            } else {
                double dx = x1 - r.x0();
                double dy = y1 - r.y0();
                double len = Math.hypot(dx, dy);
                double t = len <= 0 ? 0 : ((cx - r.x0()) * dx + (cy - r.y0()) * dy) / (len * len);
                t = Math.max(0, Math.min(1, t));
                parts.add(Loc.get("ui", "route.along", "name", r.name(), "along", oneDecimal(t * len),
                        "togo", oneDecimal((1 - t) * len)));
            }
        }
        if (parts.isEmpty()) {
            return null;
        }
        // Lines that read the same (several fleets of one name to one star) are said once, with their count.
        java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<String, Integer>();
        for (String p : parts) {
            counts.merge(p, 1, Integer::sum);
        }
        List<String> said = new ArrayList<String>();
        for (java.util.Map.Entry<String, Integer> e : counts.entrySet()) {
            said.add(e.getValue() == 1 ? e.getKey()
                    : Loc.get("ui", "route.repeated", "line", e.getKey(), "count", e.getValue()));
        }
        return Loc.get("ui", parts.size() == 1 ? "route.one" : "route.many", "routes", String.join("; ", said));
    }

    // The cell's own half-open square (its west and south edges in, as cells hold things).
    private static boolean in(double minX, double maxX, double minY, double maxY, double x, double y) {
        return x >= minX && x < maxX && y > minY && y <= maxY;
    }

    private static String oneDecimal(double d) {
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }
}
