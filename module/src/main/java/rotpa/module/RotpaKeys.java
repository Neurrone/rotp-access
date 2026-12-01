package rotpa.module;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.NavAction;
import rotpa.module.screens.HelpScreen;

/**
 * The mod's key table: every key of our own, bound here and nowhere else
 * (docs/keymap.md is the authority; docs/decisions.md records the approved
 * overrides of game keys). {@link RotpaInput} resolves presses through it, the
 * key help reads labels and spoken chords from it, and the dev driver drives
 * it. Keycodes are AWT's ({@link KeyEvent}). Chords match their modifiers
 * exactly, so a modified game chord the table does not name stays the game's.
 *
 * <p>Context rule: a key states where it applies with {@code .when(...)}; the
 * navigator keys apply only while an access screen owns the keyboard. Where a
 * key does not apply it is not claimed at all and reaches the game as if the
 * mod were absent ({@code yieldsToGame}), because every mod key is scoped.</p>
 */
final class RotpaKeys {
    private RotpaKeys() {
    }

    static final int TOGGLE_CODE = KeyEvent.VK_M;

    static InputRegistry build(HelpScreen help, Buffers buffers, GraphNavigator nav, SpeechPipeline speech) {
        InputRegistry keys = new InputRegistry();

        // The mod on/off chord is resolved by RotpaInput before the table
        // (it answers even with the mod off); it is listed here for the help.
        keys.register(InputAction.of("mod.toggle", "help.mod.toggle")
                .bind(KeyChord.of(TOGGLE_CODE, "key.m").ctrl().shift())
                .overOverlay()
                .handle(d -> { }));

        keys.register(InputAction.of("help", "help.title")
                .bind(KeyChord.of(KeyEvent.VK_F1, "key.f1"))
                .overOverlay().unlisted()
                .handle(d -> help.toggle()));

        // The main menu's PageUp / PageDown, with any modifiers, switch the
        // game's Command Console on and off (GameUI.keyPressed ->
        // IDebugOptions.showVIPPanel). The mod does not support the console
        // (plan.md), so they are claimed there and do nothing.
        InputAction console = InputAction.of("menu.console", "help.menu.console").unlisted().fixed().overOverlay()
                .when(() -> rotpa.module.screens.GameScreen.shownPanel() instanceof rotp.ui.game.GameUI)
                .handle(d -> { });
        for (int code : new int[] {KeyEvent.VK_PAGE_UP, KeyEvent.VK_PAGE_DOWN}) {
            String name = code == KeyEvent.VK_PAGE_UP ? "key.page_up" : "key.page_down";
            console.bind(KeyChord.of(code, name));
            for (int mods : MODIFIER_SETS) {
                console.bind(withMods(KeyChord.of(code, name), mods));
            }
        }
        keys.register(console);

        // The mouse-button keys (owner's scheme): Enter = left, Delete =
        // middle, Backslash = right click on the focused control, each with
        // whatever Ctrl/Shift/Alt is held forwarded. They answer only where an
        // access screen has a focused control that takes that click.
        clickKeys(keys, nav, "click.left", 1, KeyEvent.VK_ENTER, "key.enter");
        clickKeys(keys, nav, "click.middle", 2, KeyEvent.VK_DELETE, "key.delete");
        clickKeys(keys, nav, "click.right", 3, KeyEvent.VK_BACK_SLASH, "key.backslash");
        keys.register(InputAction.nav(NavAction.UP, "help.nav.UP").bind(KeyChord.of(KeyEvent.VK_UP, "key.up")));
        keys.register(InputAction.nav(NavAction.DOWN, "help.nav.DOWN").bind(KeyChord.of(KeyEvent.VK_DOWN, "key.down")));
        keys.register(InputAction.nav(NavAction.LEFT, "help.nav.LEFT").bind(KeyChord.of(KeyEvent.VK_LEFT, "key.left")));
        keys.register(InputAction.nav(NavAction.RIGHT, "help.nav.RIGHT")
                .bind(KeyChord.of(KeyEvent.VK_RIGHT, "key.right")));
        keys.register(InputAction.nav(NavAction.NEXT_STOP, "help.nav.NEXT_STOP")
                .bind(KeyChord.of(KeyEvent.VK_TAB, "key.tab")));
        keys.register(InputAction.nav(NavAction.PREV_STOP, "help.nav.PREV_STOP")
                .bind(KeyChord.of(KeyEvent.VK_TAB, "key.tab").shift()));
        // The large slider step (keymap: Shift+Left/Right), only on a control that adjusts.
        keys.register(InputAction.of("adjust.large.down", "help.adjust.large.down")
                .bind(KeyChord.of(KeyEvent.VK_LEFT, "key.left").shift())
                .when(nav::wouldAdjust)
                .handle(d -> nav.adjust(-1, true)));
        keys.register(InputAction.of("adjust.large.up", "help.adjust.large.up")
                .bind(KeyChord.of(KeyEvent.VK_RIGHT, "key.right").shift())
                .when(nav::wouldAdjust)
                .handle(d -> nav.adjust(1, true)));
        keys.register(InputAction.nav(NavAction.HOME, "help.nav.HOME").bind(KeyChord.of(KeyEvent.VK_HOME, "key.home")));
        keys.register(InputAction.nav(NavAction.END, "help.nav.END").bind(KeyChord.of(KeyEvent.VK_END, "key.end")));
        keys.register(InputAction.nav(NavAction.REGION_PREV, "help.nav.REGION_PREV")
                .bind(KeyChord.of(KeyEvent.VK_UP, "key.up").alt()));
        keys.register(InputAction.nav(NavAction.REGION_NEXT, "help.nav.REGION_NEXT")
                .bind(KeyChord.of(KeyEvent.VK_DOWN, "key.down").alt()));
        keys.register(InputAction.nav(NavAction.CANCEL, "help.nav.CANCEL")
                .bind(KeyChord.of(KeyEvent.VK_ESCAPE, "key.escape")).unlisted());

        // The in-game glances (in-game screens only; elsewhere the keys are the game's).
        keys.register(InputAction.of("glance.turn", "help.glance.turn")
                .bind(KeyChord.of(KeyEvent.VK_K, "key.k").ctrl())
                .when(Glances::inGame)
                .handle(d -> speech.speak(Glances.turn(), true)));
        keys.register(InputAction.of("glance.treasury", "help.glance.treasury")
                .bind(KeyChord.of(KeyEvent.VK_B, "key.b").ctrl())
                .when(Glances::inGame)
                .handle(d -> speech.speak(Glances.treasury(), true)));
        keys.register(InputAction.of("glance.research", "help.glance.research")
                .bind(KeyChord.of(KeyEvent.VK_PERIOD, "key.period").ctrl())
                .when(Glances::inGame)
                .handle(d -> speech.speak(Glances.research(), true)));

        // Review buffers, everywhere (they only read, so also over an overlay).
        keys.register(InputAction.of("buffer.next", "help.buffer.next")
                .bind(KeyChord.of(KeyEvent.VK_RIGHT, "key.right").ctrl())
                .overOverlay()
                .handle(d -> buffers.controls.nextBuffer()));
        keys.register(InputAction.of("buffer.prev", "help.buffer.prev")
                .bind(KeyChord.of(KeyEvent.VK_LEFT, "key.left").ctrl())
                .overOverlay()
                .handle(d -> buffers.controls.previousBuffer()));
        keys.register(InputAction.of("buffer.line.prev", "help.buffer.line.prev")
                .bind(KeyChord.of(KeyEvent.VK_UP, "key.up").ctrl())
                .overOverlay()
                .handle(d -> buffers.step(-1, speech)));
        keys.register(InputAction.of("buffer.line.next", "help.buffer.line.next")
                .bind(KeyChord.of(KeyEvent.VK_DOWN, "key.down").ctrl())
                .overOverlay()
                .handle(d -> buffers.step(1, speech)));
        keys.register(InputAction.of("buffer.first", "help.buffer.first")
                .bind(KeyChord.of(KeyEvent.VK_HOME, "key.home").ctrl())
                .overOverlay()
                .handle(d -> buffers.edge(true, speech)));
        keys.register(InputAction.of("buffer.last", "help.buffer.last")
                .bind(KeyChord.of(KeyEvent.VK_END, "key.end").ctrl())
                .overOverlay()
                .handle(d -> buffers.edge(false, speech)));
        return keys;
    }

    private static final int[] MODIFIER_SETS = {
            InputEvent.SHIFT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, InputEvent.ALT_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
            InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
    };

    // One listed action for the plain key, one unlisted for every modified
    // chord of it (the control's usage hint says which of those do something).
    private static void clickKeys(InputRegistry keys, GraphNavigator nav, String id, int button, int code,
            String name) {
        // Over the mod's own overlays too: the click goes to whatever control
        // is focused, which on an overlay is the overlay's (the F1 help's rows).
        keys.register(InputAction.of(id, "help." + id)
                .bind(KeyChord.of(code, name))
                .overOverlay()
                .when(() -> nav.wouldClick(button, 0))
                .handle(d -> nav.click(button, 0)));
        InputAction modified = InputAction.of(id + ".modified", "help." + id).unlisted().overOverlay()
                .when(() -> nav.wouldClick(button, RotpaInput.pressModifiers()))
                .handle(d -> nav.click(button, RotpaInput.pressModifiers()));
        for (int mods : MODIFIER_SETS) {
            modified.bind(withMods(KeyChord.of(code, name), mods));
        }
        keys.register(modified);
    }

    private static KeyChord withMods(KeyChord chord, int mods) {
        if ((mods & InputEvent.SHIFT_DOWN_MASK) != 0) {
            chord = chord.shift();
        }
        if ((mods & InputEvent.CTRL_DOWN_MASK) != 0) {
            chord = chord.ctrl();
        }
        if ((mods & InputEvent.ALT_DOWN_MASK) != 0) {
            chord = chord.alt();
        }
        return chord;
    }

    /** The main-row digit's index (0 for "1", 9 for "0"), or -1. The numpad stays the game's. */
    static int digitOf(int keycode) {
        if (keycode >= KeyEvent.VK_1 && keycode <= KeyEvent.VK_9) {
            return keycode - KeyEvent.VK_1;
        }
        return keycode == KeyEvent.VK_0 ? 9 : -1;
    }
}
