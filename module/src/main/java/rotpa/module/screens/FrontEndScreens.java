package rotpa.module.screens;

import rotpa.core.nav.ScreenManager;

/**
 * The front end's screens outside the main menu (plan.md 3.1): species
 * setup, the hot-seat roster, load and save, the restart picker, the race intro and the error
 * screens. One registration point, so the module's wiring names them once.
 */
public final class FrontEndScreens {
    private FrontEndScreens() {
    }

    public static void register(ScreenManager screens, rotpa.core.nav.GraphNavigator nav) {
        screens.register(new SetupRaceScreen(nav));
        screens.register(new LoadGameScreen());
        screens.register(new SaveGameScreen());
        screens.register(new RestartEmpireScreen());
        screens.register(new HotSeatSetupScreen());
        screens.register(new RaceIntroScreen());
        screens.register(new ErrorScreens.Report());
        screens.register(new ErrorScreens.Dialog());
        screens.register(new ErrorScreens.MapWarning());
    }
}
