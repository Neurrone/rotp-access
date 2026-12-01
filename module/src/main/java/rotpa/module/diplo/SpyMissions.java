package rotpa.module.diplo;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.SpyNetwork;
import rotpa.module.game.CycleChoice;

/**
 * A spy network's orders as a dropdown: the game's three missions in the
 * order its right arrow cycles them (SpyNetwork.nextMission: Hide, Espionage,
 * Sabotage), named as it names them (missionName); choosing steps the
 * game's own arrow.
 */
final class SpyMissions {
    private static final List<String> KEYS = Arrays.asList("SPY_HIDE", "SPY_ESPIONAGE", "SPY_SABOTAGE");

    private SpyMissions() {
    }

    static CycleChoice.Source<String> source(final Supplier<SpyNetwork> spies, final Runnable nextArrow) {
        return new CycleChoice.Source<String>() {
            @Override
            public List<String> choices() {
                return KEYS;
            }

            @Override
            public String current() {
                SpyNetwork s = spies.get();
                if (s == null) {
                    return null;
                }
                String shown = s.missionName();
                for (String k : KEYS) {
                    if (Game.t(k).equals(shown)) {
                        return k;
                    }
                }
                return null;
            }

            @Override
            public boolean step() {
                nextArrow.run();
                return true;
            }

            @Override
            public String name(String key) {
                return Game.t(key);
            }
        };
    }
}
