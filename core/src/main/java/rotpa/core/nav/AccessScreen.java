package rotpa.core.nav;

import java.util.Collections;
import java.util.List;

import rotpa.core.graph.GraphBuilder;

/**
 * One accessibility screen: a poll-activated, immediate-mode graph
 * declaration. {@link #isActive()} is polled every frame against live game
 * state; {@link #build} is called on every render and must declare controls
 * fresh from live game state each call (no retained tree, no rebuild
 * bookkeeping) — focus persists by ControlId identity.
 */
public abstract class AccessScreen {
    /** Stable identity for stack diffing and logs. */
    public abstract String key();

    /** Polled every frame. Exceptions are treated as inactive (and logged). */
    public abstract boolean isActive();

    /** Declare the screen's graph. Immediate mode: fresh per render. */
    public abstract void build(GraphBuilder b);

    /**
     * What the screen is reading right now, when one screen reads a series of
     * things (a decision phase followed by another). Compared by identity
     * every frame: a different one is a new screen to the player, so the
     * screen reopens (its name spoken, focus landing fresh). Null = one
     * occasion for as long as the screen is active.
     */
    public Object occasion() {
        return null;
    }

    /** Spoken when the screen gains the navigator. Null = silent. */
    public String screenName() {
        return null;
    }

    /**
     * Keep this screen's cursor state while it is inactive, so it comes back
     * where the player left it: covered by something (a dialog over its
     * panel), not closed; the galaxy map also while a screen opened from it
     * is up. Asked when the screen goes inactive and every tick after; once
     * false, the state goes and the screen starts fresh next time. Default
     * false.
     */
    public boolean keepsStateWhileInactive() {
        return false;
    }

    /** Stack order among simultaneously-active screens; highest wins. */
    public int layer() {
        return 0;
    }

    public boolean allowsTypeahead() {
        return true;
    }

    /** The stop initial focus should land in, or null for the start node. */
    public Object initialFocusStop() {
        return null;
    }

    /**
     * The keys that act here right now beyond the navigator's own (the game's
     * hotkeys for the current state), read fresh from live game state each
     * call. The key help lists them first.
     */
    public List<KeyOffer> keys() {
        return Collections.emptyList();
    }

    /**
     * Escape with no search to cancel. True = the screen took it; false lets
     * it fall through to the game.
     */
    public boolean onCancel() {
        return false;
    }

    /**
     * While attached, keys the navigator leaves unconsumed stay with the mod
     * instead of falling through to the game (an overlay of the mod's own,
     * with the game's screen still live underneath).
     */
    public boolean exclusive() {
        return false;
    }

    /**
     * The navigator's keys (arrows, Tab, Home/End, but never Escape) stay
     * with the mod even where they have nowhere to go: a list's edge does not
     * hand the arrow to a game that binds it to something else (the design
     * screen's Up/Down fall through into its O key). The game's other
     * hotkeys still reach it. (The Races screen's Up/Down would change the
     * selected empire unseen.)
     */
    public boolean holdsNavKeys() {
        return false;
    }
}
