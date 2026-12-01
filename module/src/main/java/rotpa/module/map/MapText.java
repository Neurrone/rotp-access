package rotpa.module.map;

import java.util.List;

import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;

/**
 * The map's descriptions of game objects, for the other screens that show
 * the same things (the Systems screen's side panel, the Fleets screen's
 * lists): the same words the glance uses, read from the game when called.
 */
public final class MapText {
    private MapText() {
    }

    /** A system named as its cell names it, with its coordinates: "Thuban (-1, 2)". */
    public static String place(StarSystem sys) {
        return sys == null ? null : Glance.place(sys.id);
    }

    /** Why the game refuses transports to the star (its transport panel's error), or null. */
    public static String transportRefusal(StarSystem sys) {
        return Targeting.transportRefusal(sys);
    }

    /** A fleet's title as the map names it ("Mrrshan Fleet"). */
    public static String fleetName(ShipFleet fl) {
        return Glance.fleetTitle(fl);
    }

    /** The star as the side panel describes it, in one line. */
    public static String system(StarSystem sys) {
        return Glance.system(sys);
    }

    /** The name the map labels the star with (its colour when the player has no name for it). */
    public static String systemName(StarSystem sys) {
        return Glance.systemName(sys);
    }

    /** The system's flags by colour name. */
    public static List<String> flags(StarSystem sys) {
        return Glance.flags(sys);
    }

    /** The fleet as the fleet panel's header shows it. */
    public static String fleet(ShipFleet fl) {
        return Glance.fleet(fl);
    }

    /** The line a spending bar paints inside it (factories needed, population growth), or null. */
    public static String spendingSubLine(rotp.model.colony.Colony c, int cat) {
        return Examine.subLine(c, cat);
    }

    /** The planet size line the system panels draw ("Size 90+"), or null for asteroids. */
    public static String planetSize(StarSystem sys) {
        return Glance.planetSize(sys);
    }

    /** The governor's subsidy coin's meaning, in the game's legend words. */
    public static String subsidy(rotp.model.colony.Colony c) {
        return Examine.subsidy(c);
    }

    /** "Alkari Fleet", or "Unknown Fleet" before contact. */
    public static String fleetTitle(ShipFleet fl) {
        return Glance.fleetTitle(fl);
    }

    /** The Alt+wheel step on the limit box (PlanetsUI / EmpireSystemPanel): 5, Shift 20. */
    public static int takeStep(boolean large) {
        return large ? 20 : 5;
    }

    /**
     * Where one step of the "Take" share goes: the game's step, stopped at
     * the share's ends (10% and 100%, Colony.incrShipBuildSparePct) where
     * the game would come round to the other end.
     */
    public static int takeTarget(int take, int sign, boolean large) {
        return Math.max(10, Math.min(100, take + sign * takeStep(large)));
    }
}
