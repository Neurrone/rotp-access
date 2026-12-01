package rotpa.module.empire;

import java.util.ArrayList;
import java.util.List;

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
        rotpa.module.game.DesignChoice.install(nav);
        SystemsScreen systems = new SystemsScreen(nav, map);
        MAP_SCREENS.add(systems);
        screens.register(systems);
        FleetsScreen fleets = new FleetsScreen(nav, map);
        MAP_SCREENS.add(fleets);
        screens.register(fleets);
        FleetsScreen.current = fleets;
        screens.register(new MassTransportsScreen(fleets));
        screens.register(new PlanetsScreen());
        screens.register(new TransferReserveScreen());
    }

    /** The empire screens' keys (the Fleets map's box select). */
    public static void registerKeys(rotpa.core.input.InputRegistry keys) {
        if (FleetsScreen.current != null) {
            FleetsScreen.registerKeys(keys, FleetsScreen.current);
        }
    }
}
