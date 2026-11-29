package rotpa.module.game;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;

import rotp.ui.RotPUI;
import rotpa.contracts.ModLog;

/**
 * Presses one of the game's own hotkeys for the player, as the key help's
 * Enter on a game-key row does: the key goes to RotPUI, the game's only key
 * listener on its main window, exactly as a physical press the mod leaves
 * alone would.
 */
public final class GameKeys {
    private GameKeys() {
    }

    /**
     * A single chord as the game's help texts write one ("H", "Ctrl+T",
     * "Shift+F1", "Alt+Home"), or null when the text is not one chord ("F2/F3",
     * "1-5", "PgUp, PgDn"): such a row is listed but has nothing single to run.
     */
    public static Runnable chord(String text) {
        String t = text.trim();
        if (t.isEmpty() || t.contains("/") || t.contains(",") || t.contains(" ")) {
            return null;
        }
        int mods = 0;
        String[] parts = t.split("\\+");
        for (int i = 0; i < parts.length - 1; i++) {
            switch (parts[i].toLowerCase()) {
                case "ctrl":
                    mods |= InputEvent.CTRL_DOWN_MASK;
                    break;
                case "shift":
                    mods |= InputEvent.SHIFT_DOWN_MASK;
                    break;
                case "alt":
                    mods |= InputEvent.ALT_DOWN_MASK;
                    break;
                default:
                    return null;
            }
        }
        String key = parts[parts.length - 1];
        Integer code = code(key);
        if (code == null) {
            return null;
        }
        final int m = mods;
        final int c = code;
        return () -> press(c, m);
    }

    private static Integer code(String key) {
        String name = key.toUpperCase();
        switch (name) {
            case "PGUP":
                name = "PAGE_UP";
                break;
            case "PGDN":
                name = "PAGE_DOWN";
                break;
            case "ESC":
                name = "ESCAPE";
                break;
            case "DEL":
                name = "DELETE";
                break;
            default:
                break;
        }
        try {
            Field f = KeyEvent.class.getField("VK_" + name);
            return f.getInt(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /**
     * The key help's row for the game's on-demand advisor (owner ruling): the
     * mod's F1 shadows the game's, which opens the advisor on the map, design
     * and planets screens while the game's "show advisor" option is on. Enter
     * on the row sends F1 to the game. Null while the option is off (the
     * game's Ctrl+F1 opens it then, and reaches the game).
     */
    public static rotpa.core.nav.KeyOffer advisor() {
        if (!rotp.ui.game.AdvisorPanel.helpShowAdvisor.get()) {
            return null;
        }
        return new rotpa.core.nav.KeyOffer("game.advisor", rotpa.core.loc.Loc.get("ui", "key.f1"),
                rotpa.core.loc.Loc.get("ui", "help.advisor"), () -> press(KeyEvent.VK_F1, 0));
    }

    /** One press and release of the key with the modifiers held, delivered to the game. */
    public static void press(int code, int modifiers) {
        RotPUI ui = RotPUI.instance();
        long now = System.currentTimeMillis();
        try {
            ui.keyPressed(new KeyEvent(ui, KeyEvent.KEY_PRESSED, now, modifiers, code, KeyEvent.CHAR_UNDEFINED));
            ui.keyReleased(new KeyEvent(ui, KeyEvent.KEY_RELEASED, now, modifiers, code, KeyEvent.CHAR_UNDEFINED));
        } catch (Throwable t) {
            ModLog.error("game key " + KeyEvent.getModifiersExText(modifiers) + " " + KeyEvent.getKeyText(code)
                    + " failed", t);
        }
    }
}
