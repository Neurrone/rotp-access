package rotpa.module.find;

import java.awt.event.KeyEvent;
import java.util.function.Consumer;

import rotpa.core.loc.Loc;
import rotpa.module.Speech;

/**
 * The text Find asks for (Ctrl+Shift+F): while it is open every key goes to
 * it and none reaches the game or the mod's other keys. Typed characters are
 * added and echoed, Backspace removes the last one, Enter searches and Escape
 * closes it unchanged. Bare Shift, Ctrl and Alt are only held, so the Ctrl
 * tap still stops speech.
 */
public final class FindPrompt {
    private FindPrompt() {
    }

    private static StringBuilder text;
    private static Consumer<String> search;

    /** Open the prompt; onEnter gets the text when the player presses Enter on it. */
    public static void start(Consumer<String> onEnter) {
        text = new StringBuilder();
        search = onEnter;
        Speech.say(Loc.get("ui", "find.prompt"));
    }

    public static boolean active() {
        return text != null;
    }

    /** Close it without searching (the module torn down). */
    public static void cancel() {
        text = null;
        search = null;
    }

    /** A key press while open (modifier keys never reach here). Always consumed. */
    public static void press(int code, boolean shift, boolean ctrl, boolean alt) {
        if (text == null) {
            return;
        }
        if (code == KeyEvent.VK_ESCAPE) {
            cancel();
            Speech.say(Loc.get("ui", "find.cancelled"));
        } else if (code == KeyEvent.VK_ENTER) {
            String q = text.toString().trim();
            Consumer<String> run = search;
            cancel();
            if (q.isEmpty()) {
                Speech.say(Loc.get("ui", "find.cancelled"));
            } else if (run != null) {
                run.accept(q);
            }
        } else if (code == KeyEvent.VK_BACK_SPACE) {
            if (text.length() == 0) {
                Speech.say(Loc.get("ui", "find.blank"));
                return;
            }
            char gone = text.charAt(text.length() - 1);
            text.setLength(text.length() - 1);
            Speech.say(charName(gone));
        }
        // Other keys: held by the prompt; their characters arrive as typed.
    }

    /** A typed character while open. */
    public static void typed(char c) {
        if (text == null || Character.isISOControl(c) || c == KeyEvent.CHAR_UNDEFINED) {
            return;
        }
        text.append(c);
        Speech.say(charName(c));
    }

    private static String charName(char c) {
        return c == ' ' ? Loc.get("ui", "find.space") : String.valueOf(c);
    }
}
