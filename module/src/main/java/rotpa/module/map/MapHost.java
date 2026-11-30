package rotpa.module.map;

import rotp.model.Sprite;
import rotp.model.galaxy.IMappedObject;
import rotp.ui.main.GalaxyMapPanel;

/**
 * Another screen's galaxy map the map cursor drives (plan.md section 4: the
 * same map component reused by the Fleets and Systems screens with
 * screen-specific glance parts). While a host's map shows, the cursor, sweep,
 * scanner, surveyor, bookmarks and jumps work over that map; what Enter, Tab
 * and the hover do, what counts as the selection, and what the glance adds
 * are the host's.
 */
public interface MapHost {
    /** The host's map is the one showing (its panel is the game's, uncovered). */
    boolean shown();

    /** The cursor has the keys: the host's screen is on top and on its map, not in its panels. */
    boolean cursorActive();

    /** The host's map panel. */
    GalaxyMapPanel mapPanel();

    /** Where the map stops being visible on the right (the host's side panels), in the panel's x. */
    int visibleRight();

    /** The game's hover, as a mouse resting on lead would set it (null clears it). */
    void hover(Sprite lead);

    /**
     * Why the game would not take this thing on a click here, or null when it
     * would. Enter on a cell offers only what the game takes: one such thing
     * is selected at once, two or more open the picker, none says why
     * (owner, 2026-11-30).
     */
    default String refusal(Sprite s) {
        return null;
    }

    /** Enter on a thing of the cell (the picker's choice when there are several); the host speaks the result. */
    void select(Sprite s);

    /** Tab on the cursor: into the host's panels. */
    void examine();

    /** What the host's map has selected, for / and Ctrl+/, or null. */
    IMappedObject selection();

    /** What this host's map adds to the glance of a thing (a system's tab label), or null. */
    String extra(Object ref);

    /**
     * The scanner category this host's map puts first (the Systems screen's
     * current tab and its highlighted stars), or null for none.
     */
    default rotpa.core.map.ScannerCategory scannerCategory() {
        return null;
    }

    /** Extra subcategories of the scanner's Systems category on this host's map (the Fleets screen's rally points). */
    default java.util.List<rotpa.core.map.ScannerCategory.Sub> systemSubcategories() {
        return java.util.Collections.emptyList();
    }

    /** What / says when the host's map has several things selected, or null for the usual readout. */
    default String selectionSummary() {
        return null;
    }

    /** Everything the host's map has selected, in its order (Ctrl+/ steps through them), or null. */
    default java.util.List<? extends IMappedObject> selectionList() {
        return null;
    }
}
