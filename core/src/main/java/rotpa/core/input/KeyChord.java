package rotpa.core.input;

import java.util.function.IntPredicate;

import rotpa.core.loc.Loc;

/**
 * A key with the modifiers it requires. Keycodes are the engine's (the module
 * registers them); the spoken name is a Loc key, so the key help says the
 * chord the table actually binds. A {@link #digits()} chord is a family: any
 * digit key matches, and the digit's index (0 for "1") reaches the handler.
 */
public final class KeyChord {
    private static final int DIGITS = Integer.MIN_VALUE;

    public final int keycode;
    public final boolean shift;
    public final boolean ctrl;
    public final boolean alt;
    private final String nameKey;

    private KeyChord(int keycode, boolean shift, boolean ctrl, boolean alt, String nameKey) {
        this.keycode = keycode;
        this.shift = shift;
        this.ctrl = ctrl;
        this.alt = alt;
        this.nameKey = nameKey;
    }

    /** nameKey: the key's spoken name in the "ui" table ("key.up"). */
    public static KeyChord of(int keycode, String nameKey) {
        return new KeyChord(keycode, false, false, false, nameKey);
    }

    public static KeyChord digits() {
        return new KeyChord(DIGITS, false, false, false, null);
    }

    public KeyChord shift() {
        return new KeyChord(keycode, true, ctrl, alt, nameKey);
    }

    public KeyChord ctrl() {
        return new KeyChord(keycode, shift, true, alt, nameKey);
    }

    public KeyChord alt() {
        return new KeyChord(keycode, shift, ctrl, true, nameKey);
    }

    public boolean isDigits() {
        return keycode == DIGITS;
    }

    /** This chord's key with exactly these modifiers. */
    public KeyChord withModifiers(boolean shiftHeld, boolean ctrlHeld, boolean altHeld) {
        return new KeyChord(keycode, shiftHeld, ctrlHeld, altHeld, nameKey);
    }

    /** The key's spoken name in the "ui" table, or null for the digits family. */
    public String nameKey() {
        return nameKey;
    }

    public boolean hasModifiers() {
        return shift || ctrl || alt;
    }

    /**
     * Whether one press could match both chords: the same modifiers, and the
     * same key, or a digit key against the digits family (digit says which
     * keycodes are digit keys).
     */
    public boolean overlaps(KeyChord other, IntPredicate digit) {
        if (shift != other.shift || ctrl != other.ctrl || alt != other.alt) {
            return false;
        }
        if (isDigits() || other.isDigits()) {
            if (isDigits() && other.isDigits()) {
                return true;
            }
            int code = isDigits() ? other.keycode : keycode;
            return digit != null && digit.test(code);
        }
        return keycode == other.keycode;
    }

    /**
     * The more modifiers a chord requires, the more specific; at the same
     * modifiers a named key beats the digits family (Ctrl+1 bound by itself
     * wins over a Ctrl+digits chord).
     */
    int specificity() {
        return 2 * ((shift ? 1 : 0) + (ctrl ? 1 : 0) + (alt ? 1 : 0)) + (isDigits() ? 0 : 1);
    }

    /**
     * Modifiers match exactly: a chord with modifiers the press lacks, or a
     * press with modifiers the chord does not ask for, is not this chord. So
     * Shift+Up is not Up, and the game keeps every chord the mod does not
     * bind exactly (Alt+- stays the game's full galaxy view).
     */
    boolean matches(int pressedKeycode, int pressedDigit, boolean shiftHeld, boolean ctrlHeld,
            boolean altHeld) {
        if (shift != shiftHeld || ctrl != ctrlHeld || alt != altHeld) {
            return false;
        }
        return isDigits() ? pressedDigit >= 0 : keycode == pressedKeycode;
    }

    public boolean sameChord(KeyChord other) {
        return keycode == other.keycode && shift == other.shift && ctrl == other.ctrl && alt == other.alt;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof KeyChord && sameChord((KeyChord) o);
    }

    @Override
    public int hashCode() {
        return keycode * 8 + (shift ? 1 : 0) + (ctrl ? 2 : 0) + (alt ? 4 : 0);
    }

    @Override
    public String toString() {
        return (ctrl ? "ctrl+" : "") + (shift ? "shift+" : "") + (alt ? "alt+" : "")
                + (isDigits() ? "digits" : nameKey != null ? nameKey : String.valueOf(keycode));
    }

    /** "1 to n", capped at the nine digit keys; "1" for a single one. */
    public static String digitsName(int n) {
        n = Math.min(n, 9);
        return n == 1 ? "1" : Loc.get("ui", "key.digits", "n", n);
    }

    /** The chord as spoken: "Ctrl+Shift+1 to 5", "Shift+Tab". */
    public String display(int digitCount) {
        String name = isDigits() ? digitsName(digitCount) : Loc.get("ui", nameKey);
        if (shift) {
            name = Loc.get("ui", "key.shift", "key", name);
        }
        if (alt) {
            name = Loc.get("ui", "key.alt", "key", name);
        }
        if (ctrl) {
            name = Loc.get("ui", "key.ctrl", "key", name);
        }
        return name;
    }
}
