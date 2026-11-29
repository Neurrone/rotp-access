package rotpa.module.map;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import rotp.model.Sprite;
import rotp.model.empires.Empire;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.main.MainUI;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;

/**
 * The map's coverage check (dev verb /mapcoverage): every star system,
 * fleet, transport and monster the game draws in the map's current view is
 * looked up in the mod's map index, at the cell the cursor would land on for
 * its position (so arrows, sweeps, jumps and the scanner reach it). Anything
 * drawn that the index lacks, or holds at another cell, is reported.
 */
public final class MapCoverage {
    private MapCoverage() {
    }

    public static String report() {
        if (!GameMap.inGame() || GameMap.mainUI() == null) {
            return "no game map showing\n";
        }
        MainUI main = GameMap.mainUI();
        GalaxyMapPanel map = main.map();
        Empire pl = GameMap.player();
        MapIndex index = GameMap.index();
        MapFrame f = index.frame();
        Map<Object, Boolean> drawn = new IdentityHashMap<Object, Boolean>();
        List<String> kinds = new ArrayList<String>();
        int[] counts = new int[4]; // systems, fleets, transports, monsters
        List<String> problems = new ArrayList<String>();

        for (int i = 0; i < GameMap.galaxy().numStarSystems(); i++) {
            StarSystem sys = GameMap.galaxy().system(i);
            if (sys != null && main.shouldDrawSprite(sys) && inView(map, sys)) {
                check(index, f, sys, "system " + sys.id + " " + Glance.systemName(sys), problems);
                counts[0]++;
                drawn.put(sys, Boolean.TRUE);
            }
        }
        // The ships the map draws (GalaxyMapPanel.drawShipsAndPath, outside war view): the
        // player's visible ships and monsters marked displayed by the last paint.
        if (main.drawShips()) {
            for (Ship sh : new ArrayList<Ship>(pl.visibleShips())) {
                if (sh == null || !sh.displayed() || !inView(map, (IMappedObject) sh)) {
                    continue;
                }
                boolean transport = sh instanceof rotp.model.galaxy.Transport;
                counts[transport ? 2 : 1]++;
                check(index, f, sh, (transport ? "transport " : "fleet ") + describe(sh), problems);
            }
            for (SpaceMonster m : new ArrayList<SpaceMonster>(pl.visibleMonsters())) {
                if (m == null || !m.displayed() || !inView(map, m)) {
                    continue;
                }
                counts[3]++;
                check(index, f, m, "monster " + m.name(), problems);
            }
        }
        kinds.add(counts[0] + " systems");
        kinds.add(counts[1] + " fleets");
        kinds.add(counts[2] + " transports");
        kinds.add(counts[3] + " monsters");
        StringBuilder out = new StringBuilder();
        out.append("map view: ").append(String.join(", ", kinds)).append(" drawn\n");
        out.append("map index: ").append(index.size()).append(" things\n");
        for (String p : problems) {
            out.append(p).append('\n');
        }
        out.append(problems.isEmpty() ? "every drawn object is at its cursor cell\n"
                : problems.size() + " not reachable\n");
        return out.toString();
    }

    private static String describe(Ship sh) {
        return sh.getClass().getSimpleName() + " of empire " + sh.empId() + " at " + sh.x() + "," + sh.y();
    }

    // Drawn inside the visible map panel.
    private static boolean inView(GalaxyMapPanel map, IMappedObject o) {
        int x = map.mapX(o.x());
        int y = map.mapY(o.y());
        return x >= 0 && y >= 0 && x < map.getWidth() && y < map.getHeight();
    }

    private static void check(MapIndex index, MapFrame f, Object ref, String what, List<String> problems) {
        IMappedObject o = (IMappedObject) ref;
        int east = GameMap.cellEast(f, o.x());
        int north = GameMap.cellNorth(f, o.y());
        for (MapEntity e : index.in(east, north, 1)) {
            if (((Thing) e).ref() == ref) {
                return;
            }
        }
        boolean anywhere = false;
        for (MapEntity e : index.entities()) {
            if (((Thing) e).ref() == ref) {
                anywhere = true;
                break;
            }
        }
        problems.add((anywhere ? "WRONG CELL " : "MISSING ") + what + " (cell " + east + "," + north + ")");
    }

    static boolean isSprite(Object o) {
        return o instanceof Sprite;
    }
}
