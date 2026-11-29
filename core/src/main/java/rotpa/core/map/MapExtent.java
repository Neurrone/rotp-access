package rotpa.core.map;

/**
 * The galaxy's extent box in map coordinates (light-years east/north of the
 * origin), inclusive at both ends: what an arrow move tests before it
 * happens, so the player hears "edge of galaxy" instead of walking into
 * nothing.
 */
public record MapExtent(double lowEast, double highEast, double lowNorth, double highNorth) {

    /**
     * The extent of a game-coordinate box (min/max x and y as the game
     * measures them, y growing downward).
     */
    public static MapExtent ofGame(MapFrame frame, double minX, double minY, double maxX, double maxY) {
        return new MapExtent(frame.east(minX), frame.east(maxX), frame.north(maxY), frame.north(minY));
    }

    /**
     * Whether a cell still touches the galaxy. The cell's SPAN is tested, not
     * its centre: the outermost star sits at a fractional position that rounds
     * into the boundary cell, and a centre test would refuse the very cell that
     * holds it (port of ES2 InspectGrid.InBounds).
     */
    public boolean touches(int centreEast, int centreNorth, int size) {
        return Grid.high(centreEast, size) > lowEast
                && Grid.low(centreEast, size) <= highEast
                && Grid.high(centreNorth, size) > lowNorth
                && Grid.low(centreNorth, size) <= highNorth;
    }
}
