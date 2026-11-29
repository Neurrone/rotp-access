package rotpa.module.game;

import java.util.List;

import rotpa.core.graph.ControlType;

/**
 * A parameter of the mod's own settings page (a game {@code IParam} the mod
 * defines) that is not one of the game's types: it says what control it is
 * and what its clicks do, as {@link ParamNodes} says for the game's types.
 */
public interface ModParam {
    ControlType controlType();

    /** The usage hints: what its other clicks do. */
    List<String> usageHints();

    /** Its name, as the page paints it (a name may hold a colon of its own). */
    String modLabel();

    /** Its value, as the page paints it ("" for none). */
    String modValue();
}
