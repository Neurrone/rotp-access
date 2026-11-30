package rotpa.core.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import rotpa.core.loc.Loc;

/**
 * The directional sweep behind Shift+arrows (owner's word: "sweep"), as a
 * state machine whose presses return what happened for the module to speak.
 *
 * <p>The FAN is the 90-degree quadrant centred on the heading, apexed at the
 * anchor cell's centre; its two diagonal edges are inside it, so a thing
 * exactly on a diagonal is reachable from both neighbouring headings. Things
 * held by the anchor cell itself (at the current cell size) are left out:
 * the player hears them already. The fan's things are grouped into STOPS,
 * one per unit cell, since the cursor lands on a cell and its glance names
 * everything there. Stops rank by the distance of their nearest thing from
 * the apex, then by its angle off the heading (smaller first, clockwise side
 * first), then by index order.</p>
 *
 * <ul>
 * <li>First press: the fan from the cursor; jump to its first stop
 * ({@link Outcome#STARTED}).</li>
 * <li>Same heading again: the next stop of the same fan, re-ranked from the
 * same anchor against the current index ({@link Outcome#STEPPED}). At the last
 * stop (a sweep of one included) the cursor stays and the sweep stays active
 * ({@link Outcome#AT_LAST}, spoken as a step: "7 of 7"; owner ruling
 * 2026-11-29: an unlimited fan's last stop is already the farthest, so a new
 * fan from it would find nothing).</li>
 * <li>Opposite heading: back one stop; from the first stop, back to the
 * anchor, which ends the sweep ({@link Outcome#RETURNED}; owner,
 * 2026-11-30).</li>
 * <li>Perpendicular heading while on the sweep's stop: the sweep ends and the
 * cursor stays ({@link Outcome#CANCELLED}; owner, 2026-11-30).</li>
 * <li>A press while the cursor is not on the sweep's stop: the old sweep ends
 * ({@link Result#endedPrevious}) and a new one starts from the cursor.</li>
 * <li>An empty fan: no move, no new sweep, an active sweep is kept
 * ({@link Outcome#NOTHING}).</li>
 * </ul>
 *
 * <p>Plain arrows, Enter and scanner jumps end the sweep through
 * {@link #end()}.</p>
 */
public final class Sweep {

    public enum Outcome {
        /** A new sweep started and the cursor moved to its first stop. */
        STARTED,
        /** The cursor moved one stop along the active sweep. */
        STEPPED,
        /** Forward pressed at the last stop: the cursor did not move, the sweep stays. */
        AT_LAST,
        /** Back pressed at the first stop: the sweep ended; the cursor goes back to the anchor. */
        RETURNED,
        /** A perpendicular heading during a sweep: the sweep ended; the cursor did not move. */
        CANCELLED,
        /** The fan is empty: the cursor did not move. */
        NOTHING,
    }

    /**
     * One place the sweep lands: a unit cell, its nearest fan thing
     * ({@code lead}) and that thing's distance from the apex.
     */
    public record Stop(int cellEast, int cellNorth, MapEntity lead, double distance) {
    }

    /**
     * What a press did. {@code stop} is where the cursor now is (null for
     * NOTHING, RETURNED and CANCELLED); {@code index} is 0-based within
     * {@code count} stops. RETURNED and CANCELLED carry no stop (the
     * anchor is in {@code anchorEast}/{@code anchorNorth}). {@code endedPrevious} is true when an active sweep
     * ended because this press started another.
     */
    public record Result(Outcome outcome, Heading heading, boolean endedPrevious, Stop stop, int index, int count,
            int anchorEast, int anchorNorth) {

        public boolean moved() {
            return outcome == Outcome.STARTED || outcome == Outcome.STEPPED;
        }
    }

    private boolean active;
    private Heading heading;
    private int anchorEast;
    private int anchorNorth;
    private int index;
    private Stop current;

    public boolean active() {
        return active;
    }

    /** The active sweep's heading, or null. */
    public Heading heading() {
        return active ? heading : null;
    }

    public int anchorEast() {
        return anchorEast;
    }

    public int anchorNorth() {
        return anchorNorth;
    }

    /** The active sweep's stop the cursor was last put on, or null. */
    public Stop current() {
        return active ? current : null;
    }

    /** Ends the active sweep; true when there was one (the module says "Sweep ended"). */
    public boolean end() {
        boolean was = active;
        active = false;
        heading = null;
        current = null;
        index = 0;
        return was;
    }

    /** A press counting every indexed entity. */
    public Result press(Heading h, int cursorEast, int cursorNorth, int size, MapIndex map) {
        return press(h, cursorEast, cursorNorth, size, map, null);
    }

    /**
     * A Shift+arrow press with the cursor at this cell; {@code include}
     * (null for all) picks the entities that count as objects.
     */
    public Result press(Heading h, int cursorEast, int cursorNorth, int size, MapIndex map,
            Predicate<MapEntity> include) {
        boolean onStop = active && current != null
                && current.cellEast() == cursorEast && current.cellNorth() == cursorNorth;
        if (onStop && h == heading) {
            List<Stop> stops = fan(h, anchorEast, anchorNorth, size, map, include);
            int next = reseat(stops) + 1;
            if (next < stops.size()) {
                return land(Outcome.STEPPED, false, stops, next);
            }
            return new Result(Outcome.AT_LAST, heading, false, current, Math.max(0, stops.size() - 1),
                    Math.max(stops.size(), 1), anchorEast, anchorNorth);
        }
        if (onStop && h == heading.opposite()) {
            List<Stop> stops = fan(heading, anchorEast, anchorNorth, size, map, include);
            int at = reseat(stops);
            boolean found = at >= 0 && at < stops.size() && sameCell(stops.get(at), current);
            int back = found ? at - 1 : at;
            if (back < 0 || stops.isEmpty()) {
                Result r = new Result(Outcome.RETURNED, heading, true, null, 0, stops.size(), anchorEast,
                        anchorNorth);
                end();
                return r;
            }
            return land(Outcome.STEPPED, false, stops, Math.min(back, stops.size() - 1));
        }
        if (onStop) {
            // Perpendicular: the sweep ends where it is.
            Result r = new Result(Outcome.CANCELLED, heading, true, null, index, 0, anchorEast, anchorNorth);
            end();
            return r;
        }
        return start(Outcome.STARTED, active, h, cursorEast, cursorNorth, size, map, include);
    }

    private Result start(Outcome outcome, boolean ending, Heading h, int fromEast, int fromNorth, int size,
            MapIndex map, Predicate<MapEntity> include) {
        List<Stop> stops = fan(h, fromEast, fromNorth, size, map, include);
        if (stops.isEmpty()) {
            return new Result(Outcome.NOTHING, h, false, null, 0, 0, fromEast, fromNorth);
        }
        active = true;
        heading = h;
        anchorEast = fromEast;
        anchorNorth = fromNorth;
        return land(outcome, ending, stops, 0);
    }

    private Result land(Outcome outcome, boolean ending, List<Stop> stops, int at) {
        index = at;
        current = stops.get(at);
        return new Result(outcome, heading, ending, current, at, stops.size(), anchorEast, anchorNorth);
    }

    /**
     * Where the current stop is in a re-ranked list: its index when its cell
     * is still a stop; otherwise one before the first stop ranked farther than
     * it was, so a forward step lands on that stop.
     */
    private int reseat(List<Stop> stops) {
        for (int i = 0; i < stops.size(); i++) {
            if (sameCell(stops.get(i), current)) {
                return i;
            }
        }
        int nearer = 0;
        while (nearer < stops.size() && stops.get(nearer).distance() <= current.distance()) {
            nearer++;
        }
        return nearer - 1;
    }

    private static boolean sameCell(Stop a, Stop b) {
        return a.cellEast() == b.cellEast() && a.cellNorth() == b.cellNorth();
    }

    /**
     * The fan's stops from a cell, ranked: distance of each stop's nearest
     * thing from the cell centre, then angle off the heading (smaller first,
     * clockwise side first), then index order.
     */
    public static List<Stop> fan(Heading h, int fromEast, int fromNorth, int size, MapIndex map,
            Predicate<MapEntity> include) {
        if (map == null || map.size() == 0) {
            return Collections.emptyList();
        }
        Map<Long, Candidate> best = new HashMap<Long, Candidate>();
        for (int i = 0; i < map.size(); i++) {
            double e = map.east(i);
            double n = map.north(i);
            if (Grid.holds(fromEast, fromNorth, size, e, n)) {
                continue;
            }
            double dE = e - fromEast;
            double dN = n - fromNorth;
            double along = h.along(dE, dN);
            double across = h.across(dE, dN);
            // Half-open (owner ruling 2026-11-29): the counter-clockwise
            // diagonal is in the fan, the clockwise one is the next fan's,
            // so the four fans never overlap (north: from northwest, up to
            // but not including northeast).
            if (along <= 0 || across < -along || across >= along) {
                continue;
            }
            if (include != null && !include.test(map.get(i))) {
                continue;
            }
            Candidate c = new Candidate(i, Math.hypot(dE, dN), Math.atan2(across, along),
                    Grid.unitCentre(e), Grid.unitCentre(n));
            long cell = ((long) c.cellE << 32) | (c.cellN & 0xffffffffL);
            Candidate held = best.get(cell);
            if (held == null || c.compareTo(held) < 0) {
                best.put(cell, c);
            }
        }
        List<Candidate> ranked = new ArrayList<Candidate>(best.values());
        Collections.sort(ranked);
        List<Stop> stops = new ArrayList<Stop>(ranked.size());
        for (Candidate c : ranked) {
            stops.add(new Stop(c.cellE, c.cellN, map.get(c.index), c.distance));
        }
        return stops;
    }

    private static final class Candidate implements Comparable<Candidate> {
        final int index;
        final double distance;
        final double angle;
        final int cellE;
        final int cellN;

        Candidate(int index, double distance, double angle, int cellE, int cellN) {
            this.index = index;
            this.distance = distance;
            this.angle = angle;
            this.cellE = cellE;
            this.cellN = cellN;
        }

        @Override
        public int compareTo(Candidate o) {
            int c = Double.compare(distance, o.distance);
            if (c != 0) {
                return c;
            }
            c = Double.compare(Math.abs(angle), Math.abs(o.angle));
            if (c != 0) {
                return c;
            }
            // Clockwise side (positive across) first.
            c = Double.compare(o.angle, angle);
            if (c != 0) {
                return c;
            }
            return Integer.compare(index, o.index);
        }
    }

    // ---- Wording (owner ruling 2026-11-29) ----

    /** The fan's span: north is "northwest up to northeast", east "northeast up to southeast", and so on (the second diagonal is the next fan's). */
    public static String spanText(Heading h) {
        String from;
        String to;
        switch (h) {
            case NORTH:
                from = "map.dir.northwest";
                to = "map.dir.northeast";
                break;
            case EAST:
                from = "map.dir.northeast";
                to = "map.dir.southeast";
                break;
            case SOUTH:
                from = "map.dir.southeast";
                to = "map.dir.southwest";
                break;
            default:
                from = "map.dir.southwest";
                to = "map.dir.northwest";
                break;
        }
        return Loc.get(Compass.TABLE, "map.sweep.span", "from", Loc.get(Compass.TABLE, from),
                "to", Loc.get(Compass.TABLE, to));
    }

    /** "1 entity" / "7 entities". */
    public static String entitiesText(int count) {
        return Loc.plural(Compass.TABLE, "map.sweep.entities", count);
    }

    /**
     * The start announcement: "Entities northwest to northeast of Sol, 7
     * entities". {@code from} is the start point: the start cell's named
     * system, else its coordinates.
     */
    public static String startText(Result r, String from) {
        return Loc.get(Compass.TABLE, "map.sweep.start", "span", spanText(r.heading()), "from", from,
                "entities", entitiesText(r.count()));
    }

    /** Position within the sweep: "2 of 7" (the shared "position" key); also at the last stop. */
    public static String stepText(Result r) {
        return Loc.get(Compass.TABLE, "position", "index", r.index() + 1, "count", r.count());
    }

    /** "Sweep ended". */
    public static String endedText() {
        return Loc.get(Compass.TABLE, "map.sweep.ended");
    }

    /** An empty fan: "0 entities northwest to northeast of Sol". */
    public static String nothingText(Heading h, String from) {
        return Loc.get(Compass.TABLE, "map.sweep.nothing", "span", spanText(h), "from", from);
    }
}
