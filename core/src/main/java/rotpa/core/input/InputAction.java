package rotpa.core.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import rotpa.contracts.ModLog;
import rotpa.core.nav.NavAction;

/**
 * One key of the mod's own: what it stands for, the chords bound to it, and
 * either the navigator action it sends or its own handler. The single source
 * for the input processor (chord to action), the key help (label and spoken
 * chord) and the dev driver. The game's hotkeys are not here: they are the
 * game's, reached by fall-through, and screens offer them to the key help
 * from live state ({@code AccessScreen.keys()}).
 */
public final class InputAction {
    public final String id;

    /** The action's label in the "ui" table: what the key does. */
    public final String labelKey;

    /** The navigator action this key sends, or null for a handler action. */
    public final NavAction nav;

    private final List<KeyChord> chords = new ArrayList<KeyChord>();
    private final List<KeyChord> aliases = new ArrayList<KeyChord>();
    private IntConsumer handler;
    private BooleanSupplier available;
    private IntSupplier digitCount;
    private boolean overOverlay;
    private boolean unlisted;
    private boolean yieldsToGame;
    private boolean fixed;
    // The chords as registered, kept once the player rebinds the action.
    private List<KeyChord> defaultChords;
    private List<KeyChord> defaultAliases;

    private InputAction(String id, String labelKey, NavAction nav) {
        this.id = id;
        this.labelKey = labelKey;
        this.nav = nav;
    }

    public static InputAction nav(NavAction nav, String labelKey) {
        return new InputAction("nav." + nav.name(), labelKey, nav);
    }

    public static InputAction of(String id, String labelKey) {
        return new InputAction(id, labelKey, null);
    }

    public InputAction bind(KeyChord chord) {
        chords.add(chord);
        return this;
    }

    /** A second key for the same action that the key help leaves unsaid (Numpad Enter). */
    public InputAction alias(KeyChord chord) {
        aliases.add(chord);
        return this;
    }

    /** The handler; its argument is the digit's index for a digits chord, else -1. */
    public InputAction handle(IntConsumer h) {
        handler = h;
        return this;
    }

    /**
     * Where the key applies, asked at the key press and when the key help
     * opens: a glance is live only where its fact is on screen. Absent =
     * always.
     */
    public InputAction when(BooleanSupplier a) {
        available = a;
        return this;
    }

    /**
     * Where the key does not apply, the press is the game's: for a key the
     * game binds elsewhere (the plain digits), which a gated key would
     * otherwise swallow.
     */
    public InputAction yieldsToGame() {
        yieldsToGame = true;
        return this;
    }

    public boolean isYieldingToGame() {
        return yieldsToGame;
    }

    /** For a digits chord: how many digits answer right now ("1 to 5"). */
    public InputAction digitCount(IntSupplier count) {
        digitCount = count;
        return this;
    }

    /** Still answers while an overlay of the mod's own holds every other key. */
    public InputAction overOverlay() {
        overOverlay = true;
        return this;
    }

    /** Left out of the key help (the help's own key). */
    public InputAction unlisted() {
        unlisted = true;
        return this;
    }

    /**
     * Not rebindable: a key the settings page does not offer (Escape, which
     * also ends a key capture; a family that follows another key).
     */
    public InputAction fixed() {
        fixed = true;
        return this;
    }

    public boolean isFixed() {
        return fixed;
    }

    /** The chords the key help names, in order. */
    public List<KeyChord> chords() {
        return Collections.unmodifiableList(chords);
    }

    /** The chords as registered (the defaults), aliases included. */
    public List<KeyChord> defaultChords() {
        List<KeyChord> all = new ArrayList<KeyChord>(defaultChords != null ? defaultChords : chords);
        all.addAll(defaultAliases != null ? defaultAliases : aliases);
        return all;
    }

    /** The registered chords the key help names (no aliases). */
    public List<KeyChord> defaultNamedChords() {
        return Collections.unmodifiableList(defaultChords != null ? defaultChords : chords);
    }

    /** Whether the action has its registered chords (the player has not rebound it). */
    public boolean hasDefaultChords() {
        return defaultChords == null;
    }

    /**
     * Bind the action to these chords instead (the player's rebinding). The
     * aliases go too: they are other spellings of the old key. Takes effect
     * at the next press.
     */
    public void rebind(List<KeyChord> next) {
        if (next == null || next.isEmpty()) {
            throw new IllegalArgumentException("action " + id + " needs a chord");
        }
        if (defaultChords == null) {
            defaultChords = new ArrayList<KeyChord>(chords);
            defaultAliases = new ArrayList<KeyChord>(aliases);
        }
        chords.clear();
        aliases.clear();
        chords.addAll(next);
    }

    /** Back to the registered chords. */
    public void resetChords() {
        if (defaultChords == null) {
            return;
        }
        chords.clear();
        chords.addAll(defaultChords);
        aliases.clear();
        aliases.addAll(defaultAliases);
        defaultChords = null;
        defaultAliases = null;
    }

    public boolean worksOverOverlay() {
        return overOverlay;
    }

    public boolean isUnlisted() {
        return unlisted;
    }

    public boolean hasCondition() {
        return available != null;
    }

    /** A digits family has no single action to run from the key help. */
    public boolean isDigitFamily() {
        for (KeyChord c : chords) {
            if (c.isDigits()) {
                return true;
            }
        }
        return false;
    }

    public boolean isAvailable() {
        if (available == null) {
            return true;
        }
        try {
            return available.getAsBoolean();
        } catch (Throwable t) {
            ModLog.error("input action " + id + ": availability check failed", t);
            return false;
        }
    }

    public void perform(int digit) {
        handler.accept(digit);
    }

    /** Every chord that answers, aliases included. */
    public List<KeyChord> allChords() {
        List<KeyChord> all = new ArrayList<KeyChord>(chords);
        all.addAll(aliases);
        return all;
    }

    /** The bound chords as spoken, aliases left out. */
    public String keysDisplay() {
        int count = digitCount != null ? digitCount.getAsInt() : 9;
        StringBuilder sb = new StringBuilder();
        for (KeyChord c : chords) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c.display(count));
        }
        return sb.toString();
    }
}
