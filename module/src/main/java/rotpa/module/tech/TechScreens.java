package rotpa.module.tech;

import rotpa.core.nav.ScreenManager;

/** The research screens: allocation, the choose-research prompt, the tech news prompt. */
public final class TechScreens {
    private TechScreens() {
    }

    public static void register(ScreenManager screens) {
        screens.register(new AllocateScreen());
        screens.register(new SelectTechScreen());
        screens.register(new DiscoverScreen());
    }
}
