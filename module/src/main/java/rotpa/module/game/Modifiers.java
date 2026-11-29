package rotpa.module.game;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.function.Supplier;

import rotp.util.ModifierKeysState;

/**
 * The game's global modifier state ({@link ModifierKeysState}): its setup and
 * options buttons (Exit, Default, Last, User) choose what they do, and what
 * they are called, from it, not from the click (docs/frontend-inventory.md
 * 0.2). The game sets it from the keys and mouse events it sees; a click the
 * mod sends must set it first, or a Ctrl+Enter would run the plain action.
 */
public final class Modifiers {
    private Modifiers() {
    }

    private static final Component SOURCE = new java.awt.Canvas();

    /** InputEvent *_DOWN_MASK bits for Shift and Ctrl from a state. */
    public static int mask(ModifierKeysState s) {
        switch (s) {
            case SHIFT:
                return InputEvent.SHIFT_DOWN_MASK;
            case CTRL:
                return InputEvent.CTRL_DOWN_MASK;
            case CTRL_SHIFT:
                return InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK;
            default:
                return 0;
        }
    }

    /** Sets the game's modifier state as if these keys were held. */
    public static void set(int mods) {
        if ((mods & (InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK)) == 0) {
            ModifierKeysState.reset();
            return;
        }
        ModifierKeysState.checkForChange(new KeyEvent(SOURCE, KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
                mods, KeyEvent.VK_UNDEFINED, KeyEvent.CHAR_UNDEFINED));
    }

    /** Runs r with the game's modifier state set from mods, then back to none. */
    public static void around(int mods, Runnable r) {
        set(mods);
        try {
            r.run();
        } finally {
            ModifierKeysState.reset();
        }
    }

    /**
     * What a modifier-dependent getter answers with state s held (a button's
     * label key), leaving the game's state as it found it. EDT only; nothing
     * paints in between.
     */
    public static <T> T read(ModifierKeysState s, Supplier<T> getter) {
        ModifierKeysState before = ModifierKeysState.get();
        boolean alt = ModifierKeysState.isAltDown();
        set(mask(s));
        try {
            return getter.get();
        } finally {
            set(mask(before) | (alt ? InputEvent.ALT_DOWN_MASK : 0));
        }
    }
}
