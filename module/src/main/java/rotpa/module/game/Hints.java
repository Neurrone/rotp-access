package rotpa.module.game;

import java.util.ArrayList;
import java.util.List;

import rotpa.core.loc.Loc;

/**
 * Usage hints: what a control's other clicks do ("Ctrl+Enter: Replay last
 * turn"), spoken as the last part of its readout (kind {@link #KIND}, which
 * the settings can switch off) and kept in its control buffer. A hint comes
 * from what the control's game handler actually does, in the game's own words
 * where the game has them, never guessed from appearance.
 */
public final class Hints {
    private Hints() {
    }

    /** The announcement-part kind of a usage hint. */
    public static final String KIND = "hint";

    private final List<String> lines = new ArrayList<String>();

    public static Hints of() {
        return new Hints();
    }

    /** chordKey: the key's Loc name ("hint.ctrl_enter"); action: what it does, in the game's words. */
    public Hints add(String chordKey, String action) {
        if (action != null && !action.isEmpty()) {
            lines.add(Loc.get("ui", "hint.line", "key", Loc.get("ui", chordKey), "action", action));
        }
        return this;
    }

    public List<String> lines() {
        return lines;
    }
}
