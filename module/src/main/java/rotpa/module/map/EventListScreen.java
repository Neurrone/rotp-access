package rotpa.module.map;

import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;

/**
 * The event log as a list (Ctrl+Alt+E on the game screen; owner,
 * 2026-12-02): the log's lines oldest first, focus on the latest, a region
 * per turn named by its header ("Turn 82"). A line with a place in it (its
 * first "(x, y)", where it happened) is a button: Enter closes the list,
 * moves the map cursor to that cell and puts focus on the galactic map,
 * which reads it. Escape closes the list where it was opened. Nothing is
 * kept here: each build reads the log afresh.
 */
public final class EventListScreen extends AccessScreen {
    private static final Pattern COORDS = Pattern.compile("\\((-?\\d+), (-?\\d+)\\)");

    /** Its key (rebindable), for the navigation bar's button label. */
    static rotpa.core.input.InputAction key;

    /** The list of the module now loaded, for the navigation bar's button. */
    static EventListScreen live;

    private final GalaxyMap map;
    private final Supplier<List<String>> lines;
    private boolean open;

    EventListScreen(GalaxyMap map, Supplier<List<String>> lines) {
        this.map = map;
        this.lines = lines;
        live = this;
    }

    /** The navigation bar's button: "Event log, Ctrl+Alt+E" (the keys as bound now). */
    static String buttonLabel() {
        String keys = key == null ? "" : key.keysDisplay();
        return keys.isEmpty() ? Loc.get("ui", "eventlist.title")
                : Loc.get("ui", "eventlist.button", "keys", keys);
    }

    /** Ctrl+Alt+E: open the list (or close it). */
    public void toggle() {
        open = !open;
    }

    @Override
    public String key() {
        return "event-list";
    }

    @Override
    public boolean isActive() {
        if (open && !GameMap.inGame()) {
            open = false; // the game went away under it
        }
        return open;
    }

    @Override
    public int layer() {
        return 55; // over the game's screens, under the key help
    }

    @Override
    public String screenName() {
        return Loc.get("ui", "eventlist.title");
    }

    @Override
    public boolean exclusive() {
        return true;
    }

    @Override
    public boolean onCancel() {
        open = false;
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        List<String> all = lines.get();
        b.beginStop("events");
        if (all.isEmpty()) {
            b.addItem(ControlId.structural(CompositeKey.of(key(), "none")),
                    GameControls.text(() -> Loc.get("ui", "eventlist.empty")));
            return;
        }
        Pattern head = headPattern();
        boolean inTurn = false;
        ControlId last = null;
        for (int i = 0; i < all.size(); i++) {
            final String line = all.get(i);
            Matcher h = head.matcher(line);
            if (h.matches()) {
                if (inTurn) {
                    b.popContext();
                }
                final String turn = h.group(1);
                b.setRegion(CompositeKey.of(key(), "turn", i));
                b.pushContext(CompositeKey.of(key(), "turn", i), () -> turn);
                inTurn = true;
                continue;
            }
            ControlId id = ControlId.structural(CompositeKey.of(key(), "line", i));
            Matcher m = COORDS.matcher(line);
            NodeVtable vt;
            if (m.find()) {
                final int east = Integer.parseInt(m.group(1));
                final int north = Integer.parseInt(m.group(2));
                vt = GameControls.button(() -> line, null, null);
                vt.onActivate = () -> {
                    // The game screen comes back unannounced: the cell it lands on is all that is said.
                    map.nav.quietNextLanding();
                    open = false;
                    map.showCell(east, north);
                };
            } else {
                vt = GameControls.text(() -> line);
            }
            b.addItem(id, vt);
            last = id;
        }
        if (inTurn) {
            b.popContext();
        }
        if (last != null) {
            b.setStart(last);
        }
    }

    // A turn's header line as TurnWatch keeps it ("Turn 7:"), the turn's words as group 1.
    private static Pattern headPattern() {
        String mark = "\u0001";
        String turn = GameText.t("MAIN_TURN_DISPLAY", mark);
        String line = Loc.get("ui", "turn.log.head", "turn", turn);
        int at = line.indexOf(mark);
        if (at < 0) {
            return Pattern.compile("(?!)"); // a locale without the number: no regions
        }
        int tAt = turn.indexOf(mark);
        // The game writes "Turn  81" (two spaces): any spacing before the number.
        String tail = line.substring(at + mark.length());
        return Pattern.compile(Pattern.quote(line.substring(0, at - tAt)) + "("
                + Pattern.quote(turn.substring(0, tAt).trim()) + "\\s*\\d+"
                + Pattern.quote(turn.substring(tAt + mark.length())) + ")"
                + Pattern.quote(tail.substring(turn.length() - tAt - mark.length())));
    }
}
