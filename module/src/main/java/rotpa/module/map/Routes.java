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
        return new Route(Loc.get("ui", "route.fleet", "fleet", name, "dest", Glance.systemName(dest)),
                x0, y0, dest, sh.x(), sh.y());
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
        List<String> parts = new ArrayList<String>();
        for (Route r : routes) {
            double x1 = r.dest().x();
            double y1 = r.dest().y();
            boolean start = in(minX, maxX, minY, maxY, r.sx(), r.sy());
            if (!start && !cell.intersectsLine(r.x0(), r.y0(), x1, y1) && !cell.contains(r.x0(), r.y0())) {
                continue;
            }
            boolean end = in(minX, maxX, minY, maxY, x1, y1);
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
            if (!start && !end && (span == null || (span[1] - span[0]) * len < GRAZE * (maxX - minX))) {
                continue; // a corner graze, or the line beside the star it leaves
            }
            if (start && end) {
                parts.add(Loc.get("ui", "route.both", "name", r.name()));
            } else if (start) {
                parts.add(Loc.get("ui", "route.start", "name", r.name()));
            } else if (end) {
                parts.add(Loc.get("ui", "route.end", "name", r.name()));
            } else {
                // The middle of the stretch of line inside the cell.
                double t = (span[0] + span[1]) / 2;
                // Distances as the game travels them: from the ship's position,
                // though the line may be drawn from its icon beside the star.
                double togo = (1 - t) * len;
                double along = Math.max(0, r.travel() - togo);
                parts.add(Loc.get("ui", "route.along", "name", r.name(), "along", oneDecimal(along),
                        "togo", oneDecimal(togo)));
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
