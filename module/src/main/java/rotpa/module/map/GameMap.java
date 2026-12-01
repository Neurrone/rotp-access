package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.galaxy.Galaxy;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.Nebula;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.game.GameSession;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.main.MainUI;
import rotpa.core.loc.Loc;
import rotpa.core.map.Grid;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapExtent;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * The galaxy map as the player's empire knows it, read live from the game:
 * the frame (origin = the original homeworld), the galaxy's extent, the
 * things on the map (fog of war applied: only systems the player's view
 * holds and ships the player's empire sees), the ship range. Nothing is kept:
 * each call reads the game again.
 */
final class GameMap {
    private GameMap() {
    }

    /** A game is running with a player. */
    static boolean inGame() {
        GameSession s = GameSession.instance();
        return s != null && s.galaxy() != null && s.galaxy().player() != null && s.status().inProgress();
    }

    static Galaxy galaxy() {
        return GameSession.instance().galaxy();
    }

    static Empire player() {
        return galaxy().player();
    }

    /** The main map screen, when it is the panel shown. */
    static MainUI mainUI() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        return p instanceof MainUI ? (MainUI) p : null;
    }

    /** The map the cursor works on: a host screen's when one shows ({@link MapHosts}), else the main map's. */
    static GalaxyMapPanel mapPanel() {
        MapHost h = MapHosts.shown();
        if (h != null) {
            return h.mapPanel();
        }
        MainUI m = mainUI();
        return m == null ? null : m.map();
    }

    /** Map coordinates: light-years from the original homeworld (Empire.homeSysId, final). */
    static MapFrame frame() {
        StarSystem home = galaxy().system(player().homeSysId());
        return new MapFrame(home.x(), home.y());
    }

    static MapExtent extent(MapFrame f) {
        Galaxy g = galaxy();
        return MapExtent.ofGame(f, 0, 0, g.width(), g.height());
    }

    // The star systems and nebulae as the player's fog shows them, read
    // fresh on every call (owner ruling: no cache of game state, so a system
    // the player's fog reveals mid-turn is on the map at once).
    private static MapIndex fixedLayer(MapFrame f, Galaxy g, Empire pl) {
        List<Thing> things = new ArrayList<Thing>();
        for (int i = 0; i < g.numStarSystems(); i++) {
            StarSystem sys = g.system(i);
            if (sys == null || pl.hiddenSystem(sys)) {
                continue;
            }
            things.add(new Thing("s" + sys.id, Thing.Kind.SYSTEM, sys.x(), sys.y(), sys));
        }
        List<Nebula> nebulas = g.nebulas();
        for (int i = 0; i < nebulas.size(); i++) {
            Nebula n = nebulas.get(i);
            float[] at = nebulaPoint(n);
            things.add(new Thing("n" + i, Thing.Kind.NEBULA, at[0], at[1], n));
        }
        return new MapIndex(f, things);
    }

    /**
     * Where the scanner puts a nebula: a point inside it, so a jump there
     * lands in the nebula (and says "Entering nebula"). Nebula.x()/y() are
     * its bounding box's top-left corner, which lies outside the drawn
     * shape; its centre is inside for the game's rectangular nebulae, and for
     * a "real" (irregular) one that is hollow there, the inside point nearest
     * the centre on a 1 ly grid over its box.
     */
    static float[] nebulaPoint(Nebula n) {
        Float cx = Reflect.call(n, "centerX");
        Float cy = Reflect.call(n, "centerY");
        if (cx == null || cy == null) {
            return new float[] {n.x(), n.y()};
        }
        if (n.passesThroughNebula(cx, cy, cx, cy)) {
            return new float[] {cx, cy};
        }
        float w = 2 * (cx - n.x());
        float h = 2 * (cy - n.y());
        float[] best = null;
        float bestD = Float.MAX_VALUE;
        for (float y = n.y() + 0.5f; y < n.y() + h; y += 1f) {
            for (float x = n.x() + 0.5f; x < n.x() + w; x += 1f) {
                float d = (x - cx) * (x - cx) + (y - cy) * (y - cy);
                if (d < bestD && n.passesThroughNebula(x, y, x, y)) {
                    bestD = d;
                    best = new float[] {x, y};
                }
            }
        }
        return best != null ? best : new float[] {cx, cy};
    }

    /**
     * Everything on the map the player's empire knows of, fog of war applied:
     * the systems and nebulae, with the moving things (fleets, transports,
     * monsters) layered over them, all read fresh per call.
     */
    static MapIndex index() {
        MapFrame f = frame();
        Galaxy g = galaxy();
        Empire pl = player();
        MapIndex base = fixedLayer(f, g, pl);
        List<Thing> things = new ArrayList<Thing>();
        for (ShipFleet fl : g.ships.allFleets(pl.id)) {
            if (fl != null && !fl.isEmpty()) {
                things.add(new Thing(fl, Thing.Kind.FLEET, fl.x(), fl.y(), fl));
            }
        }
        for (Ship sh : new ArrayList<Ship>(pl.visibleShips())) {
            if (sh == null || sh.empId() == pl.id && sh instanceof ShipFleet) {
                continue; // own fleets came from the fleet list
            }
            if (sh instanceof SpaceMonster) {
                continue; // from the monster list
            }
            if (sh instanceof ShipFleet) {
                ShipFleet fl = (ShipFleet) sh;
                if (fl.isEmpty() || !fl.isActive()) {
                    continue;
                }
                things.add(new Thing(fl, Thing.Kind.FLEET, fl.x(), fl.y(), fl));
            } else if (sh instanceof Transport) {
                Transport tr = (Transport) sh;
                if (tr.size() <= 0 && tr.empId() != pl.id) {
                    continue;
                }
                things.add(new Thing(tr, Thing.Kind.TRANSPORT, tr.x(), tr.y(), tr));
            }
        }
        // The player's own transports in flight (visibleShips may not list them).
        for (Transport tr : g.transports()) {
            if (tr != null && tr.empId() == pl.id && tr.inTransit() && !containsKey(things, tr)) {
                things.add(new Thing(tr, Thing.Kind.TRANSPORT, tr.x(), tr.y(), tr));
            }
        }
        for (SpaceMonster m : new ArrayList<SpaceMonster>(pl.visibleMonsters())) {
            if (m != null && m.alive()) {
                things.add(new Thing(m, Thing.Kind.MONSTER, m.x(), m.y(), m));
            }
        }
        return new MapIndex(base, things);
    }

    private static boolean containsKey(List<Thing> things, Object key) {
        for (Thing t : things) {
            if (t.key().equals(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a game point is inside the empire's ship (fuel) range, as the
     * map draws it: within shipRange of one of the player's colonies or an
     * ally's colony the player knows of.
     */
    static boolean inShipRange(float x, float y) {
        return inRange(x, y, player().shipRange());
    }

    /**
     * The spoken range band of a game point, as the map's "show ranges"
     * option draws it (GalaxyMapPanel.drawExtendedRangeDisplay): the filled
     * area within shipRange ("In Range"), the outer outline within scoutRange
     * (shipRange plus the Reserve Fuel Tanks bonus), or outside both. The
     * middle band is empty while the empire has no reserve fuel bonus.
     */
    static String rangeWord(float x, float y) {
        Empire pl = player();
        if (inRange(x, y, pl.shipRange())) {
            return GameText.t("MAIN_IN_RANGE_DESC");
        }
        if (inRange(x, y, pl.scoutRange())) {
            return Loc.get("ui", "map.range.reserve");
        }
        return GameText.t("MAIN_OUT_OF_RANGE_DESC");
    }

    /**
     * A star's range band as its side panel says it (SystemPanel: the
     * game's own SystemInfo.inShipRange / inScoutRange for the system), in
     * the words of the map's bands (owner ruling 2026-12-01).
     */
    static String rangeWord(StarSystem sys) {
        Empire pl = player();
        if (pl.sv.inShipRange(sys.id)) {
            return GameText.t("MAIN_IN_RANGE_DESC");
        }
        if (pl.sv.inScoutRange(sys.id)) {
            return Loc.get("ui", "map.range.reserve");
        }
        return GameText.t("MAIN_OUT_OF_RANGE_DESC");
    }

    /**
     * What a cell takes its range band from (owner ruling 2026-12-01): the
     * star it holds (the one nearest the point x, y when it holds several),
     * else the fleet, transport or monster nearest that point, else null (an
     * empty cell: the point itself).
     */
    static IMappedObject rangeObject(int east, int north, int size, float x, float y) {
        IMappedObject star = null;
        IMappedObject other = null;
        float starD = Float.MAX_VALUE;
        float otherD = Float.MAX_VALUE;
        for (MapEntity e : index().in(east, north, size)) {
            if (!(e instanceof Thing) || ((Thing) e).kind() == Thing.Kind.NEBULA
                    || !(((Thing) e).ref() instanceof IMappedObject)) {
                continue;
            }
            Thing t = (Thing) e;
            IMappedObject o = (IMappedObject) t.ref(); // its live position
            float d = o.distanceTo(x, y);
            if (t.kind() == Thing.Kind.SYSTEM) {
                if (d < starD) {
                    starD = d;
                    star = o;
                }
            } else if (d < otherD) {
                otherD = d;
                other = o;
            }
        }
        return star != null ? star : other;
    }

    /** The objects of a cell that have a range band: its stars, fleets, transports and monsters (live refs). */
    static List<Object> rangeObjects(int east, int north, int size) {
        List<Object> out = new ArrayList<Object>();
        for (MapEntity e : index().in(east, north, size)) {
            if (e instanceof Thing && ((Thing) e).kind() != Thing.Kind.NEBULA
                    && ((Thing) e).ref() instanceof IMappedObject) {
                out.add(((Thing) e).ref());
            }
        }
        return out;
    }

    /** As {@link #inShipRange}, for a given range (a fleet's own, in targeting). */
    static boolean inRange(float x, float y, float range) {
        Empire pl = player();
        for (StarSystem sys : pl.systemsForCivNoSpy(pl.id)) { // the systems the map draws ranges round
            if (sys.distanceTo(x, y) <= range) {
                return true;
            }
        }
        for (Empire ally : pl.allies()) {
            for (StarSystem sys : ally.allColonizedSystems()) {
                if (pl.sv.empId(sys.id) == ally.id && sys.distanceTo(x, y) <= range) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The nebulae a cell touches, in the galaxy's order: either of its diagonals crosses each. */
    static List<Nebula> nebulaeIn(float x0, float y0, float x1, float y1) {
        List<Nebula> out = new ArrayList<Nebula>();
        java.awt.geom.Line2D.Float d1 = new java.awt.geom.Line2D.Float(x0, y0, x1, y1);
        java.awt.geom.Line2D.Float d2 = new java.awt.geom.Line2D.Float(x0, y1, x1, y0);
        Class<?>[] types = {java.awt.geom.Line2D.class};
        for (Nebula n : galaxy().nebulas()) {
            Boolean a = Reflect.call(n, "intersects", types, d1); // Nebula.intersects(Line2D), the path test
            Boolean b = Boolean.TRUE.equals(a) ? a : Reflect.call(n, "intersects", types, d2);
            if (Boolean.TRUE.equals(a) || Boolean.TRUE.equals(b)) {
                out.add(n);
            }
        }
        return out;
    }

    /**
     * The nebula edges crossed from a cell touching before to one touching
     * now, each by its name: "Leaving NGC 64 Nebula", then "Entering ...";
     * nothing when before is unknown (null).
     */
    static List<String> nebulaCrossings(List<Nebula> before, List<Nebula> now) {
        List<String> out = new ArrayList<String>();
        if (before == null) {
            return out;
        }
        for (Nebula n : before) {
            if (!now.contains(n)) {
                out.add(Loc.get("ui", "map.nebula.leave", "name", Glance.nebulaName(n)));
            }
        }
        for (Nebula n : now) {
            if (!before.contains(n)) {
                out.add(Loc.get("ui", "map.nebula.enter", "name", Glance.nebulaName(n)));
            }
        }
        return out;
    }

    /** The cell's game-coordinate box: {minX, minY, maxX, maxY}. */
    static float[] box(MapFrame f, int east, int north, int size) {
        float x0 = (float) f.gameX(Grid.low(east, size));
        float x1 = (float) f.gameX(Grid.high(east, size));
        float y0 = (float) f.gameY(Grid.high(north, size));
        float y1 = (float) f.gameY(Grid.low(north, size));
        return new float[] {x0, y0, x1, y1};
    }

    static int cellEast(MapFrame f, float gameX) {
        return Grid.unitCentre(f.east(gameX));
    }

    static int cellNorth(MapFrame f, float gameY) {
        return Grid.unitCentre(f.north(gameY));
    }
}
