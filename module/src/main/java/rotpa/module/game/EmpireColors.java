package rotpa.module.game;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;

/**
 * Names for the empire colours, which the game shows only as colour squares
 * (it has no words for them). Keyed by the colour itself, as the game's table
 * defines it (MOO1GameOptions.randomizeColors, whose comments name them), so a
 * reordered table still reads right; a colour the table does not know is
 * logged and read by its components.
 */
public final class EmpireColors {
    private EmpireColors() {
    }

    private static final Map<Integer, String> NAMES = new HashMap<Integer, String>();

    static {
        put(237, 28, 36, "red");
        put(0, 166, 81, "green");
        put(247, 229, 60, "yellow");
        put(9, 131, 214, "blue");
        put(255, 127, 0, "orange");
        put(145, 51, 188, "purple");
        put(0, 255, 255, "aqua");
        put(255, 0, 255, "fuchsia");
        put(132, 57, 20, "brown");
        put(255, 255, 255, "white");
        put(0, 255, 0, "lime");
        put(128, 128, 128, "grey");
        put(220, 160, 220, "plum");
        put(160, 220, 250, "light_blue");
        put(170, 255, 195, "mint");
        put(128, 128, 0, "olive");
    }

    private static void put(int r, int g, int b, String key) {
        NAMES.put(new Color(r, g, b).getRGB() & 0xFFFFFF, key);
    }

    public static String name(Color c) {
        if (c == null) {
            return Loc.get("ui", "state.unavailable");
        }
        String key = NAMES.get(c.getRGB() & 0xFFFFFF);
        if (key == null) {
            ModLog.info("empire colour with no name: " + c);
            return Loc.get("ui", "color.rgb", "r", c.getRed(), "g", c.getGreen(), "b", c.getBlue());
        }
        return Loc.get("ui", "color." + key);
    }
}
