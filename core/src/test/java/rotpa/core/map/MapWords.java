package rotpa.core.map;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rotpa.core.loc.Loc;

/** Installs the map's English "ui" strings for tests, and small builders. */
final class MapWords {
    private MapWords() {
    }

    static void install() {
        Map<String, String> ui = new HashMap<String, String>();
        String[][] kv = {
            {"map.dir.north", "north"}, {"map.dir.northeast", "northeast"},
            {"map.dir.east", "east"}, {"map.dir.southeast", "southeast"},
            {"map.dir.south", "south"}, {"map.dir.southwest", "southwest"},
            {"map.dir.west", "west"}, {"map.dir.northwest", "northwest"},
            {"map.dir.north_northeast", "north-northeast"}, {"map.dir.east_northeast", "east-northeast"},
            {"map.dir.east_southeast", "east-southeast"}, {"map.dir.south_southeast", "south-southeast"},
            {"map.dir.south_southwest", "south-southwest"}, {"map.dir.west_southwest", "west-southwest"},
            {"map.dir.west_northwest", "west-northwest"}, {"map.dir.north_northwest", "north-northwest"},
            {"map.offset.east", "{n} east"}, {"map.offset.west", "{n} west"},
            {"map.offset.north", "{n} north"}, {"map.offset.south", "{n} south"},
            {"map.offset.east_short", "{n}e"}, {"map.offset.west_short", "{n}w"},
            {"map.offset.north_short", "{n}n"}, {"map.offset.south_short", "{n}s"},
            {"map.offset.join", "{first}, {second}"}, {"map.offset.here", "here"},
            {"map.distance", "{n} light years"}, {"map.distance.one", "1 light year"},
            {"map.objects.one", "1 object"}, {"map.objects.many", "{count} objects"},
            {"map.sweep.start", "Sweep {direction}, {objects}"},
            {"map.sweep.start_from", "Sweep {direction} from {from}, {objects}"},
            {"map.sweep.restart", "New sweep {direction}, {objects}"},
            {"map.sweep.restart_from", "New sweep {direction} from {from}, {objects}"},
            {"map.sweep.ended", "Sweep ended"}, {"map.sweep.nothing", "Nothing {direction}"},
            {"map.sweep.first", "Start of sweep"},
            {"map.scanner.empty", "Nothing to scan"},
            {"map.survey.radius", "Radius {radius} light years"},
            {"map.survey.none", "Nothing within {radius} light years"},
            {"position", "{index} of {count}"},
        };
        for (String[] p : kv) {
            ui.put(p[0], p[1]);
        }
        Map<String, Map<String, String>> tables = new HashMap<String, Map<String, String>>();
        tables.put("ui", ui);
        Loc.installFallback(tables);
        Loc.install(Loc.FALLBACK_LANGUAGE, Collections.<String, Map<String, String>>emptyMap());
    }

    /** A frame with the origin at game (0, 0), so east = x and north = -y. */
    static final MapFrame ORIGIN = new MapFrame(0, 0);

    /** An entity at map coordinates (east, north) in the ORIGIN frame. */
    static MapEntity at(Object key, double east, double north) {
        return MapEntity.of(key, "thing", (float) east, (float) -north);
    }

    static MapEntity at(Object key, Object kind, double east, double north) {
        return MapEntity.of(key, kind, (float) east, (float) -north);
    }

    static MapIndex index(MapEntity... es) {
        return new MapIndex(ORIGIN, List.of(es));
    }
}
