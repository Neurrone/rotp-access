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

    /** "Alkari Fleet", or "Unknown Fleet" before contact. */
    public static String fleetTitle(ShipFleet fl) {
        return Glance.fleetTitle(fl);
    }
}
