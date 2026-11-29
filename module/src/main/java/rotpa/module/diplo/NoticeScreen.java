package rotpa.module.diplo;

import java.util.function.BooleanSupplier;

import rotp.ui.BasePanel;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.screens.GameScreen;

/**
 * A game panel that the game opens to tell the player something (a message,
 * a report, a vote) and usually waits on. What it says is spoken as a notice
 * (and kept in the log) once per thing shown: {@link #subject()} names that
 * thing, and a different one, or the panel shown again after it closed, is a
 * new notice and a new screen (focus lands fresh).
 *
 * <p>A choice the game refuses for a moment (its talking animation, a fade)
 * is retried every frame for a short while through {@link #attempt}, and
 * said to have failed if the game never takes it: a press is never lost
 * silently.</p>
 */
abstract class NoticeScreen extends GameScreen {
    private static final long RETRY_MS = 3000;

    private Object announced; // the subject last announced; null once the screen closed
    private Object token = new Object();
    private BooleanSupplier pending;
    private long pendingUntil;

    protected NoticeScreen(Class<? extends BasePanel> panelType) {
        super(panelType);
    }

    /** Whether the panel is showing something to answer or read (not already answered). */
    protected abstract boolean showing();

    /** The thing shown now, compared by identity; a different one is a new notice. */
    protected abstract Object subject();

    /** The notice for the current subject: what the game shows, in its words. */
    protected abstract String noticeText();

    @Override
    public final boolean isActive() {
        boolean active = Game.inGame() && panelUncovered() && showing();
        if (!active) {
            announced = null;
            pending = null;
        }
        return active;
    }

    @Override
    public final Object occasion() {
        Object s = subject();
        if (s != announced) {
            announced = s;
            token = new Object();
            pending = null;
            try {
                Game.notice(noticeText());
            } catch (RuntimeException e) {
                ModLog.error("notice for " + key() + " failed", e);
            }
        }
        runPending();
        return token;
    }

    /**
     * Runs the game's handler now; if it did not take (the game was still
     * animating), tries again each frame for a few seconds, then says so.
     */
    protected void attempt(BooleanSupplier tryOnce) {
        if (tryOnce.getAsBoolean()) {
            pending = null;
            return;
        }
        pending = tryOnce;
        pendingUntil = System.currentTimeMillis() + RETRY_MS;
    }

    private void runPending() {
        BooleanSupplier p = pending;
        if (p == null) {
            return;
        }
        boolean done;
        try {
            done = p.getAsBoolean();
        } catch (RuntimeException e) {
            ModLog.error("retried choice on " + key() + " failed", e);
            done = true;
        }
        if (done) {
            pending = null;
        } else if (System.currentTimeMillis() > pendingUntil) {
            pending = null;
            ModLog.info(key() + ": the game did not take the choice within " + RETRY_MS + " ms");
            Speech.say(Loc.get("ui", "diplo.not_taken"));
        }
    }
}
