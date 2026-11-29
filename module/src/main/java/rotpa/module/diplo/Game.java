package rotpa.module.diplo;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import rotp.model.empires.Empire;
import rotp.model.game.GameSession;
import rotp.ui.RotPUI;
import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;
import rotpa.module.game.GameText;
import rotpa.module.settings.Events;

/**
 * The game side of the diplomacy and espionage screens: the game's own key
 * handlers driven with the key the game binds (so a choice runs exactly the
 * code a key press would), the player, and the event log the screens' notices
 * go through. EDT only.
 */
final class Game {
    private Game() {
    }

    private static EventLog events;

    static void install(EventLog log) {
        events = log;
    }

    /** A notice the game showed (a message, a report): spoken, interrupting, and kept in the log. */
    static void notice(String text) {
        if (events != null && text != null && !text.isEmpty()) {
            events.say(Events.NOTICE, text, true);
        }
    }

    /** A result of the player's action, read back from the game: spoken and kept. */
    static void result(String text) {
        if (events != null && text != null && !text.isEmpty()) {
            events.say(Events.RESULT, text, true);
        }
    }

    /**
     * Presses vk on the game's key path (RotPUI.keyPressed: the glass pane if
     * one is up, else the selected panel), as a real key press would.
     */
    static void press(int vk) {
        press(vk, 0);
    }

    static void press(int vk, int mods) {
        RotPUI ui = RotPUI.instance();
        char ch = KeyEvent.CHAR_UNDEFINED;
        if (vk >= KeyEvent.VK_0 && vk <= KeyEvent.VK_9) {
            ch = (char) ('0' + vk - KeyEvent.VK_0);
        } else if (vk >= KeyEvent.VK_A && vk <= KeyEvent.VK_Z) {
            ch = (char) (((mods & InputEvent.SHIFT_DOWN_MASK) != 0 ? 'A' : 'a') + vk - KeyEvent.VK_A);
        }
        KeyEvent e = new KeyEvent(ui, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), mods, vk, ch);
        try {
            ui.keyPressed(e);
        } catch (RuntimeException ex) {
            ModLog.error("game key " + KeyEvent.getKeyText(vk) + " failed", ex);
            throw ex;
        }
    }

    static Empire player() {
        GameSession s = GameSession.instance();
        return s == null || s.galaxy() == null ? null : s.galaxy().player();
    }

    static boolean inGame() {
        return player() != null;
    }

    /** The game's year or turn line, as its notices draw it (Base.displayYearOrTurn). */
    static String yearOrTurn() {
        return RotPUI.instance().displayYearOrTurn();
    }

    /** Lines read as sentences: a period between them unless one already ends in punctuation. */
    static String sentences(java.util.List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String s : lines) {
            if (s == null || s.trim().isEmpty()) {
                continue;
            }
            s = s.trim();
            if (sb.length() > 0) {
                char last = sb.charAt(sb.length() - 1);
                sb.append(".:!?,;".indexOf(last) >= 0 ? " " : ". ");
            }
            sb.append(s);
        }
        return sb.toString();
    }

    static String sentences(String... lines) {
        return sentences(java.util.Arrays.asList(lines));
    }

    // The game's texts may carry its markup (a <br> in COUNCIL_SUMMARY): never
    // spoken raw.
    static String t(String key) {
        return plain(GameText.t(key));
    }

    private static String plain(String s) {
        return s != null && (s.indexOf('<') >= 0 || s.indexOf('&') >= 0) ? rotpa.core.text.HtmlLines.flat(s) : s;
    }

    static String t(String key, Object... vals) {
        String[] s = new String[vals.length];
        for (int i = 0; i < vals.length; i++) {
            s[i] = String.valueOf(vals[i]);
        }
        return plain(GameText.t(key, s));
    }
}
