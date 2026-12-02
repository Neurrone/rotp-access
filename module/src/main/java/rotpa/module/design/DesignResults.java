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
    private static java.util.function.BooleanSupplier pendingKept;

    /**
     * The result to read back when the design screen is live again (replaces
     * any earlier one): spoken only, an edit of the design (owner, 2026-12-03:
     * the log is not for the design screen's readbacks).
     */
    static void expect(Supplier<String> outcome) {
        expect(outcome, () -> false);
    }

    /** The same, kept in the log when kept says so after the dialog (a design deployed or scrapped). */
    static void expect(Supplier<String> outcome, java.util.function.BooleanSupplier kept) {
        pending = outcome;
        pendingKept = kept;
    }

    static void clear() {
        pending = null;
        pendingKept = null;
    }

    /** The design screen is live again: say what the dialog did. */
    static void settle() {
        Supplier<String> p = pending;
        if (p == null) {
            return;
        }
        java.util.function.BooleanSupplier kept = pendingKept;
        pending = null;
        pendingKept = null;
        String said = p.get();
        if (said != null && !said.isEmpty()) {
            if (kept != null && kept.getAsBoolean()) {
                Narrate.say(Events.RESULT, said);
            } else {
                Narrate.announce(Events.RESULT, said);
            }
        }
    }
}
