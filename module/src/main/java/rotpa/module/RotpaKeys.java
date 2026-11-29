package rotpa.module;

import java.awt.event.KeyEvent;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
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

    static InputRegistry build(HelpScreen help, Buffers buffers, SpeechPipeline speech) {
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

        keys.register(InputAction.nav(NavAction.ACTIVATE, "help.nav.ACTIVATE")
                .bind(KeyChord.of(KeyEvent.VK_ENTER, "key.enter")));
        keys.register(InputAction.nav(NavAction.SECONDARY, "help.nav.SECONDARY")
                .bind(KeyChord.of(KeyEvent.VK_BACK_SLASH, "key.backslash")));
        keys.register(InputAction.nav(NavAction.UP, "help.nav.UP").bind(KeyChord.of(KeyEvent.VK_UP, "key.up")));
        keys.register(InputAction.nav(NavAction.DOWN, "help.nav.DOWN").bind(KeyChord.of(KeyEvent.VK_DOWN, "key.down")));
        keys.register(InputAction.nav(NavAction.LEFT, "help.nav.LEFT").bind(KeyChord.of(KeyEvent.VK_LEFT, "key.left")));
        keys.register(InputAction.nav(NavAction.RIGHT, "help.nav.RIGHT")
                .bind(KeyChord.of(KeyEvent.VK_RIGHT, "key.right")));
        keys.register(InputAction.nav(NavAction.NEXT_STOP, "help.nav.NEXT_STOP")
                .bind(KeyChord.of(KeyEvent.VK_TAB, "key.tab")));
        keys.register(InputAction.nav(NavAction.PREV_STOP, "help.nav.PREV_STOP")
                .bind(KeyChord.of(KeyEvent.VK_TAB, "key.tab").shift()));
        keys.register(InputAction.nav(NavAction.HOME, "help.nav.HOME").bind(KeyChord.of(KeyEvent.VK_HOME, "key.home")));
        keys.register(InputAction.nav(NavAction.END, "help.nav.END").bind(KeyChord.of(KeyEvent.VK_END, "key.end")));
        keys.register(InputAction.nav(NavAction.REGION_PREV, "help.nav.REGION_PREV")
                .bind(KeyChord.of(KeyEvent.VK_UP, "key.up").alt()));
        keys.register(InputAction.nav(NavAction.REGION_NEXT, "help.nav.REGION_NEXT")
                .bind(KeyChord.of(KeyEvent.VK_DOWN, "key.down").alt()));
        keys.register(InputAction.nav(NavAction.CANCEL, "help.nav.CANCEL")
                .bind(KeyChord.of(KeyEvent.VK_ESCAPE, "key.escape")).unlisted());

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

    /** The main-row digit's index (0 for "1", 9 for "0"), or -1. The numpad stays the game's. */
    static int digitOf(int keycode) {
        if (keycode >= KeyEvent.VK_1 && keycode <= KeyEvent.VK_9) {
            return keycode - KeyEvent.VK_1;
        }
        return keycode == KeyEvent.VK_0 ? 9 : -1;
    }
}
