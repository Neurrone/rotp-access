package rotpa.core.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import rotpa.contracts.speech.TextFilter;

/**
 * The game's HTML help texts (an option's guide and full help, a dialog's
 * label) as lines for a review buffer: one line per block the game lays out
 * on its own line, markup and entities gone. The game also writes entities
 * without their semicolon ("&amp;emsp ") and uses definition lists for its
 * modifier help; both are normalised before {@link TextFilter} cleans the
 * rest. Blank lines are dropped.
 */
public final class HtmlLines {
    private HtmlLines() {
    }

    // "&emsp " / "&nbsp:" with no semicolon: the game's own shorthand.
    private static final Pattern BARE_ENTITY = Pattern.compile("&(emsp|ensp|nbsp|thinsp)(?![;a-zA-Z])");
    // Block ends TextFilter does not break on.
    private static final Pattern BLOCK_END = Pattern.compile("(?i)</(dt|dd|dl|td|th|table)\\s*>");

    public static List<String> lines(String html) {
        List<String> out = new ArrayList<String>();
        if (html == null || html.isEmpty()) {
            return out;
        }
        String s = BARE_ENTITY.matcher(html).replaceAll(" ");
        s = BLOCK_END.matcher(s).replaceAll("<br>");
        for (String line : TextFilter.clean(s).split("\n")) {
            String t = line.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    /** The text on one line: the lines joined with a space. */
    public static String flat(String html) {
        return String.join(" ", lines(html));
    }
}
