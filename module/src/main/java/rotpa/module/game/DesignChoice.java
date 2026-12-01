package rotpa.module.game;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.ships.Design;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;

/**
 * The ship design a shipyard builds, as a dropdown (owner ruling 2026-12-01):
 * the game steps it with its arrows, but it is a choice among named designs,
 * not a value on a scale. The list is the game's own cycle (the next design
 * from each, as its right arrow goes), so it holds exactly what the arrows
 * reach; choosing one steps the game's arrow until that design is current
 * (CycleChoice). Used by the main map's colony panel, the Colonies screen and
 * the Fleets screen.
 */
public final class DesignChoice {
    private DesignChoice() {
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
        build(b, id, value, hotspot, onFocus, src, null);
    }

    /**
     * As above; said: what is said once a design is chosen (null: the value),
     * such as "Destroyer, on 3 colonies" when the control sets several
     * shipyards at once (owner ruling 2026-12-01, as the flag dropdown does).
     */
    public static void build(GraphBuilder b, ControlId id, Supplier<String> value, Object hotspot,
            Runnable onFocus, final Source src, Supplier<String> said) {
        CycleChoice.build(b, id, () -> Loc.get("ui", "panel.design.label"), value, hotspot, onFocus,
                new CycleChoice.Source<Design>() {
                    @Override
                    public List<Design> choices() {
                        return cycle(src);
                    }

                    @Override
                    public Design current() {
                        return src.current();
                    }

                    @Override
                    public boolean step() {
                        return src.step();
                    }

                    @Override
                    public String name(Design d) {
                        return src.name(d);
                    }
                }, null, said);
    }

    // Every design the arrows reach, in their order, from the first.
    private static List<Design> cycle(Source src) {
        List<Design> all = new ArrayList<Design>();
        Design d = src.next(null);
        while (d != null && !all.contains(d) && all.size() < 20) {
            all.add(d);
            d = src.next(d);
        }
        return all;
    }
}
