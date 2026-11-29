package rotpa.module.keys;

import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import rotpa.core.input.ChordText;

/**
 * The keys a mod key can be bound to, by AWT keycode: each with its token in
 * settings.json ("page_up") and its spoken name in the "ui" table
 * ("key.page_up"). A key not listed here (a modifier, the numpad, which keeps
 * the game's flag loops, a media key) cannot be bound. Escape is listed so a
 * saved default reads back, but a capture never takes it: it cancels.
 */
public final class KeyNames implements ChordText.Names {
    public static final KeyNames INSTANCE = new KeyNames();

    private final Map<Integer, String> tokens = new LinkedHashMap<Integer, String>();
    private final Map<String, Integer> codes = new HashMap<String, Integer>();
    private final Map<Integer, String> names = new HashMap<Integer, String>();

    private KeyNames() {
        for (char c = 'A'; c <= 'Z'; c++) {
            String t = String.valueOf(Character.toLowerCase(c));
            add(KeyEvent.VK_A + (c - 'A'), t, "key." + t);
        }
        for (int d = 0; d <= 9; d++) {
            add(KeyEvent.VK_0 + d, String.valueOf(d), "key." + d);
        }
        for (int f = 1; f <= 12; f++) {
            add(KeyEvent.VK_F1 + f - 1, "f" + f, "key.f" + f);
        }
        add(KeyEvent.VK_UP, "up", "key.up");
        add(KeyEvent.VK_DOWN, "down", "key.down");
        add(KeyEvent.VK_LEFT, "left", "key.left");
        add(KeyEvent.VK_RIGHT, "right", "key.right");
        add(KeyEvent.VK_HOME, "home", "key.home");
        add(KeyEvent.VK_END, "end", "key.end");
        add(KeyEvent.VK_PAGE_UP, "page_up", "key.page_up");
        add(KeyEvent.VK_PAGE_DOWN, "page_down", "key.page_down");
        add(KeyEvent.VK_INSERT, "insert", "key.insert");
        add(KeyEvent.VK_DELETE, "delete", "key.delete");
        add(KeyEvent.VK_BACK_SPACE, "backspace", "key.backspace");
        add(KeyEvent.VK_ENTER, "enter", "key.enter");
        add(KeyEvent.VK_SPACE, "space", "key.space");
        add(KeyEvent.VK_TAB, "tab", "key.tab");
        add(KeyEvent.VK_ESCAPE, "escape", "key.escape");
        add(KeyEvent.VK_MINUS, "minus", "key.minus");
        add(KeyEvent.VK_EQUALS, "equals", "key.plus");
        add(KeyEvent.VK_PLUS, "plus", "key.plus");
        add(KeyEvent.VK_SLASH, "slash", "key.slash");
        add(KeyEvent.VK_BACK_SLASH, "backslash", "key.backslash");
        add(KeyEvent.VK_PERIOD, "period", "key.period");
        add(KeyEvent.VK_COMMA, "comma", "key.comma");
        add(KeyEvent.VK_SEMICOLON, "semicolon", "key.semicolon");
        add(KeyEvent.VK_QUOTE, "quote", "key.quote");
        add(KeyEvent.VK_OPEN_BRACKET, "open_bracket", "key.open_bracket");
        add(KeyEvent.VK_CLOSE_BRACKET, "close_bracket", "key.close_bracket");
        add(KeyEvent.VK_BACK_QUOTE, "back_quote", "key.back_quote");
    }

    private void add(int code, String token, String nameKey) {
        tokens.put(code, token);
        codes.put(token, code);
        names.put(code, nameKey);
    }

    /** Every bindable keycode, in a stable order (for tests). */
    public Iterable<Integer> all() {
        return tokens.keySet();
    }

    @Override
    public String token(int keycode) {
        return tokens.get(keycode);
    }

    @Override
    public int code(String token) {
        Integer c = codes.get(token);
        return c == null ? -1 : c;
    }

    @Override
    public String nameKey(int keycode) {
        return names.get(keycode);
    }

    /** Whether keycode is a main-row digit (what a digits family answers to). */
    public static boolean digit(int keycode) {
        return keycode >= KeyEvent.VK_0 && keycode <= KeyEvent.VK_9;
    }

    /** The main-row digit keys, 1 to 9 then 0. */
    public static final int[] DIGIT_CODES = {
            KeyEvent.VK_1, KeyEvent.VK_2, KeyEvent.VK_3, KeyEvent.VK_4, KeyEvent.VK_5, KeyEvent.VK_6,
            KeyEvent.VK_7, KeyEvent.VK_8, KeyEvent.VK_9, KeyEvent.VK_0,
    };
}
