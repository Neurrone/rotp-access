package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.game.GameSession;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.GameText;

/**
 * The galaxy map's access screen: active while the main map shows with no
 * prompt over it. On the map cursor its graph is empty (the cursor keys are
 * the map's own, {@link MapKeys}), so every key the mod does not claim
 * reaches the game. Examining the selection (Tab) fills the graph with the
 * side panel and the action list ({@link Examine}); Shift+Tab or Escape goes
 * back to the cursor, and Escape with nothing to close is the game's.
 */
public final class MapScreen extends AccessScreen {
    private final GalaxyMap map;
    private boolean examining;

    MapScreen(GalaxyMap map) {
        this.map = map;
    }

    boolean examining() {
        return examining;
    }

    void examine(boolean on) {
        examining = on;
    }

    void reset() {
        examining = false;
    }

    @Override
    public String key() {
        return "galaxy-map";
    }

    @Override
    public boolean isActive() {
        boolean shown = map.mapShown();
        if (!shown) {
            examining = false;
        }
        return shown;
    }

    @Override
    public String screenName() {
        // Silent while a turn is being processed: the map is only a transition then.
        return rotp.model.game.GameSession.performingTurn() ? null : Loc.get("ui", "screen.galaxy_map");
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public void build(GraphBuilder b) {
        if (examining) {
            // A different card (an action changed it: Cancel, Send, an order card):
            // focus lands on its first item, not on the same position in it.
            String card = Examine.cardKey();
            if (lastCard != null && !lastCard.equals(card)) {
                map.nav.focusStop("info");
            }
            lastCard = card;
            Examine.build(b, map);
        } else {
            lastCard = null;
        }
    }

    // The card the panel showed on the last build while examining.
    private String lastCard;

    @Override
    public boolean onCancel() {
        if (map.targeting() != null) {
            map.cancelTargeting(); // back to the action list
            return true;
        }
        if (examining && Examine.cancelOrder()) {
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
