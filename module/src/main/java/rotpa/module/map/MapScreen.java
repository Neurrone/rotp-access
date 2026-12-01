package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.game.GameSession;
import rotp.ui.main.MainUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphNode;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.GameText;

/**
 * The galaxy map's access screen: active while the main map shows with no
 * prompt over it. Its Tab stops go round in the order they stand on screen
 * (owner, 2026-11-30): the navigation bar along the bottom, the toolbar down
 * the left (its regions by Alt+Up/Down), the galactic map, the selection's
 * side panel (its card and action list, {@link Examine}), the alerts.
 *
 * <p>The galactic map is one node: while it has focus the cursor keys are
 * the map's own ({@link MapKeys}), so every key the mod does not claim
 * reaches the game; its landing reads the cursor's cell, and while
 * targeting its label is the instruction. Escape anywhere else comes back
 * to it; Escape on it with nothing to close is the game's. The screen keeps
 * its focus while another screen replaces the map (a toolbar icon opens the
 * research screen; back on the map, focus is on that icon).</p>
 */
public final class MapScreen extends AccessScreen {
    /** The galactic map's stop and its one node. */
    static final String MAP = "map";
    static final ControlId MAP_NODE = ControlId.structural("galactic-map");
    /** The side panel's first stop, on every card. */
    static final String PANEL = "info";

    private final GalaxyMap map;
    // Focus is off the map (a panel, a bar, the alerts). Set at once by a key
    // that moves focus; otherwise follows the navigator's focus each tick.
    private boolean examining;
    // A focus request not yet applied by the navigator: hold the flag till then.
    private Object requested;
    private long namedTick = -1;

    MapScreen(GalaxyMap map) {
        this.map = map;
    }

    /** Focus is not on the galactic map. */
    boolean examining() {
        return examining;
    }

    /** Focus to the side panel (on) or the galactic map (off). */
    void examine(boolean on) {
        examining = on;
        requested = on ? PANEL : MAP;
        map.nav.focusStop(requested);
    }

    /** Focus to a node of the side panel (a control an action returns to). */
    void examineAt(ControlId id) {
        examining = true;
        requested = id;
        map.nav.focusNode(id, true);
    }

    void reset() {
        examining = false;
        requested = null;
    }

    /** Per tick (GalaxyMap.tick): the flag follows where focus actually is. */
    void sync() {
        if (map.nav.screen() != this) {
            return;
        }
        GraphNode n = map.nav.focusedNode();
        if (n == null) {
            return;
        }
        if (requested != null) {
            boolean there = requested instanceof ControlId ? requested.equals(n.id) : requested.equals(n.stopKey);
            if (!there) {
                return;
            }
            requested = null;
        }
        examining = !MAP.equals(n.stopKey);
    }

    @Override
    public String key() {
        return "galaxy-map";
    }

    @Override
    public boolean isActive() {
        return map.mapShown();
    }

    @Override
    public boolean keepsStateWhileInactive() {
        return true;
    }

    @Override
    public Object initialFocusStop() {
        return MAP;
    }

    @Override
    public String screenName() {
        // Silent while a turn is being processed: the map is only a transition then.
        if (rotp.model.game.GameSession.performingTurn()) {
            return null;
        }
        namedTick = map.ticks();
        return Loc.get("ui", "screen.galaxy_map");
    }

    // The screen's name was just said: a landing on the map in the same tick
    // leaves out the stop's own name ("Galaxy map. Galactic map" says it twice).
    boolean justNamed() {
        return namedTick == map.ticks();
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public void build(GraphBuilder b) {
        MainUI main = GameMap.mainUI();
        if (main != null) {
            MapChrome.buttons(b, main);
            MapChrome.controls(b, main.map(), "main");
        }
        b.beginStop(MAP);
        b.addItem(MAP_NODE, map.mapNode());
        // A different card (an action changed it: Cancel, Send, an order card):
        // focus lands on its first item, not on the same position in it.
        String card = Examine.cardKey();
        if (examining && lastCard != null && !lastCard.equals(card) && inPanel()) {
            map.nav.focusStop(PANEL);
        }
        lastCard = card;
        Examine.panel(b, map);
        map.alerts.build(b);
    }

    // Focus is in the side panel (not a bar, the toolbar or the alerts).
    private boolean inPanel() {
        GraphNode n = map.nav.focusedNode();
        Object stop = n == null ? null : n.stopKey;
        return stop != null && !MAP.equals(stop) && !"main-buttons".equals(stop) && !"alerts".equals(stop)
                && !CompositeKey.of("main", "map-controls").equals(stop);
    }

    // The card the panel showed on the last build.
    private String lastCard;

    @Override
    public boolean onCancel() {
        if (rotpa.module.game.DesignChoice.cancel()) {
            return true; // an open design list closes unchanged
        }
        if (map.targeting() != null) {
            map.cancelTargeting(); // back to the action list
            return true;
        }
        if (examining && inPanel() && Examine.cancelOrder()) {
            rotpa.module.Speech.say(Loc.get("ui", "order.cancelled"));
            return true; // a transport or rally order closed: back to its colony
        }
        if (examining) {
            map.leaveExamine();
            return true;
        }
        return false; // the game's: its menu
    }

    /** The game's own map hotkeys that work here, in its words (MAIN_HELP_HK), minus the ones the mod shadows. */
    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        if (examining) {
            return out;
        }
        rotpa.core.nav.KeyOffer advisorRow = rotpa.module.game.GameKeys.advisor();
        if (advisorRow != null) {
            out.add(advisorRow);
        }
        String help = GameText.t("MAIN_HELP_HK");
        int n = 0;
        for (String raw : help.split("(?i)<br>|<hr>")) {
            String line = raw.replaceAll("<[^>]*>", "").trim();
            int colon = line.indexOf(" : ");
            if (colon <= 0) {
                continue;
            }
            String keys = line.substring(0, colon).trim();
            String label = line.substring(colon + 3).trim();
            if (shadowed(keys) || label.isEmpty()) {
                continue;
            }
            if (GameSession.performingTurn() && keys.equals("N")) {
                continue;
            }
            if (keys.equals("N") && GameSession.instance().isHotSeat()) {
                label = GameText.t("HOTSEAT_FINISH"); // the button's own label in hot seat (MainButtonPanel)
            }
            out.add(new KeyOffer("game." + n++, keys, label, rotpa.module.game.GameKeys.chord(keys)));
        }
        return out;
    }

    // Game hotkeys the map cursor takes over (keymap.md "Shadowed on the map cursor").
    private static boolean shadowed(String keys) {
        String k = keys.toLowerCase();
        return k.startsWith("arrow") || k.contains("zoom") || k.startsWith("+") || k.startsWith("-")
                || k.startsWith("shift 1") || k.startsWith("ctrl 1") || k.startsWith("alt 1")
                || k.startsWith("shift+1") || k.startsWith("ctrl+1") || k.startsWith("alt+1")
                || k.startsWith("alt-home") || k.startsWith("alt home") || k.startsWith("alt+home")
                || k.startsWith("f1") || k.startsWith("mouse") || k.startsWith("escape");
    }
}
