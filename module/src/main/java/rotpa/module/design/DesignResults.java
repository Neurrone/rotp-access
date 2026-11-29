package rotpa.module.design;

import java.util.function.Supplier;

import rotpa.module.Narrate;
import rotpa.module.settings.Events;

/**
 * What a design dialog did, read back once it closes: a component picker,
 * the deploy or rename dialog, the scrap dialog each leave the design screen
 * and come back to it. The dialog's screen (or the control that opened it)
 * leaves the question to ask of the game afterwards; when the design screen
 * is live again, the answer is spoken and logged as the action's result.
 * Holds no game state, only how to read it.
 */
final class DesignResults {
    private DesignResults() {
    }

    private static Supplier<String> pending;

    /** The result to read back when the design screen is live again (replaces any earlier one). */
    static void expect(Supplier<String> outcome) {
        pending = outcome;
    }

    static void clear() {
        pending = null;
    }

    /** The design screen is live again: say what the dialog did. */
    static void settle() {
        Supplier<String> p = pending;
        if (p == null) {
            return;
        }
        pending = null;
        String said = p.get();
        if (said != null && !said.isEmpty()) {
            Narrate.say(Events.RESULT, said);
        }
    }
}
