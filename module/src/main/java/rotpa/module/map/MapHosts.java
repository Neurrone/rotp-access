package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotpa.contracts.ModLog;

/**
 * The other screens' maps the cursor can drive ({@link MapHost}), registered
 * by their screens at module load. The one showing, if any, is where the
 * cursor works; with none, it is the main map's.
 */
public final class MapHosts {
    private MapHosts() {
    }

    private static final List<MapHost> HOSTS = new ArrayList<MapHost>();

    public static void register(MapHost h) {
        HOSTS.add(h);
    }

    /** The host whose map is showing, or null (then the main map's rules apply). */
    static MapHost shown() {
        if (!GameMap.inGame()) {
            return null;
        }
        for (MapHost h : HOSTS) {
            try {
                if (h.shown()) {
                    return h;
                }
            } catch (Throwable t) {
                ModLog.error("map host " + h + " failed its shown check", t);
            }
        }
        return null;
    }

    /** The showing host's addition to a thing's glance, or null. */
    static String extra(Object ref) {
        MapHost h = shown();
        if (h == null) {
            return null;
        }
        try {
            String e = h.extra(ref);
            // The glance joins its parts with full stops: a sentence's own goes.
            return e == null ? null : e.trim().replaceAll("[.]$", "");
        } catch (Throwable t) {
            ModLog.error("map host glance part failed", t);
            return null;
        }
    }

    /** The showing host's own first scanner category, or null. */
    static rotpa.core.map.ScannerCategory category() {
        MapHost h = shown();
        if (h == null) {
            return null;
        }
        try {
            return h.scannerCategory();
        } catch (Throwable t) {
            ModLog.error("map host scanner category failed", t);
            return null;
        }
    }

    /** The showing host's extra Systems subcategories (none without a host). */
    static List<rotpa.core.map.ScannerCategory.Sub> systemSubs() {
        MapHost h = shown();
        if (h == null) {
            return java.util.Collections.emptyList();
        }
        try {
            return h.systemSubcategories();
        } catch (Throwable t) {
            ModLog.error("map host scanner subcategories failed", t);
            return java.util.Collections.emptyList();
        }
    }

    /** The star system a scanner entity stands for, or null (for hosts' category filters). */
    public static rotp.model.galaxy.StarSystem system(rotpa.core.map.MapEntity e) {
        return e instanceof Thing ? ((Thing) e).system() : null;
    }

    /** The fleet a scanner entity stands for (a FLEET thing), or null. */
    public static rotp.model.galaxy.ShipFleet fleet(rotpa.core.map.MapEntity e) {
        return e instanceof Thing && ((Thing) e).kind() == Thing.Kind.FLEET
                && ((Thing) e).ref() instanceof rotp.model.galaxy.ShipFleet
                ? (rotp.model.galaxy.ShipFleet) ((Thing) e).ref() : null;
    }
}
