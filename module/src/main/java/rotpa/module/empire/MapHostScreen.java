package rotpa.module.empire;

import java.util.ArrayList;
import java.util.List;

import rotp.model.Sprite;
import rotp.ui.BasePanel;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.map.IMapHandler;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.GameKeys;
import rotpa.module.game.GameText;
import rotpa.module.map.GalaxyMap;
import rotpa.module.map.MapHost;
import rotpa.module.map.MapHosts;
import rotpa.module.screens.GameScreen;

/**
 * A management screen built round the galaxy map (Fleets, Systems): the map
 * cursor works over its map (it is a {@link MapHost}). Its Tab stops go
 * round in screen order: the toolbar on the map's left edge, the galactic
 * map (one node, as on the main map: while it has focus the cursor keys are
 * the map's; focus starts there), then the screen's panels and buttons
 * (owner, 2026-11-30). Escape anywhere off the map comes
 * back to it; Escape on the map is the game's (it leaves the screen).
 */
abstract class MapHostScreen extends GameScreen implements MapHost {
    static final String MAP = "map";

    protected final GraphNavigator nav;
    protected final GalaxyMap map;
    private long namedTick = -1;

    MapHostScreen(Class<? extends BasePanel> type, GraphNavigator nav, GalaxyMap map) {
        super(type);
        this.nav = nav;
        this.map = map;
        MapHosts.register(this);
    }

    /** Focus is off the map (in a panel or the map controls). */
    boolean inPanels() {
        if (nav.screen() != this) {
            return false;
        }
        rotpa.core.graph.GraphNode n = nav.focusedNode();
        return n != null && !MAP.equals(n.stopKey);
    }

    IMapHandler handler() {
        return (IMapHandler) panel();
    }

    /** The map stop's label: "Galactic map" (a screen with views names the current one). */
    String stopLabel() {
        return Loc.get("ui", "map.stop");
    }

    /** Focus is landing on the map (before its readout). */
    void onMapFocus() {
    }

    /** The screen's title and state, said when it opens. */
    abstract String title();

    /** Bars that switch the screen's view (the Systems tabs): the stops between the toolbar and the map. */
    void buildBars(GraphBuilder b) {
    }

    /** The panels' graph (the stops after the map). */
    abstract void buildPanels(GraphBuilder b);

    /** The game's hot-key help label for this screen (its *_HELP_HK). */
    abstract String hotKeysLabel();

    @Override
    public String screenName() {
        namedTick = map.ticks();
        return title();
    }

    @Override
    public Object initialFocusStop() {
        return MAP;
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public boolean holdsNavKeys() {
        return inPanels();
    }

    @Override
    public void build(GraphBuilder b) {
        // The toolbar down the map's left edge, then bars that switch the view
        // (the Systems tabs), then the map, then the panels on the right (the
        // screen's own buttons last) (owner, 2026-11-30).
        rotpa.module.map.MapChrome.controls(b, mapPanel(), key());
        buildBars(b);
        b.beginStop(MAP);
        // The screen's name was said in this tick: the landing says just the cell.
        rotpa.core.graph.NodeVtable mapVt = map.mapNode(() -> namedTick == map.ticks(), this::stopLabel);
        Runnable landing = mapVt.onFocus;
        mapVt.onFocus = () -> {
            onMapFocus(); // before the landing: a targeting it starts is in the readout
            if (landing != null) {
                landing.run();
            }
        };
        b.addItem(rotpa.core.graph.ControlId.structural(rotpa.core.graph.CompositeKey.of(key(), "galactic-map")),
                mapVt);
        buildPanels(b);
    }

    @Override
    public boolean onCancel() {
        if (rotpa.module.game.DesignChoice.cancel()) {
            return true; // an open design list closes unchanged
        }
        if (inPanels()) {
            leavePanels();
            return true;
        }
        return false; // the game's: leave the screen
    }

    void leavePanels() {
        nav.focusStop(MAP); // the map's landing reads the cell
    }

    // ---- MapHost ----

    @Override
    public boolean shown() {
        return panelUncovered();
    }

    @Override
    public boolean cursorActive() {
        return nav.screen() == this && !inPanels();
    }

    @Override
    public GalaxyMapPanel mapPanel() {
        IMapHandler h = handler();
        return h == null ? null : h.map();
    }

    @Override
    public void hover(Sprite lead) {
        IMapHandler h = handler();
        if (h == null) {
            return;
        }
        h.hoveringOverSprite(lead);
        GalaxyMapPanel m = h.map();
        if (lead == null && m != null) {
            m.clearHoverSprite();
        }
        h.repaint();
    }

    @Override
    public void examine() {
        hover(null);
        nav.onAction(rotpa.core.nav.NavAction.NEXT_STOP); // Tab from the map: the next stop
    }

    /** The game's own hot keys on this screen (its help text), minus those the cursor takes over. */
    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        if (inPanels()) {
            return out;
        }
        String help = GameText.t(hotKeysLabel());
        int n = 0;
        for (String raw : help.split("(?i)<br>|<hr>")) {
            String line = raw.replaceAll("<[^>]*>", "").trim();
            int colon = line.indexOf(" : ");
            if (colon <= 0) {
                colon = line.indexOf(": ");
            }
            if (colon <= 0) {
                continue;
            }
            String keys = line.substring(0, colon).trim();
            String label = line.substring(colon + (line.startsWith(" : ", colon) ? 3 : 2)).trim();
            if (shadowed(keys) || label.isEmpty()) {
                continue;
            }
            out.add(new KeyOffer(key() + ".game." + n++, keys, label, GameKeys.chord(keys)));
        }
        return out;
    }

    // The cursor takes over the arrows, zoom and Tab; F1 is the mod's key help.
    static boolean shadowed(String keys) {
        String k = keys.toLowerCase();
        return k.startsWith("arrow") || k.contains("zoom") || k.startsWith("+") || k.startsWith("-")
                || k.startsWith("f1") || k.startsWith("mouse") || k.startsWith("alt-home") || k.startsWith("alt home")
                || k.startsWith("alt+home") || k.startsWith("tab");
    }
}
