package rotpa.contracts;

import java.awt.Graphics;
import java.awt.event.KeyEvent;

/**
 * The reloadable module's contract. Implemented by exactly one class in the
 * module jar, found by its fixed name {@code rotpa.module.RotpaModule}. Loaded
 * into a fresh child classloader per reload; must hold no native handles and
 * install nothing permanent, or it cannot be torn down.
 */
public interface ModModule {
    /** Called once after construction, on the EDT. */
    void load(HostServices host);

    /** Called every pump frame (about 30 ms), on the EDT. */
    void tick();

    /** Called on the old module during a reload, after the new one is live. */
    void dispose();

    /** Every key event before the game sees it, on the EDT. True = consumed. */
    default boolean keyEvent(KeyEvent e) {
        return false;
    }

    /** Draw over a hooked game paint method (where names it), on the EDT. */
    default void paint(String where, Object component, Graphics g) {
    }

    /**
     * A hooked game call the module must see as it happens, not after the
     * fact (the SYNC hooks): on whatever thread the game calls from, so an
     * implementation that reads game state returns at once off the EDT.
     */
    default void gameCall(String method, Object self, Object[] args) {
    }

    /**
     * A hooked game method returned (the SYNC_EXIT hooks), on the game's own
     * thread: result is what it returned, which the module may add to.
     */
    default void gameResult(String method, Object[] args, Object result) {
    }

    /**
     * Dev-driver seam: the host's dev server forwards commands it cannot serve
     * itself (e.g. "gui"). Only JDK types cross this boundary. Returns null
     * for "not handled".
     */
    default String devCommand(String command, String arg) {
        return null;
    }
}
