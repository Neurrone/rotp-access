package rotpa.module;

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Set;

import javax.swing.text.JTextComponent;

import rotpa.contracts.ModLog;
import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.ScreenManager;
import rotpa.module.screens.HelpScreen;

/**
 * Every AWT key event, before the game sees it (the host's
 * KeyboardFocusManager dispatcher). A press resolves through the key table
 * ({@link RotpaKeys}); a press the mod claims is consumed together with its
 * typed character and its release, so the game never sees half a key (its
 * hot-seat dispatcher tracks held keys, and a lost release breaks the next
 * fresh Enter). Everything unclaimed reaches the game untouched.
 *
 * <p>The mod steps aside entirely while it is switched off (Ctrl+Shift+M,
 * which always answers), and in a real text field (only F1 answers there),
 * and in a separate window no screen reads (a modal dialog is the mod's
 * while its screen is on top). While the hot-seat cover hides the game, only
 * the cover's panel is the mod's (its navigation, the buffers, the key help);
 * no key reaches anything of the game beneath, and on the hand-off panel
 * Enter is the game's, which takes a fresh Enter press as the next player's
 * acknowledgement (docs/chord-conflicts.md, HotSeatDesktop).
 * Bare Shift, Ctrl and Alt are never consumed: the game keeps its own modifier
 * state from them. A Ctrl press and release with nothing between stops speech.</p>
 */
final class RotpaInput {
    private final ScreenManager screens;
    private final GraphNavigator nav;
    private final HelpScreen help;
    private final InputRegistry keys;
    private final SpeechPipeline speech;
    private final ModState state;

    // Key codes whose press the mod consumed, so their typed and released
    // events are consumed too.
    private final Set<Integer> claimed = new HashSet<Integer>();
    private boolean lastPressClaimed;
    private boolean ctrlTap;

    RotpaInput(ScreenManager screens, GraphNavigator nav, HelpScreen help, InputRegistry keys,
            SpeechPipeline speech, ModState state) {
        this.screens = screens;
        this.nav = nav;
        this.help = help;
        this.keys = keys;
        this.speech = speech;
        this.state = state;
    }

    boolean keyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        switch (e.getID()) {
            case KeyEvent.KEY_PRESSED:
                if (code == KeyEvent.VK_CONTROL) {
                    ctrlTap = !e.isShiftDown() && !e.isAltDown();
                    return false;
                }
                if (isModifier(code)) {
                    return false;
                }
                ctrlTap = false;
                lastPressClaimed = press(e);
                if (lastPressClaimed) {
                    claimed.add(code);
                }
                return lastPressClaimed;
            case KeyEvent.KEY_TYPED:
                if (rotpa.module.find.FindPrompt.active()) {
                    rotpa.module.find.FindPrompt.typed(e.getKeyChar());
                    return true;
                }
                if (lastPressClaimed) {
                    return true;
                }
                return typed(e.getKeyChar());
            case KeyEvent.KEY_RELEASED:
                if (code == KeyEvent.VK_CONTROL) {
                    if (ctrlTap && state.enabled()) {
                        speech.stop();
                    }
                    ctrlTap = false;
                    return false;
                }
                return claimed.remove(code);
            default:
                return false;
        }
    }

    private static boolean isModifier(int code) {
        return code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_ALT
                || code == KeyEvent.VK_ALT_GRAPH || code == KeyEvent.VK_META;
    }

    // The Shift/Ctrl/Alt bits of the press being resolved, for the click keys,
    // which forward them to the game.
    private static int pressModifiers;

    static int pressModifiers() {
        return pressModifiers;
    }

    private boolean press(KeyEvent e) {
        int code = e.getKeyCode();
        pressModifiers = e.getModifiersEx()
                & (java.awt.event.InputEvent.SHIFT_DOWN_MASK | java.awt.event.InputEvent.CTRL_DOWN_MASK
                | java.awt.event.InputEvent.ALT_DOWN_MASK);
        boolean shift = e.isShiftDown();
        boolean ctrl = e.isControlDown();
        boolean alt = e.isAltDown();
        if (rotpa.module.find.FindPrompt.active()) {
            // Find's text: every press is the prompt's until Enter or Escape.
            rotpa.module.find.FindPrompt.press(code, shift, ctrl, alt);
            return true;
        }
        if (rotpa.module.keys.KeyCapture.active()) {
            // Rebinding a key from the settings page: this press is the new chord.
            rotpa.module.keys.KeyCapture.press(code, shift, ctrl, alt);
            return true;
        }
        if (answers(keys.find("mod.toggle"), code, shift, ctrl, alt)) {
            state.toggle();
            speech.speak(Loc.get("ui", state.enabled() ? "mod.on" : "mod.off"), true);
            return true;
        }
        if (!state.enabled() || !inGameWindow()) {
            return false;
        }
        if (hotSeatCovered()) {
            rotpa.core.nav.AccessScreen top = screens.current();
            if (!(top == help || rotpa.module.multiplayer.HotSeatScreen.readsCover(top))) {
                return false;
            }
            if (code == KeyEvent.VK_ENTER && rotpa.module.multiplayer.HotSeatScreen.enterIsGame()) {
                return false;
            }
        }
        JTextComponent field = focusedTextField();
        if (field != null && rotpa.module.game.TextEdit.isHeldByGame(field)) {
            // A field the game never lets go of (it refocuses it on every
            // paint): Up and Down leave it for the dialog's other controls,
            // and on those the mod's keys apply as anywhere else.
            rotpa.core.graph.GraphNode on = nav.focusedNode();
            boolean onField = on != null && on.vtable.textField != null;
            boolean upDown = (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN) && !shift && !ctrl && !alt;
            if (!onField || upDown) {
                return key(code, shift, ctrl, alt);
            }
        }
        if (field != null) {
            // The field owns every key but the help, and the key that ends
            // an edit the mod started (Escape; Enter where the field has none).
            if (answers(keys.find("help"), code, shift, ctrl, alt)) {
                return run(keys.find("help"), -1);
            }
            if (!shift && !ctrl && !alt && rotpa.module.game.TextEdit.leaveKey(field, code)) {
                return true;
            }
            caretKey(code, ctrl);
            return false;
        }
        return key(code, shift, ctrl, alt);
    }

    // Whether one of a's chords (as the player bound them) is this press.
    private static boolean answers(InputAction a, int code, boolean shift, boolean ctrl, boolean alt) {
        if (a == null) {
            return false;
        }
        for (rotpa.core.input.KeyChord c : a.allChords()) {
            if (c.keycode == code && c.shift == shift && c.ctrl == ctrl && c.alt == alt) {
                return true;
            }
        }
        return false;
    }

    // How the field's own handling of a caret key reads (the navigator's echo).
    private void caretKey(int code, boolean ctrl) {
        switch (code) {
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_RIGHT:
                nav.caretKey(ctrl ? rotpa.core.text.CaretMove.WORD : rotpa.core.text.CaretMove.CHAR);
                return;
            case KeyEvent.VK_HOME:
            case KeyEvent.VK_END:
                nav.caretKey(rotpa.core.text.CaretMove.CHAR);
                return;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_DOWN:
                nav.caretKey(rotpa.core.text.CaretMove.LINE);
                return;
            default:
        }
    }

    /** A press with its modifier state given (the dev driver's mod-path entry). */
    boolean key(int code, boolean shift, boolean ctrl, boolean alt) {
        int digit = RotpaKeys.digitOf(code);
        return run(keys.match(code, digit, shift, ctrl, alt), digit);
    }

    /** The press of whichever chord is bound to this action, by id. Null = no such action. */
    Boolean act(String id) {
        InputAction action = keys.find(id);
        if (action == null) {
            return null;
        }
        return run(action, -1);
    }

    // One resolved press; action is null when no chord of ours matched.
    private boolean run(InputAction action, int digit) {
        help.keyPressed();
        boolean owns = screens.ownsKeyboard();
        // An overlay of the mod's own keeps every key from the game beneath.
        boolean exclusive = owns && screens.current().exclusive();
        if (action == null) {
            return exclusive;
        }
        if (action.nav != null) {
            return owns && (nav.onAction(action.nav) || exclusive
                    || (action.nav != rotpa.core.nav.NavAction.CANCEL && screens.current().holdsNavKeys()));
        }
        if (exclusive && !action.worksOverOverlay()) {
            return true;
        }
        if (hotSeatCovered() && !coverKey(action.id)) {
            return false; // a glance or map key would read the covered game
        }
        if (!action.isAvailable()) {
            // Every mod key is scoped: where it does not apply it is not
            // claimed, and the game gets the key as if the mod were absent,
            // except under an overlay of the mod's own, which keeps every key.
            return exclusive;
        }
        try {
            action.perform(digit);
        } catch (Throwable t) {
            ModLog.error("key " + action.id + " failed", t);
        }
        return true;
    }

    // The keys that work on the hot-seat cover: the panel's own (navigation,
    // its controls' clicks and adjustments), the buffers and the key help.
    private static boolean coverKey(String id) {
        return id.equals("help") || id.startsWith("buffer.") || id.startsWith("click.") || id.startsWith("adjust.");
    }

    private boolean typed(char c) {
        if (!state.enabled() || hotSeatCovered() || !inGameWindow() || focusedTextField() != null) {
            return false;
        }
        if (!screens.ownsKeyboard() || c == KeyEvent.CHAR_UNDEFINED || Character.isISOControl(c)) {
            return false;
        }
        // Type-ahead belongs to screens that own every key (the mod's own
        // overlays and pure lists); elsewhere letters are the game's hotkeys.
        if (!screens.current().exclusive() || !screens.current().allowsTypeahead()) {
            return false;
        }
        nav.typeChar(c);
        return true;
    }

    /**
     * The dev driver types characters with no press before them; a typed
     * character belongs to its own press, never to the last one the mod took.
     */
    void typedWithoutPress() {
        lastPressClaimed = false;
    }

    static JTextComponent focusedTextField() {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        return owner instanceof JTextComponent && ((JTextComponent) owner).isEditable()
                ? (JTextComponent) owner : null;
    }

    private static boolean hotSeatCovered() {
        return rotp.ui.multiplayer.HotSeatDesktop.blocksNavigation();
    }

    // Separate windows (the game's list and string dialogs, the governor,
    // option boxes) are read by their own screens: a window is the mod's
    // while the top screen claims it (screens.WindowScreen); any other one
    // keeps its keys. No focused window at all (a dev-driver injection while
    // the game is in the background) counts as the game's.
    private boolean inGameWindow() {
        Window focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow();
        // A window no longer showing (the governor's, just hidden) can stay the
        // focused one until the system activates another: the game's again.
        if (focused == null || focused == rotp.Rotp.getFrame() || !focused.isShowing()) {
            return true;
        }
        rotpa.core.nav.AccessScreen top = screens.current();
        return top instanceof rotpa.module.screens.WindowScreen
                && ((rotpa.module.screens.WindowScreen) top).claims(focused);
    }
}
