package rotpa.module.diplo;

import rotpa.core.buffers.EventLog;
import rotpa.core.nav.ScreenManager;

/**
 * Phase 7's screens (diplomacy and espionage): the Races screen with its tabs
 * and dialogs, every diplomatic exchange, the council, GNN, the espionage and
 * sabotage prompts and the spy report. Registered once at module load.
 */
public final class DiploScreens {
    private DiploScreens() {
    }

    public static void register(ScreenManager screens, EventLog events) {
        Game.install(events);
        screens.register(new DiplomaticMessageScreen());
        screens.register(new GnnScreen());
        screens.register(new CouncilScreen());
        screens.register(new SabotageScreen());
        screens.register(new EspionageMissionScreen());
        screens.register(new SpyReportScreen());
        screens.register(new RacesScreen());
        screens.register(new RacesDialogs.Diplomats());
        screens.register(new RacesDialogs.Spies());
        screens.register(new RacesDialogs.SetColor());
        screens.register(new RacesDialogs.ShipRename());
        screens.register(new StringDialogScreen());
    }
}
