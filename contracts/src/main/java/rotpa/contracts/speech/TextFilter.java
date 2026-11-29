package rotpa.contracts.speech;

/**
 * Cleans ROTP's markup out of text before it is spoken. The game's labels and
 * help texts are partly HTML (they feed Swing's HTML rendering and the VIP
 * console): line tags ({@code <br>}, {@code <hr>}, {@code <li>}, {@code <p>},
 * headings) become line breaks, every other tag ({@code <b>}, {@code <i>},
 * {@code <font ...>}, {@code <center>}) is dropped, and character entities
 * ({@code &amp;}, {@code &emsp;}, {@code &#8226;}) are decoded. Whitespace runs
 * collapse; line breaks survive as single newlines.
 */
public final class TextFilter {
    private TextFilter() {
    }

    public static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length());
        int i = 0;
        int n = raw.length();
        while (i < n) {
            char c = raw.charAt(i);
            if (c == '<') {
                int close = raw.indexOf('>', i + 1);
                // A tag closes within a short span and starts with a letter or
                // '/'; anything else ("a < b") is prose and survives.
                if (close > i + 1 && close - i <= 80 && isTagStart(raw.charAt(i + 1))) {
                    String name = tagName(raw.substring(i + 1, close));
                    if (isLineTag(name)) {
                        out.append('\n');
                    }
                    i = close + 1;
                    continue;
                }
            } else if (c == '&') {
                int semi = raw.indexOf(';', i + 1);
                if (semi > i + 1 && semi - i <= 10) {
                    String entity = decode(raw.substring(i + 1, semi));
                    if (entity != null) {
                        out.append(entity);
                        i = semi + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return collapseWhitespace(out.toString());
    }

    private static boolean isTagStart(char c) {
        return Character.isLetter(c) || c == '/' || c == '!';
    }

    private static String tagName(String inner) {
        int start = inner.startsWith("/") ? 1 : 0;
        int end = start;
        while (end < inner.length() && Character.isLetterOrDigit(inner.charAt(end))) {
            end++;
        }
        return inner.substring(start, end).toLowerCase();
    }

    private static boolean isLineTag(String name) {
        switch (name) {
            case "br":
            case "hr":
            case "p":
            case "li":
            case "ul":
            case "ol":
            case "div":
            case "tr":
            case "h1":
            case "h2":
            case "h3":
            case "h4":
                return true;
            default:
                return false;
        }
    }

    private static String decode(String entity) {
        if (entity.startsWith("#")) {
            try {
                int code = entity.length() > 1 && (entity.charAt(1) == 'x' || entity.charAt(1) == 'X')
                        ? Integer.parseInt(entity.substring(2), 16)
                        : Integer.parseInt(entity.substring(1));
                return code == 8226 ? " " : new String(Character.toChars(code));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        switch (entity) {
            case "amp":
                return "&";
            case "lt":
                return "<";
            case "gt":
                return ">";
            case "quot":
                return "\"";
            case "apos":
                return "'";
            case "nbsp":
            case "emsp":
            case "ensp":
            case "thinsp":
                return " ";
            case "bull":
                return " ";
            case "mdash":
                return "—";
            case "ndash":
                return "–";
            default:
                return null;
        }
    }

    private static String collapseWhitespace(String s) {
        StringBuilder out = new StringBuilder(s.length());
        boolean pendingSpace = false;
        boolean pendingNewline = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r') {
                pendingNewline = true;
            } else if (Character.isWhitespace(c) || c == ' ') {
                pendingSpace = true;
            } else {
                if (out.length() > 0) {
                    if (pendingNewline) {
                        out.append('\n');
                    } else if (pendingSpace) {
                        out.append(' ');
                    }
                }
                pendingSpace = false;
                pendingNewline = false;
                out.append(c);
            }
        }
        return out.toString();
    }
}
