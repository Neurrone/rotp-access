package rotpa.module;

/**
 * The mod's switchable state that belongs to a player: whether accessibility
 * is on (Ctrl+Shift+M). Per-player state (event log, bookmarks, map cursor)
 * joins this as the screens that own it arrive, saved in the sidecar next to
 * each save. One player until hot seat is covered.
 */
final class ModState {
    private boolean enabled = true;

    boolean enabled() {
        return enabled;
    }

    void toggle() {
        enabled = !enabled;
    }
}
