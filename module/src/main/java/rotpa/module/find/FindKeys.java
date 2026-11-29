package rotpa.module.find;

import java.awt.event.KeyEvent;

import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.map.GalaxyMap;

/**
 * Find, Ctrl+Shift+F (keymap.md; on the map an approved override of the
 * game's backwards flag colour, which stays in the system action list). On
 * the map cursor it searches the scanner's things by name and opens the
 * results as the scanner's "Search results" category; on any other screen it
 * searches that screen's controls. Registered after the map keys: the map
 * cursor's Find is the first whose context holds there.
 */
public final class FindKeys {
    private FindKeys() {
    }

    public static void register(InputRegistry keys, final GalaxyMap map) {
        keys.register(InputAction.of("map.find", "help.map.find")
                .bind(KeyChord.of(KeyEvent.VK_F, "key.f").ctrl().shift())
                .when(map::cursorActive)
                .handle(d -> FindPrompt.start(map::find)));
        keys.register(InputAction.of("nav.find", "help.nav.find")
                .bind(KeyChord.of(KeyEvent.VK_F, "key.f").ctrl().shift())
                .when(() -> map.nav.screen() != null && map.nav.focusedNode() != null)
                .handle(d -> FindPrompt.start(q -> {
                    if (map.nav.find(q) == 0) {
                        Speech.say(Loc.get("ui", "find.none", "query", q));
                    }
                })));
    }
}
