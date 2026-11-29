package rotpa.module.extras;

import java.awt.Graphics;

import rotpa.contracts.ModLog;
import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.input.InputRegistry;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.ScreenManager;
import rotpa.module.map.HistoryKeys;
import rotpa.module.map.HistoryMap;
import rotpa.module.map.HistoryScreen;

/**
 * The remaining screens (plan.md phase 8): the History replay, the game-over
 * screen, the map's advice and the on-demand advisor, the DNA workshop and its
 * name editor, the governor's window and the colony view. One registration
 * point, one tick and one paint hook, so the module's wiring names them once.
 */
public final class Extras {
    private Extras() {
    }

    private static HistoryMap history;
    private static HistoryScreen historyScreen;
    private static AdvisorWatch advisor;
    private static boolean tickFailed;

    public static void install(ScreenManager screens, InputRegistry keys, GraphNavigator nav, SpeechPipeline speech) {
        history = new HistoryMap(speech);
        historyScreen = new HistoryScreen(history, nav);
        screens.register(historyScreen);
        HistoryKeys.register(keys, historyScreen, history);
        screens.register(new GameOverScreen());
        screens.register(new AdviceScreen());
        screens.register(new ColonyViewScreen());
        screens.register(new DnaWorkshopScreen(nav));
        screens.register(new NameEditorScreen(nav));
        screens.register(new GovernorScreen(nav));
        advisor = new AdvisorWatch();
    }

    /** Per tick, on the EDT. */
    public static void tick() {
        try {
            historyScreen.tick();
            advisor.tick();
        } catch (Throwable t) {
            if (!tickFailed) {
                tickFailed = true; // once: ticks run every frame
                ModLog.error("phase 8 screens tick failed", t);
            }
        }
    }

    /** The governor's window for the coverage check, while it shows with the keyboard; else null. */
    public static javax.swing.JFrame coverageFrame() {
        return GovernorScreen.frame();
    }

    /** The paint hook (GalaxyMapPanel.paintComponent's end): the History cursor's outline. */
    public static void paint(String where, Object component, Graphics g) {
        if ("rotp.ui.main.GalaxyMapPanel".equals(where) && history != null) {
            history.paint(component, g);
        }
    }
}
