package rotpa.core.map;

import rotpa.core.loc.Loc;

/** The four arrow directions, in map coordinates (north = +north). */
public enum Heading {
    NORTH(0, 1, "map.dir.north"),
    EAST(1, 0, "map.dir.east"),
    SOUTH(0, -1, "map.dir.south"),
    WEST(-1, 0, "map.dir.west");

    /** The unit step east (-1, 0, +1). */
    public final int dx;
    /** The unit step north (-1, 0, +1). */
    public final int dy;
    private final String wordKey;

    Heading(int dx, int dy, String wordKey) {
        this.dx = dx;
        this.dy = dy;
        this.wordKey = wordKey;
    }

    public Heading opposite() {
        switch (this) {
            case NORTH:
                return SOUTH;
            case SOUTH:
                return NORTH;
            case EAST:
                return WEST;
            default:
                return EAST;
        }
    }

    /** Whether the other heading is at right angles to this one. */
    public boolean isPerpendicular(Heading other) {
        return other != this && other != opposite();
    }

    /** The compass word, e.g. "north". */
    public String word() {
        return Loc.get(Compass.TABLE, wordKey);
    }

    /** Progress along this heading of an offset (east, north). */
    public double along(double east, double north) {
        return east * dx + north * dy;
    }

    /** Sideways offset, positive clockwise of this heading (east of north, south of east). */
    public double across(double east, double north) {
        return east * dy - north * dx;
    }
}
