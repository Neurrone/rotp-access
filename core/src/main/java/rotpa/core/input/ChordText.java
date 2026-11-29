package rotpa.core.input;

import java.util.ArrayList;
import java.util.List;

/**
 * A chord as saved in settings.json: "ctrl+shift+page_up", "alt+digits";
 * several chords joined with a space. Key names are the engine's tokens
 * ({@link Names}), so the file reads as the keys it binds.
 */
public final class ChordText {
    private ChordText() {
    }

    /** The engine's key names. */
    public interface Names {
        /** The token of keycode ("page_up"), or null for a key that cannot be bound. */
        String token(int keycode);

        /** The keycode of token, or -1. */
        int code(String token);

        /** The "ui" table key of keycode's spoken name ("key.page_up"). */
        String nameKey(int keycode);
    }

    public static String write(List<KeyChord> chords, Names names) {
        StringBuilder sb = new StringBuilder();
        for (KeyChord c : chords) {
            String key = c.isDigits() ? "digits" : names.token(c.keycode);
            if (key == null) {
                throw new IllegalArgumentException("no name for keycode " + c.keycode);
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(c.ctrl ? "ctrl+" : "").append(c.shift ? "shift+" : "").append(c.alt ? "alt+" : "")
                    .append(key);
        }
        return sb.toString();
    }

    /** The chords of text; throws IllegalArgumentException naming what it cannot read. */
    public static List<KeyChord> read(String text, Names names) {
        List<KeyChord> out = new ArrayList<KeyChord>();
        for (String one : text.trim().split("\\s+")) {
            if (one.isEmpty()) {
                continue;
            }
            boolean shift = false;
            boolean ctrl = false;
            boolean alt = false;
            String[] bits = one.toLowerCase().split("\\+");
            for (int i = 0; i < bits.length - 1; i++) {
                switch (bits[i]) {
                    case "shift":
                        shift = true;
                        break;
                    case "ctrl":
                        ctrl = true;
                        break;
                    case "alt":
                        alt = true;
                        break;
                    default:
                        throw new IllegalArgumentException("unknown modifier '" + bits[i] + "' in " + one);
                }
            }
            String key = bits[bits.length - 1];
            KeyChord c;
            if (key.equals("digits")) {
                c = KeyChord.digits();
            } else {
                int code = names.code(key);
                if (code < 0) {
                    throw new IllegalArgumentException("unknown key '" + key + "' in " + one);
                }
                c = KeyChord.of(code, names.nameKey(code));
            }
            out.add(c.withModifiers(shift, ctrl, alt));
        }
        if (out.isEmpty()) {
            throw new IllegalArgumentException("no chord in '" + text + "'");
        }
        return out;
    }
}
