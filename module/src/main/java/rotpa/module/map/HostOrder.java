package rotpa.module.map;

import rotp.model.galaxy.StarSystem;

/**
 * An order a host screen's map waits on a destination star for (the Fleets
 * screen's rally, deploy and transport panes): targeting mode on that map,
 * with the order's rules from the host. Everything is read live from the
 * game on each call; the commit goes through the game's own click.
 */
public interface HostOrder {
    /** The order still waits for a destination (its pane is open, the host's map shows). */
    boolean present();

    /** The map's label while targeting: "Select rally destination for 4 colonies". */
    String instruction();

    /** Whether the game would accept the star as the destination now (its own check). */
    boolean valid(StarSystem sys);

    /** The travel turns to a valid star ("3 turns", "2 to 5 turns"), or null where there are none. */
    String turnsText(StarSystem sys);

    /** The scanner's sort key for a valid star (travel turns), NaN for none. */
    double sortKey(StarSystem sys);

    /** Whether a game point is in the order's range, for the range words; null where it has none. */
    Boolean inRange(float x, float y);

    /** Space: what sending the order there would do, or why the game refuses it (after the star's name). */
    String preview(StarSystem sys);

    /** Enter on a valid star: the game's click; the read-back, "" for none, null when the game refused. */
    String commit(StarSystem sys);

    /** After a commit the game took: where focus goes (the pane's confirm button). */
    void after();

    /** Where the drawn route starts (game x, y) when the order has a single origin, else null. */
    default float[] routeOrigin() {
        return null;
    }

    /** Drops the game's route preview (its hover) whether the map shows or not. */
    void endPreview();
}
