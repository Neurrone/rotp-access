package rotpa.module.extras;

import java.util.function.BooleanSupplier;

import javax.swing.Timer;

import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;

/**
 * Runs an action once the game is ready for it (a button it draws only after
 * its next paint): checked every 100 ms on the EDT, up to a number of tries;
 * if the game never gets there, the attempt is logged and the player told.
 */
final class Later {
    private Later() {
    }

    static void when(BooleanSupplier ready, int tries, Runnable action) {
        if (ready.getAsBoolean()) {
            action.run();
            return;
        }
        final int[] left = {tries};
        final Timer timer = new Timer(100, null);
        timer.addActionListener(e -> {
            try {
                if (ready.getAsBoolean()) {
                    timer.stop();
                    action.run();
                } else if (--left[0] <= 0) {
                    timer.stop();
                    ModLog.error("gave up waiting for the game to draw a control", null);
                    Speech.say(Loc.get("ui", "state.unavailable"));
                }
            } catch (RuntimeException ex) {
                timer.stop();
                ModLog.error("delayed action failed", ex);
            }
        });
        timer.start();
    }
}
