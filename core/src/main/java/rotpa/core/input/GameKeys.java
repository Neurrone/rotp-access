package rotpa.core.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The game's own hotkeys, as data (docs/chord-conflicts.md is the source):
 * per game screen, each key and the modifier combinations the game gives a
 * meaning of their own. A key the game reads "ignoring modifiers" has one
 * meaning, bare; Ctrl or Shift with it only repeats that (a duplicate, which
 * loses nothing). A screen is reached in one or more situations (see
 * {@link KeyContexts}), so a rebinding is checked against the screens of the
 * situations its key is live in.
 */
public final class GameKeys {
    public static final int SHIFT = 1;
    public static final int CTRL = 2;
    public static final int ALT = 4;
    /** No modifier: the bare key. */
    public static final int BARE = 0;

    /** One game key on one screen. */
    public static final class Binding {
        /** The screen's name in the "ui" table ("keys.screen.map"). */
        public final String screenKey;
        public final int keycode;
        private final boolean[] meaning = new boolean[8];

        Binding(String screenKey, int keycode) {
            this.screenKey = screenKey;
            this.keycode = keycode;
        }

        /** Whether the game gives keycode with exactly these modifiers a meaning of its own. */
        public boolean distinct(boolean shift, boolean ctrl, boolean alt) {
            return meaning[mask(shift, ctrl, alt)];
        }
    }

    /** The keys of one game screen, declared fluently. */
    public final class Screen {
        private final String key;
        private final String[] situations;

        Screen(String key, String[] situations) {
            this.key = key;
            this.situations = situations;
        }

        /** Keys with one meaning, bare; modifiers are ignored (a modified chord repeats it). */
        public Screen bare(int... codes) {
            for (int c : codes) {
                mods(c, BARE);
            }
            return this;
        }

        /** Keys whose every modifier combination means something (or that the source leaves unclear). */
        public Screen any(int... codes) {
            for (int c : codes) {
                mods(c, 0, 1, 2, 3, 4, 5, 6, 7);
            }
            return this;
        }

        /** A key with these exact modifier combinations meaningful ({@link #SHIFT} | {@link #CTRL} | {@link #ALT}). */
        public Screen mods(int code, int... masks) {
            for (String s : situations) {
                Binding b = binding(s, key, code);
                for (int m : masks) {
                    b.meaning[m] = true;
                }
            }
            return this;
        }
    }

    // situation -> bindings (one per screen and key)
    private final Map<String, List<Binding>> bySituation = new HashMap<String, List<Binding>>();

    /** Declare a game screen, reached in these situations. */
    public Screen screen(String screenKey, String... situations) {
        if (situations.length == 0) {
            throw new IllegalArgumentException("screen " + screenKey + " is reached nowhere");
        }
        return new Screen(screenKey, situations);
    }

    private Binding binding(String situation, String screenKey, int code) {
        List<Binding> list = bySituation.get(situation);
        if (list == null) {
            list = new ArrayList<Binding>();
            bySituation.put(situation, list);
        }
        for (Binding b : list) {
            if (b.keycode == code && b.screenKey.equals(screenKey)) {
                return b;
            }
        }
        Binding b = new Binding(screenKey, code);
        list.add(b);
        return b;
    }

    /** Every game key reached in situation. */
    public List<Binding> in(String situation) {
        List<Binding> list = bySituation.get(situation);
        return list == null ? Collections.<Binding>emptyList() : Collections.unmodifiableList(list);
    }

    /**
     * The game key a press of keycode with these modifiers means something to
     * in situation, or null when the game does nothing there, or only repeats
     * the bare key.
     */
    public Binding find(String situation, int keycode, boolean shift, boolean ctrl, boolean alt) {
        for (Binding b : in(situation)) {
            if (b.keycode == keycode && b.distinct(shift, ctrl, alt)) {
                return b;
            }
        }
        return null;
    }

    static int mask(boolean shift, boolean ctrl, boolean alt) {
        return (shift ? SHIFT : 0) | (ctrl ? CTRL : 0) | (alt ? ALT : 0);
    }
}
