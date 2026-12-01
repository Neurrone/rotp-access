package rotpa.module.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.ships.Design;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.contracts.ModLog;
import rotpa.module.Speech;

/**
 * The ship design a shipyard builds, as a dropdown (owner ruling 2026-12-01):
 * the game steps it with its arrows, but it is a choice among named designs,
 * not a value on a scale. The list is the game's own cycle (the next design
 * from each, as its right arrow goes), so it holds exactly what the arrows
 * reach; choosing one steps the game's arrow until that design is current.
 * Used by the main map's colony panel, the Colonies screen and the Fleets
 * screen.
 */
public final class DesignChoice {
    private static GraphNavigator nav;
    private static final Map<ControlId, Dropdown> DROPDOWNS = new HashMap<ControlId, Dropdown>();

    private DesignChoice() {
    }

    public static void install(GraphNavigator navigator) {
        nav = navigator;
        DROPDOWNS.clear();
    }

    /** Escape on a screen: closes an open design list unchanged (true), else false. */
    public static boolean cancel() {
        for (Dropdown d : DROPDOWNS.values()) {
            if (d.cancel()) {
                return true;
            }
        }
        return false;
    }

    /** What a shipyard's design control reads and does. */
    public interface Source {
        /** The design being built, or null when the shipyards differ ("Multiple"). */
        Design current();

        /** The design the game's right arrow goes to from d (d null: the first). */
        Design next(Design d);

        /** One press of the game's right arrow. False when the game refused (said already). */
        boolean step();

        /** A design's name as the panel shows it. */
        String name(Design d);
    }

    /**
     * id: the control's identity; value: the closed control's value (the
     * design, and what the panel adds to it); hotspot: the picker as drawn.
     */
    public static void build(GraphBuilder b, ControlId id, Supplier<String> value, Object hotspot,
            Runnable onFocus, final Source src) {
        Dropdown dd = DROPDOWNS.get(id);
        if (dd == null) {
            dd = new Dropdown(nav, id);
            DROPDOWNS.put(id, dd);
        }
        List<Dropdown.Option> options = new ArrayList<Dropdown.Option>();
        for (final Design d : cycle(src)) {
            options.add(new Dropdown.Option(ControlId.structural(CompositeKey.of(id, "design", d.id(), d.name())),
                    () -> src.name(d), () -> src.current() == d,
                    (button, mods) -> {
                        if (button == 1) {
                            choose(src, d);
                        }
                    }, null, hotspot));
        }
        dd.build(b, () -> Loc.get("ui", "panel.design.label"), value, hotspot, onFocus, null, null, options);
    }

    // Every design the arrows reach, in their order, from the first.
    private static List<Design> cycle(Source src) {
        List<Design> all = new ArrayList<Design>();
        Design first = src.next(null);
        Design d = first;
        while (d != null && !all.contains(d) && all.size() < 20) {
            all.add(d);
            d = src.next(d);
        }
        return all;
    }

    private static void choose(Source src, Design target) {
        if (src.current() == target) {
            return;
        }
        for (int i = 0; i < 20 && src.current() != target; i++) {
            if (!src.step()) {
                return;
            }
        }
        if (src.current() != target) {
            ModLog.error("design choice: the game's arrow never reached " + target.name(), null);
            Speech.say(Loc.get("ui", "state.unavailable"));
        }
    }
}
