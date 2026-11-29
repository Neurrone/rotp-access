package rotpa.module.design;

import rotpa.core.nav.ScreenManager;

/** The ship design screens: the design screen, its component pickers, the create and scrap dialogs. */
public final class DesignScreens {
    private DesignScreens() {
    }

    public static void register(ScreenManager screens, rotpa.core.nav.GraphNavigator nav) {
        screens.register(new DesignScreen(nav));
        screens.register(new PickerScreen());
        screens.register(new ConfirmScreens.Create());
        screens.register(new ConfirmScreens.Scrap());
    }
}
