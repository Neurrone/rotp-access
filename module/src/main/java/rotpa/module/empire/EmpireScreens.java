package rotpa.module.empire;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.ScreenManager;
import rotpa.module.map.GalaxyMap;

/**
 * The empire-management screens (phase 6): Planets, Fleets and Systems, and
 * the dialogs they open. Registered with the screen stack, and their few keys
 * with the mod's key table.
 */
public final class EmpireScreens {
    private EmpireScreens() {
    }

    private static final List<MapHostScreen> MAP_SCREENS = new ArrayList<MapHostScreen>();

    public static void register(ScreenManager screens, GraphNavigator nav, GalaxyMap map) {
        MAP_SCREENS.clear();
        SystemsScreen systems = new SystemsScreen(nav, map);
        MAP_SCREENS.add(systems);
        screens.register(systems);
        FleetsScreen fleets = new FleetsScreen(nav, map);
        MAP_SCREENS.add(fleets);
        screens.register(fleets);
        screens.register(new MassTransportsScreen(fleets));
        screens.register(new PlanetsScreen());
        screens.register(new TransferReserveScreen());
    }

    /** Shift+Tab in a map screen's panels: back to its map cursor (as on the main map). */
    public static void registerKeys(InputRegistry keys, GraphNavigator nav) {
        keys.register(InputAction.of("empire.map.back", "help.map.examine.leave")
                .bind(KeyChord.of(KeyEvent.VK_TAB, "key.tab").shift())
                .when(() -> top(nav) != null)
                .handle(d -> top(nav).leavePanels()));
    }

    // The map screen on top of the navigator with its panels open, or null.
    private static MapHostScreen top(GraphNavigator nav) {
        for (MapHostScreen s : MAP_SCREENS) {
            if (nav.screen() == s && s.inPanels()) {
                return s;
            }
        }
        return null;
    }
}
