package rotpa.module.tech;

import rotpa.core.nav.ScreenManager;

/** The research screens: allocation, the choose-research prompt, the tech news prompt. */
public final class TechScreens {
    private TechScreens() {
    }

    // This generation's research screen, for its keys.
    private static AllocateScreen allocate;

    public static void register(ScreenManager screens) {
        allocate = new AllocateScreen();
        screens.register(allocate);
        screens.register(new SelectTechScreen());
        screens.register(new DiscoverScreen());
    }

    /**
     * G, H and I on a tech of the research screen open the game's info panel
     * for that tech, as its right click does (owner-approved override of the
     * game's G/H/I, which pick the tech under the system pointer, which the
     * mod does not move).
     */
    public static void registerKeys(final rotpa.core.input.InputRegistry keys,
            final rotpa.core.nav.GraphNavigator nav) {
        final AllocateScreen screen = allocate;
        keys.register(rotpa.core.input.InputAction.of("tech.info", "help.tech.info")
                .bind(rotpa.core.input.KeyChord.of(java.awt.event.KeyEvent.VK_G, "key.g"))
                .alias(rotpa.core.input.KeyChord.of(java.awt.event.KeyEvent.VK_H, "key.h"))
                .alias(rotpa.core.input.KeyChord.of(java.awt.event.KeyEvent.VK_I, "key.i"))
                .when(() -> screen != null && nav.screen() == screen
                        && nav.focusedSubject() instanceof rotp.model.tech.Tech
                        && nav.focusedNode().vtable.onSecondary != null)
                .handle(d -> nav.focusedNode().vtable.onSecondary.run()));
    }
}
