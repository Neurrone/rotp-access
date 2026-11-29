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
import rotpa.module.Speech;
import rotpa.module.game.GameKeys;
import rotpa.module.game.GameText;
import rotpa.module.map.GalaxyMap;
import rotpa.module.map.MapHost;
import rotpa.module.map.MapHosts;
import rotpa.module.screens.GameScreen;

/**
 * A management screen built round the galaxy map (Fleets, Systems): the map
 * cursor works over its map (it is a {@link MapHost}), and Tab goes into its
 * panels as Tab on the main map examines the selection. In the panels the
 * screen's controls are a graph; Shift+Tab or Escape go back to the cursor,
 * and Escape on the cursor is the game's (it leaves the screen).
 */
abstract class MapHostScreen extends GameScreen implements MapHost {
    protected final GraphNavigator nav;
    protected final GalaxyMap map;
    private boolean inPanels;

    MapHostScreen(Class<? extends BasePanel> type, GraphNavigator nav, GalaxyMap map) {
        super(type);
        this.nav = nav;
        this.map = map;
        MapHosts.register(this);
    }

    boolean inPanels() {
        return inPanels;
    }

    IMapHandler handler() {
        return (IMapHandler) panel();
    }

    /** The screen's title and state, said when it opens and before the cursor's glance. */
    abstract String title();

    /** The panels' graph (Tab from the cursor). */
    abstract void buildPanels(GraphBuilder b);

    /** The game's hot-key help label for this screen (its *_HELP_HK). */
    abstract String hotKeysLabel();

    @Override
    public boolean isActive() {
        boolean active = super.isActive();
        if (!active) {
            inPanels = false;
        }
        return active;
    }

    @Override
    public String screenName() {
        if (inPanels) {
            return title();
        }
        return Loc.get("ui", "empire.map_title", "title", title(), "glance", map.cursorGlance());
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public boolean holdsNavKeys() {
        return inPanels;
    }

    @Override
    public void build(GraphBuilder b) {
        if (inPanels) {
            buildPanels(b);
            rotpa.module.map.MapChrome.controls(b, mapPanel(), key());
        }
    }

    @Override
    public boolean onCancel() {
        if (inPanels) {
            leavePanels();
            return true;
        }
        return false; // the game's: leave the screen
    }

    void leavePanels() {
        inPanels = false;
        nav.blur();
        Speech.say(Loc.get("ui", "map.then", "first", Loc.get("ui", "map.back_to_map"), "then",
                map.cursorGlance()));
    }

    // ---- MapHost ----

    @Override
    public boolean shown() {
        return panelUncovered();
    }

    @Override
    public boolean cursorActive() {
        return nav.screen() == this && !inPanels;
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
        nav.blur();
        inPanels = true;
    }

    /** The game's own hot keys on this screen (its help text), minus those the cursor takes over. */
    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        if (inPanels) {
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
