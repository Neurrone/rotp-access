package rotpa.module.game;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import rotpa.core.nav.KeyOffer;

/**
 * A screen's hot-key list as the game writes it (its {@code *_HELP_HK}
 * label, the text its Shift+F1 shows), as key-help rows: one per
 * "keys : what they do" line, in the game's own words. A line naming one
 * chord runs it from the key help; a range ("1-0", "B / F") is listed with
 * nothing single to run. Lines for keys the mod takes over on that screen are
 * left out by the caller's filter.
 */
public final class HelpHotkeys {
    private HelpHotkeys() {
    }

    /** The rows of the label; skip(keys) leaves a line out (keys as the game writes them). */
    public static List<KeyOffer> offers(String labelKey, String idPrefix, Predicate<String> skip) {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        String help = GameText.t(labelKey);
        if (help == null) {
            return out;
        }
        int n = 0;
        for (String raw : help.split("(?i)<br\\s*/?>|<hr>|\n")) {
            String line = raw.replaceAll("<[^>]*>", "").replace("&nbsp;", " ").trim();
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String keys = line.substring(0, colon).trim();
            String label = line.substring(colon + 1).trim();
            if (keys.isEmpty() || label.isEmpty() || keys.length() > 24 || keys.toUpperCase().startsWith("HOTKEYS")) {
                continue;
            }
            if (skip != null && skip.test(keys)) {
                continue;
            }
            out.add(new KeyOffer(idPrefix + "." + n++, keys, label, GameKeys.chord(keys)));
        }
        return out;
    }

    /** The keys the mod's own key help replaces everywhere: F1 (the mod's help). */
    public static boolean modHelpKey(String keys) {
        String k = keys.trim().toLowerCase();
        return k.equals("f1");
    }
}
