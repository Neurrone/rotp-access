package rotpa.module.keys;

import java.awt.event.KeyEvent;

import rotpa.core.input.InputAction;
import rotpa.core.input.KeyChord;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;

/**
 * Rebinding a key: the settings page starts a capture for one mod key, and
 * the next key pressed (with its modifiers) is offered to it. Until a chord
 * is taken or Escape cancels, every press goes here and none reaches the
 * game or the mod's other keys; bare Shift, Ctrl and Alt are only held. A
 * refused chord says why and waits for another.
 */
public final class KeyCapture {
    private KeyCapture() {
    }

    private static InputAction target;
    private static Runnable done;

    /** Start capturing for a; after is run once it ends (taken or cancelled), to show the new value. */
    public static void start(InputAction a, Runnable after) {
        target = a;
        done = after;
        Speech.say(Loc.get("ui", "keys.capture.start", "action", Loc.get("ui", a.labelKey)));
    }

    public static boolean active() {
        return target != null;
    }

    /** End a capture without a change (the page closed). */
    public static void cancel() {
        target = null;
        done = null;
    }

    /** A key press while capturing (modifier keys never reach here). Always consumed. */
    public static void press(int code, boolean shift, boolean ctrl, boolean alt) {
        InputAction a = target;
        KeyBindings bindings = KeyBindings.get();
        if (a == null || bindings == null) {
            cancel();
            return;
        }
        if (code == KeyEvent.VK_ESCAPE && !shift && !ctrl && !alt) {
            finish(Loc.get("ui", "keys.capture.cancel", "action", Loc.get("ui", a.labelKey),
                    "chord", a.keysDisplay()));
            return;
        }
        String name = KeyNames.INSTANCE.nameKey(code);
        if (name == null || code == KeyEvent.VK_ESCAPE) {
            Speech.say(Loc.get("ui", "keys.capture.unbindable"));
            return;
        }
        KeyChord chord;
        if (a.isDigitFamily()) {
            if (!KeyNames.digit(code)) {
                Speech.say(Loc.get("ui", "keys.capture.digit"));
                return;
            }
            chord = KeyChord.digits().withModifiers(shift, ctrl, alt);
        } else {
            chord = KeyChord.of(code, name).withModifiers(shift, ctrl, alt);
        }
        String refused = bindings.offer(a, chord);
        if (refused != null) {
            Speech.say(refused);
            return;
        }
        finish(Loc.get("ui", "keys.capture.done", "action", Loc.get("ui", a.labelKey), "chord", a.keysDisplay()));
    }

    private static void finish(String line) {
        Runnable after = done;
        target = null;
        done = null;
        Speech.say(line);
        if (after != null) {
            after.run();
        }
    }
}
