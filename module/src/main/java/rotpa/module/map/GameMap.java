package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.galaxy.Galaxy;
import rotp.model.galaxy.Location;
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
import rotpa.core.map.Grid;
import rotpa.core.map.MapExtent;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;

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

    // The star systems and nebulae as the player's fog shows them, bucketed
    // once per turn and player: they never move, and what the fog hides
    // changes only as a turn is processed. Everything said about them is
    // read live from the game's own objects; only where they are is kept.
    private static MapIndex fixed;
    private static Galaxy fixedGalaxy;
    private static int fixedPlayer = -1;
    private static int fixedTurn = -1;
    private static int fixedHome = -1;

    private static MapIndex fixedLayer(MapFrame f, Galaxy g, Empire pl) {
        int turn = g.currentTurn();
        if (fixed != null && fixedGalaxy == g && fixedPlayer == pl.id && fixedTurn == turn
                && fixedHome == pl.homeSysId()) {
            return fixed;
        }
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
            things.add(new Thing("n" + i, Thing.Kind.NEBULA, n.x(), n.y(), n));
        }
        fixed = new MapIndex(f, things);
        fixedGalaxy = g;
        fixedPlayer = pl.id;
        fixedTurn = turn;
        fixedHome = pl.homeSysId();
        return fixed;
    }

    /**
     * Everything on the map the player's empire knows of, fog of war applied:
     * the moving things (fleets, transports, monsters) read fresh per call,
     * over the systems and nebulae bucketed once per turn.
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

    /** As {@link #inShipRange}, for a given range (a fleet's own, in targeting). */
    static boolean inRange(float x, float y, float range) {
        Empire pl = player();
        for (StarSystem sys : pl.systemsForCiv(pl.id)) {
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

    /**
     * Whether a cell touches a nebula: either of its diagonals crosses one
     * (the game's own path test; the point test is not public).
     */
    static boolean nebulaIn(float x0, float y0, float x1, float y1) {
        Location probe = new Location(x0, y0);
        return probe.passesThroughNebula(x0, y0, x1, y1) || probe.passesThroughNebula(x0, y1, x1, y0);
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
