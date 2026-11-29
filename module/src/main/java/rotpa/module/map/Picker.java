package rotpa.module.map;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;

/**
 * Enter on a cell holding several things: which one to select (the Civ V
 * picker). A list of the cell's things, read from the map each build (the
 * cursor does not move while it is open); Enter selects through the game's
 * own path, Escape closes.
 */
public final class Picker extends AccessScreen {
    private final GalaxyMap map;
    private boolean open;
    private String lead;

    Picker(GalaxyMap map) {
        this.map = map;
    }

    boolean open() {
        return open;
    }

    void show(List<Thing> things, String ended) {
        open = true;
        lead = ended;
    }

    void close() {
        open = false;
    }

    @Override
    public String key() {
        return "map-picker";
    }

    @Override
    public boolean isActive() {
        if (open && !map.mapShown() && !map.hostShown()) {
            open = false;
        }
        return open;
    }

    @Override
    public int layer() {
        return 10;
    }

    @Override
    public String screenName() {
        // No "Select which" (owner ruling 2026-11-29): the list's first
        // choice is the announcement; only what has to be said first stays.
        String name = lead;
        lead = null;
        return name;
    }

    @Override
    public boolean onCancel() {
        open = false;
        rotpa.module.Speech.say(Loc.get("ui", "map.picker.closed"));
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        MapMemory m = map.mem();
        List<Thing> here = new ArrayList<Thing>();
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            if (t.pointLike()) {
                here.add(t);
            }
        }
        for (final Thing t : here) {
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.BUTTON;
            vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> Glance.line(t), AnnouncementKinds.LABEL));
            vt.searchText = () -> Glance.name(t);
            vt.onActivate = () -> {
                open = false;
                map.selectThing(t, true);
            };
            b.addItem(ControlId.structural(CompositeKey.of("pick", t.key())), vt);
        }
    }
}
