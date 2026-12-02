package rotpa.module.map;

import java.awt.event.KeyEvent;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.map.Heading;

/**
 * The galaxy map's keys (docs/keymap.md "Galaxy map"), in the mod's one key
 * table. Each is scoped: the cursor keys apply only while the map cursor has
 * the keys (the map shows with no prompt, nothing is examined and no picker
 * is open), so the same chords stay the navigator's in the side panel and the
 * game's everywhere else. The overrides of game bindings here are the ones
 * docs/decisions.md approves: arrows and main-row Plus/Minus (pan and zoom,
 * which the cursor drives), Tab (destination cycling), Alt+Home (auto flag on
 * all systems, kept in the system action list), the bookmark digits (slider
 * and flag-loop chords), Shift+Q/W/E/A/D (letters that ignore Shift).
 */
public final class MapKeys {
    private MapKeys() {
    }

    public static void register(InputRegistry keys, final GalaxyMap map) {
        BooleanSupplier cursor = map::cursorActive;
        // The event log as a list, from anywhere on the game screen (owner, 2026-12-02).
        // Claimed throughout a game: the game takes Ctrl+Alt+E as Alt+E (move
        // every rally point to the selected system), which a press meant for
        // the list must never do, e.g. with a dropdown open over the map.
        // Elsewhere it does nothing, silently (owner, 2026-12-02).
        InputAction list = InputAction.of("map.event_list", "help.map.event_list")
                .bind(KeyChord.of(KeyEvent.VK_E, "key.e").ctrl().alt()).when(GameMap::inGame).handle(d -> {
                    if (map.mapShown() && map.nav.screen() == map.screen()) {
                        map.eventList().toggle();
                    }
                });
        keys.register(list);
        EventListScreen.key = list; // the navigation bar's Event log button names its keys

        on(keys, "map.up", KeyChord.of(KeyEvent.VK_UP, "key.up"), cursor, d -> map.move(Heading.NORTH));
        on(keys, "map.down", KeyChord.of(KeyEvent.VK_DOWN, "key.down"), cursor, d -> map.move(Heading.SOUTH));
        on(keys, "map.left", KeyChord.of(KeyEvent.VK_LEFT, "key.left"), cursor, d -> map.move(Heading.WEST));
        on(keys, "map.right", KeyChord.of(KeyEvent.VK_RIGHT, "key.right"), cursor, d -> map.move(Heading.EAST));
        on(keys, "map.sweep.north", KeyChord.of(KeyEvent.VK_UP, "key.up").shift(), cursor,
                d -> map.sweep(Heading.NORTH));
        on(keys, "map.sweep.south", KeyChord.of(KeyEvent.VK_DOWN, "key.down").shift(), cursor,
                d -> map.sweep(Heading.SOUTH));
        on(keys, "map.sweep.west", KeyChord.of(KeyEvent.VK_LEFT, "key.left").shift(), cursor,
                d -> map.sweep(Heading.WEST));
        on(keys, "map.sweep.east", KeyChord.of(KeyEvent.VK_RIGHT, "key.right").shift(), cursor,
                d -> map.sweep(Heading.EAST));
        on(keys, "map.origin", KeyChord.of(KeyEvent.VK_LEFT, "key.left").alt(), cursor, d -> map.endpoint(false));
        on(keys, "map.destination", KeyChord.of(KeyEvent.VK_RIGHT, "key.right").alt(), cursor,
                d -> map.endpoint(true));
        // Main-row Plus (= with or without Shift, or a layout's own Plus key); the numpad stays the game's.
        keys.register(InputAction.of("map.size.larger", "help.map.size.larger")
                .bind(KeyChord.of(KeyEvent.VK_EQUALS, "key.plus"))
                .alias(KeyChord.of(KeyEvent.VK_EQUALS, "key.plus").shift())
                .alias(KeyChord.of(KeyEvent.VK_PLUS, "key.plus"))
                .alias(KeyChord.of(KeyEvent.VK_PLUS, "key.plus").shift())
                .when(cursor).handle(d -> map.cellSize(true)));
        on(keys, "map.size.smaller", KeyChord.of(KeyEvent.VK_MINUS, "key.minus"), cursor, d -> map.cellSize(false));
        on(keys, "map.select", KeyChord.of(KeyEvent.VK_ENTER, "key.enter"), cursor, d -> map.select());
        on(keys, "map.examine", KeyChord.of(KeyEvent.VK_TAB, "key.tab"), cursor, d -> map.examine());
        // Targeting only (approved override of the game's Space, "next idle fleet", there).
        on(keys, "map.target.preview", KeyChord.of(KeyEvent.VK_SPACE, "key.space"),
                () -> map.cursorActive() && map.targeting() != null, d -> map.previewTarget());
        on(keys, "map.selection.speak", KeyChord.of(KeyEvent.VK_SLASH, "key.slash"), cursor,
                d -> map.speakSelection());
        on(keys, "map.selection.jump", KeyChord.of(KeyEvent.VK_SLASH, "key.slash").ctrl(), cursor,
                d -> map.jumpToSelection());
        on(keys, "map.capital", KeyChord.of(KeyEvent.VK_C, "key.c").ctrl(), cursor, d -> map.capital());
        on(keys, "map.coords", KeyChord.of(KeyEvent.VK_C, "key.c").shift(), cursor, d -> map.coordinates());
        on(keys, "map.back", KeyChord.of(KeyEvent.VK_BACK_SPACE, "key.backspace"), cursor, d -> map.back());
        keys.register(InputAction.of("map.bookmark.set", "help.map.bookmark.set")
                .bind(KeyChord.digits().shift()).when(cursor).handle(d -> map.setBookmark(d)));
        keys.register(InputAction.of("map.bookmark.jump", "help.map.bookmark.jump")
                .bind(KeyChord.digits().ctrl()).when(cursor).handle(d -> map.jumpToBookmark(d)));
        keys.register(InputAction.of("map.bookmark.where", "help.map.bookmark.where")
                .bind(KeyChord.digits().alt()).when(cursor).handle(d -> map.bookmarkDistance(d)));

        on(keys, "map.scan.category.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").ctrl(), cursor,
                d -> map.scanCategory(-1));
        on(keys, "map.scan.category.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").ctrl(), cursor,
                d -> map.scanCategory(1));
        on(keys, "map.scan.sub.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").ctrl().shift(), cursor,
                d -> map.scanSubcategory(-1));
        on(keys, "map.scan.sub.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").ctrl().shift(), cursor,
                d -> map.scanSubcategory(1));
        on(keys, "map.scan.item.prev", KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").alt(), cursor,
                d -> map.scanItem(-1));
        on(keys, "map.scan.item.next", KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").alt(), cursor,
                d -> map.scanItem(1));
        on(keys, "map.scan.jump", KeyChord.of(KeyEvent.VK_HOME, "key.home").alt(), cursor, d -> map.scanJump());
        on(keys, "map.scan.distance", KeyChord.of(KeyEvent.VK_END, "key.end").alt(), cursor,
                d -> map.scanDistance());

        on(keys, "map.survey.larger", KeyChord.of(KeyEvent.VK_W, "key.w").shift(), cursor,
                d -> map.surveyRadius(true));
        on(keys, "map.survey.smaller", KeyChord.of(KeyEvent.VK_X, "key.x").shift(), cursor,
                d -> map.surveyRadius(false));
        on(keys, "map.survey.systems", KeyChord.of(KeyEvent.VK_Q, "key.q").shift(), cursor,
                d -> map.surveySystems());
        on(keys, "map.survey.own_fleets", KeyChord.of(KeyEvent.VK_A, "key.a").shift(), cursor,
                d -> map.surveyOwnFleets());
        on(keys, "map.survey.other_fleets", KeyChord.of(KeyEvent.VK_Z, "key.z").shift(), cursor,
                d -> map.surveyOtherFleets());
        on(keys, "map.survey.colonizable", KeyChord.of(KeyEvent.VK_E, "key.e").shift(), cursor,
                d -> map.surveyColonizable());
        on(keys, "map.survey.threat", KeyChord.of(KeyEvent.VK_D, "key.d").shift(), cursor,
                d -> map.surveyThreat());
    }

    private static void on(InputRegistry keys, String id, KeyChord chord, BooleanSupplier when, IntConsumer run) {
        keys.register(InputAction.of(id, "help." + id).bind(chord).when(when).handle(run));
    }
}
