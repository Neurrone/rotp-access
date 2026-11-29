package rotpa.core.map;

/**
 * The mod's map coordinates: light-years measured from the player's original
 * homeworld, x growing EAST and y growing NORTH.
 *
 * <p>ROTP's own coordinates grow downward (y is screen-down), so north is
 * -gameY. The origin is given in game coordinates; it is the homeworld's
 * position, which never moves even if the homeworld is lost.</p>
 */
public record MapFrame(double originX, double originY) {

    /** Light-years east of the origin for a game x. */
    public double east(double gameX) {
        return gameX - originX;
    }

    /** Light-years north of the origin for a game y (game y grows downward). */
    public double north(double gameY) {
        return originY - gameY;
    }

    /** The game x of a point this many light-years east of the origin. */
    public double gameX(double east) {
        return originX + east;
    }

    /** The game y of a point this many light-years north of the origin. */
    public double gameY(double north) {
        return originY - north;
    }
}
