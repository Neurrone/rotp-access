package rotpa.module.map;

import java.awt.event.KeyEvent;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import rotp.ui.history.HistoryUI;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.map.Heading;

/**
 * The History screen's map keys, in the mod's one key table: the galaxy map's
 * cursor keys (keymap "Galaxy map (also the Fleets, Systems and History
 * screens)"), live only while focus is on the History screen's map. The same
 * chords as the galaxy map's, scoped to the replay; the bookmarks are not
 * bound here (owner ruling: on the History screen the digits stay the game's
 * replay pace), nor the fleet surveys (the replay draws no fleets).
 */
public final class HistoryKeys {
    private HistoryKeys() {
    }

    public static void register(InputRegistry keys, final HistoryScreen screen, final HistoryMap map) {
        BooleanSupplier on = screen::cursorActive;
        on(keys, "history.up", KeyChord.of(KeyEvent.VK_UP, "key.up"), on, h -> map.move(h, Heading.NORTH));
        on(keys, "history.down", KeyChord.of(KeyEvent.VK_DOWN, "key.down"), on, h -> map.move(h, Heading.SOUTH));
        on(keys, "history.left", KeyChord.of(KeyEvent.VK_LEFT, "key.left"), on, h -> map.move(h, Heading.WEST));
        on(keys, "history.right", KeyChord.of(KeyEvent.VK_RIGHT, "key.right"), on, h -> map.move(h, Heading.EAST));
        on(keys, "history.sweep.north", KeyChord.of(KeyEvent.VK_UP, "key.up").shift(), on,
                h -> map.sweep(h, Heading.NORTH));
        on(keys, "history.sweep.south", KeyChord.of(KeyEvent.VK_DOWN, "key.down").shift(), on,
                h -> map.sweep(h, Heading.SOUTH));
        on(keys, "history.sweep.west", KeyChord.of(KeyEvent.VK_LEFT, "key.left").shift(), on,
                h -> map.sweep(h, Heading.WEST));
        on(keys, "history.sweep.east", KeyChord.of(KeyEvent.VK_RIGHT, "key.right").shift(), on,
                h -> map.sweep(h, Heading.EAST));
        keys.register(InputAction.of("history.size.larger", "help.map.size.larger")
                .bind(KeyChord.of(KeyEvent.VK_EQUALS, "key.plus"))
                .alias(KeyChord.of(KeyEvent.VK_EQUALS, "key.plus").shift())
                .alias(KeyChord.of(KeyEvent.VK_PLUS, "key.plus"))
                .alias(KeyChord.of(KeyEvent.VK_PLUS, "key.plus").shift())
                .when(on).handle(d -> run(h -> map.cellSize(h, true))));
        on(keys, "history.size.smaller", KeyChord.of(KeyEvent.VK_MINUS, "key.minus"), on,
                h -> map.cellSize(h, false));
        on(keys, "history.home", KeyChord.of(KeyEvent.VK_C, "key.c").ctrl(), on, map::home);
        on(keys, "history.coords", KeyChord.of(KeyEvent.VK_C, "key.c").shift(), on, h -> map.coordinates());
        on(keys, "history.back", KeyChord.of(KeyEvent.VK_BACK_SPACE, "key.backspace"), on, map::back);
        on(keys, "history.scan.category.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").ctrl(), on,
                h -> map.scan(h, 0, -1));
        on(keys, "history.scan.category.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").ctrl(), on,
                h -> map.scan(h, 0, 1));
        on(keys, "history.scan.sub.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").ctrl().shift(), on,
                h -> map.scan(h, 1, -1));
        on(keys, "history.scan.sub.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").ctrl().shift(), on,
                h -> map.scan(h, 1, 1));
        on(keys, "history.scan.item.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").alt(), on,
                h -> map.scan(h, 2, -1));
        on(keys, "history.scan.item.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").alt(), on,
                h -> map.scan(h, 2, 1));
        on(keys, "history.scan.jump", KeyChord.of(KeyEvent.VK_HOME, "key.home").alt(), on, map::scanJump);
        on(keys, "history.scan.distance", KeyChord.of(KeyEvent.VK_END, "key.end").alt(), on, map::scanDistance);
        on(keys, "history.survey.larger", KeyChord.of(KeyEvent.VK_W, "key.w").shift(), on,
                h -> map.surveyRadius(true));
        on(keys, "history.survey.smaller", KeyChord.of(KeyEvent.VK_X, "key.x").shift(), on,
                h -> map.surveyRadius(false));
        on(keys, "history.survey.systems", KeyChord.of(KeyEvent.VK_Q, "key.q").shift(), on, map::surveySystems);
    }

    private static void run(Consumer<HistoryUI> action) {
        HistoryUI h = HistoryMap.ui();
        if (h != null) {
            action.accept(h);
        }
    }

    // The help label is the galaxy map's for the same key ("help.map.*"), but for the home jump.
    private static void on(InputRegistry keys, String id, KeyChord chord, BooleanSupplier when,
            Consumer<HistoryUI> action) {
        String help = id.equals("history.home") ? "help.history.home" : "help.map." + id.substring("history.".length());
        keys.register(InputAction.of(id, help).bind(chord).when(when).handle(d -> run(action)));
    }
}
