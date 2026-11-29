package rotpa.core.map;

import rotpa.core.loc.Loc;

/**
 * Directions and offsets as words (port of ES2 CompassDirections), in map
 * coordinates: east and north.
 *
 * <p>The eight compass words are arcs CENTRED on the compass points (north
 * runs 337.5 through 22.5 degrees), which is how people describe a heading
 * aloud. Offsets are said as their two components, east/west first ("3 east,
 * 2 north"), the order coordinates are spoken in, so a thing heard at an
 * offset from a known pair can be placed by adding. A zero component is left
 * out; both zero is "here".</p>
 */
public final class Compass {
    private Compass() {
    }

    static final String TABLE = "ui";

    private static final String[] WORDS = {
        "map.dir.north", "map.dir.northeast", "map.dir.east", "map.dir.southeast",
        "map.dir.south", "map.dir.southwest", "map.dir.west", "map.dir.northwest",
    };

    private static final String[] WORDS16 = {
        "map.dir.north", "map.dir.north_northeast", "map.dir.northeast", "map.dir.east_northeast",
        "map.dir.east", "map.dir.east_southeast", "map.dir.southeast", "map.dir.south_southeast",
        "map.dir.south", "map.dir.south_southwest", "map.dir.southwest", "map.dir.west_southwest",
        "map.dir.west", "map.dir.west_northwest", "map.dir.northwest", "map.dir.north_northwest",
    };

    /** The bearing of an offset in degrees clockwise from north, in [0, 360). */
    public static double bearing(double east, double north) {
        double degrees = Math.toDegrees(Math.atan2(east, north));
        if (degrees < 0.0) {
            degrees += 360.0;
        }
        return degrees >= 360.0 ? 0.0 : degrees;
    }

    /** The Loc key of the eight-word compass arc a bearing falls in. */
    public static String keyForBearing(double bearing) {
        int arc = (int) Math.floor((bearing + 22.5) / 45.0);
        return WORDS[Cycle.wrap(arc, WORDS.length)];
    }

    /** The Loc key of the sixteen-word compass arc a bearing falls in. */
    public static String keyForBearing16(double bearing) {
        int arc = (int) Math.floor((bearing + 11.25) / 22.5);
        return WORDS16[Cycle.wrap(arc, WORDS16.length)];
    }

    /** The eight-word direction of an offset, e.g. "northeast". */
    public static String direction(double east, double north) {
        return Loc.get(TABLE, keyForBearing(bearing(east, north)));
    }

    /** The sixteen-word direction of an offset, e.g. "north-northeast". */
    public static String direction16(double east, double north) {
        return Loc.get(TABLE, keyForBearing16(bearing(east, north)));
    }

    /** An offset in words: "3 east, 2 north"; "here" when both are zero. */
    public static String offsets(int east, int north) {
        return offsets(east, north, false);
    }

    /** An offset in words, the short form "3e, 2n" when {@code shortened}. */
    public static String offsets(int east, int north, boolean shortened) {
        String ew = east == 0 ? null : Loc.get(TABLE,
                (east > 0 ? "map.offset.east" : "map.offset.west") + (shortened ? "_short" : ""),
                "n", Math.abs(east));
        String ns = north == 0 ? null : Loc.get(TABLE,
                (north > 0 ? "map.offset.north" : "map.offset.south") + (shortened ? "_short" : ""),
                "n", Math.abs(north));
        if (ew == null && ns == null) {
            return Loc.get(TABLE, "map.offset.here");
        }
        if (ew == null) {
            return ns;
        }
        if (ns == null) {
            return ew;
        }
        return Loc.get(TABLE, "map.offset.join", "first", ew, "second", ns);
    }

    /**
     * The offset from one map point to another, each first rounded to the
     * unit cell it is spoken as, so the arithmetic matches the coordinates the
     * player hears for both.
     */
    public static String offsetsBetween(double fromEast, double fromNorth, double toEast, double toNorth,
            boolean shortened) {
        return offsets(Grid.unitCentre(toEast) - Grid.unitCentre(fromEast),
                Grid.unitCentre(toNorth) - Grid.unitCentre(fromNorth), shortened);
    }

    /** Straight-line distance in light-years. */
    public static double distance(double fromEast, double fromNorth, double toEast, double toNorth) {
        return Math.hypot(toEast - fromEast, toNorth - fromNorth);
    }

    /** A distance in whole light-years: "1 light year", "12 light years". */
    public static String distanceText(double lightYears) {
        long n = Math.round(lightYears);
        return n == 1 ? Loc.get(TABLE, "map.distance.one") : Loc.get(TABLE, "map.distance", "n", n);
    }
}
