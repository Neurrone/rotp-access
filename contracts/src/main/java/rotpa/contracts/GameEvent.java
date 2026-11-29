package rotpa.contracts;

/**
 * One call of a hooked game method, as its advice queued it: the method,
 * fully qualified ("rotp.model.game.GameSession.loadSession"), whether it was
 * the entry or the exit, its arguments and (on exit) its return value. Hooks
 * run on whatever thread the game calls from (often the NextTurnProcess
 * thread), so they only queue; the module drains the queue on the EDT.
 */
public final class GameEvent {
    public final String method;
    public final boolean exit;
    public final Object[] args;
    public final Object result;
    public final String thread;

    public GameEvent(String method, boolean exit, Object[] args, Object result, String thread) {
        this.method = method;
        this.exit = exit;
        this.args = args;
        this.result = result;
        this.thread = thread;
    }

    public Object arg(int i) {
        return args != null && i < args.length ? args[i] : null;
    }

    @Override
    public String toString() {
        return method + (exit ? " exit" : " enter") + " on " + thread;
    }
}
