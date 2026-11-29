package rotpa.module.diplo;

import java.awt.Color;

import rotpa.core.loc.Loc;

/**
 * Names for the empire colours, which the game draws but never names: the
 * nearest of the colours MOO1GameOptions.randomizeColors defines (its source
 * comments name them), spoken through the mod's own strings.
 */
final class ColorNames {
    private ColorNames() {
    }

    private static final int[][] RGB = {
            {237, 28, 36}, {0, 166, 81}, {247, 229, 60}, {9, 131, 214}, {255, 127, 0}, {145, 51, 188},
            {0, 255, 255}, {255, 0, 255}, {132, 57, 20}, {255, 255, 255}, {0, 255, 0}, {128, 128, 128},
            {220, 160, 220}, {160, 220, 250}, {170, 255, 195}, {128, 128, 0}};
    private static final String[] KEYS = {"red", "green", "yellow", "blue", "orange", "purple", "aqua",
            "fuchsia", "brown", "white", "lime", "grey", "plum", "light_blue", "mint", "olive"};

    static String name(Color c) {
        if (c == null) {
            return "";
        }
        int best = 0;
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < RGB.length; i++) {
            long dr = c.getRed() - RGB[i][0];
            long dg = c.getGreen() - RGB[i][1];
            long db = c.getBlue() - RGB[i][2];
            long d = dr * dr + dg * dg + db * db;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return Loc.get("ui", "color." + KEYS[best]);
    }
}
