package rotpa.module.map;

import rotpa.core.map.ScannerCategory;

import rotpa.core.map.ScannerSearch;

import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.game.GameSession;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.MapOverlayNone;
import rotp.model.Sprite;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.buffers.EventLog;
import rotpa.core.loc.Loc;
import rotpa.core.map.Compass;
import rotpa.core.map.Grid;
import rotpa.core.map.Heading;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapExtent;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;
import rotpa.core.map.Scanner;
import rotpa.core.map.ScannerCursor;
import rotpa.core.map.Surveyor;
import rotpa.core.map.Sweep;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.game.GameText;
import rotpa.module.settings.Events;

/**
 * The galaxy map (MainUI with no prompt up): the map cursor over 1-ly cells,
 * its glance, sweeps, jumps, bookmarks, scanner and surveyor, the selection
 * through the game's own paths, examining the selection (its side panel and
 * action list, {@link MapScreen}), the turn's start and end with the turn
 * summary, the map alerts and the titles of the prompts the mod does not
 * read yet. Everything is read from the game when it is said; what is kept
 * is the cursor (in the player's {@link MapMemory}) and the sweep, scanner
 * and surveyor positions, which are positions, not game state.
 */
public final class GalaxyMap {
    private final Supplier<MapMemory> memory;
    private final SpeechPipeline speech;
    private final EventLog events;
    public final GraphNavigator nav;
    final MapScreen screen;
    final Picker picker;
    private final TurnWatch turns;
    final Alerts alerts;

    private final Sweep sweep = new Sweep();
    private final Scanner scanner = new Scanner();
    private final Surveyor surveyor = new Surveyor();

    private Object game; // the Galaxy the positions belong to
    private int seat = Integer.MIN_VALUE; // the empire whose map it is (hot seat: the seat)
    private boolean backSet;
    private int backEast;
    private int backNorth;
    private String lastInRange;
    // Whether the cursor's cell touches a nebula, as of the last move (null: unknown).
    private List<rotp.model.galaxy.Nebula> lastInNebula;
    private Sprite lastSelection;
    private boolean selectionSynced;
    private boolean wasActive;
    private Object lastOverlay;
    private Targeting targeting; // the order waiting for a destination, or null

    public GalaxyMap(Supplier<MapMemory> memory, SpeechPipeline speech, EventLog events, GraphNavigator nav) {
        this.memory = memory;
        this.speech = speech;
        this.events = events;
        this.nav = nav;
        this.screen = new MapScreen(this);
        this.picker = new Picker(this);
        this.turns = new TurnWatch(events);
        this.alerts = new Alerts(this, events);
        current = this;
    }

    // The module's one map (a reload makes a new one).
    private static GalaxyMap current;

    static GalaxyMap current() {
        return current;
    }

    public MapScreen screen() {
        return screen;
    }

    private final EventListScreen eventList = new EventListScreen(this, this::events);

    /** The event log as a list (Ctrl+Alt+E). */
    public EventListScreen eventList() {
        return eventList;
    }

    // A cell the event list asked for, applied once the map's screen is back.
    private int[] showPending;

    /** The event list's Enter: the cursor to this cell and focus on the galactic map, which reads it. */
    // An order's read-back: all of it spoken; only an order the game applied
    // kept in the log, without the sweep's ending (navigation, not an event).
    private void orderResult(String ended, Targeting.Result r, boolean keep) {
        events.announce(Events.RESULT, join(ended, r.text()), true);
        if (keep && r.ok()) {
            events.keep(Events.RESULT, r.text());
        }
    }

    void showCell(int east, int north) {
        showPending = new int[] {east, north};
    }

    // Applied per tick once the map's own screen is current again.
    private void showPendingCell(boolean active) {
        if (showPending == null || !active || nav.screen() != screen) {
            return;
        }
        int[] c = showPending;
        showPending = null;
        String ended = endSweep();
        jumpTo(c[0], c[1], true);
        if (screen.examining()) {
            screen.examine(false); // the galactic map's landing reads the cell
        } else {
            speech.speak(join(ended, landed()), true);
        }
    }

    public Picker picker() {
        return picker;
    }

    // ---- contexts ----

    /** The main map shows with no prompt over it (the map screen's context). */
    boolean mapShown() {
        if (!GameMap.inGame()) {
            return false;
        }
        MainUI main = GameMap.mainUI();
        return main != null && main.isShowing() && rotp.ui.RotPUI.instance().glassPane() == null
                && main.glassPane() == null && main.overlay() instanceof MapOverlayNone;
    }

    /** The map cursor has the keys: the map shows, nothing examined, no picker open. */
    public boolean cursorActive() {
        // The map screen must be the one on top: an overlay of the mod's own
        // (the key help) leaves the map shown underneath, and its keys are
        // the overlay's.
        if (picker.open()) {
            return false;
        }
        MapHost host = MapHosts.shown();
        if (host != null) {
            return host.cursorActive();
        }
        return mapShown() && nav.screen() == screen && !screen.examining();
    }

    /** Another screen's map the cursor works on is showing ({@link MapHost}). */
    boolean hostShown() {
        return MapHosts.shown() != null;
    }

    MapMemory mem() {
        return memory.get();
    }

    // ---- per frame ----

    /**
     * The turn watch, per tick, before the screens: "Turn processing"
     * interrupts speech, so it must come before a prompt the same tick opens
     * (a short turn puts up its first report within one tick), not cut it off.
     */
    public void turnTick() {
        if (GameMap.inGame()) {
            turns.tick();
        }
    }

    /** Per tick, on the EDT. */
    public void tick() {
        if (!GameMap.inGame()) {
            game = null;
            wasActive = false;
            return;
        }
        Object g = GameMap.galaxy();
        // A hot-seat hand-off is a new player at the map: the seat's own cursor
        // (its MapMemory), and no sweep, scanner or targeting of the seat before.
        int pid = GameMap.player() == null ? Integer.MIN_VALUE : GameMap.player().id;
        if (g != game || pid != seat) {
            seat = pid;
            newGame(g);
        }
        alerts.tick();
        prompts();
        boolean active = mapShown();
        // Targeting ends when its actor is gone (another selection, a turn
        // starting, another screen), before the cursor follows a new selection:
        // the landing then reads the cell without the ended order's travel time.
        boolean targetEnded = false;
        if (targeting != null) {
            // A host's order (a Fleets screen pane) lives on the host's map;
            // it ends silently when its pane closes (its button said why).
            boolean host = targeting.host();
            boolean live = host ? targeting.actorPresent() : active && targeting.actorPresent();
            if (GameSession.performingTurn() || !live) {
                endTargeting();
                targetEnded = !host;
            }
        }
        if (active && !GameSession.performingTurn()) {
            followSelection();
        }
        if (targetEnded) {
            speech.speak(Loc.get("ui", "target.ended"), false);
        }
        ticks++;
        screen.sync();
        showPendingCell(active);
        // Back on the map, the galactic map's landing reads the cursor. Not
        // while a turn is being processed (owner ruling 2026-11-29: the map
        // shown between a prompt and a battle is a transition, not read, and
        // the landing is silent then); said once the turn is done.
        if (active && GameSession.performingTurn()) {
            glancePending = true;
        }
        if (!active) {
            glancePending = false;
        } else if (glancePending && cursorActive() && !GameSession.performingTurn()) {
            glancePending = false;
            speech.speak(glanceHere(), false);
        }
        wasActive = active;
    }

    private boolean glancePending;
    private long ticks;

    /** Pump ticks seen (MapScreen tells a landing in the tick its name was said). */
    public long ticks() {
        return ticks;
    }

    /**
     * The galactic map's node (MapScreen's map stop): "Galactic map" (while
     * targeting, the instruction instead) and the cursor's cell, read on
     * landing as a cursor move reads it (scrolled into view, the game's hover,
     * a range or nebula change since the cell was last read). Its buffer
     * lines are the cell's things, one per line, then the coordinates.
     */
    NodeVtable mapNode() {
        return mapNode(screen::justNamed);
    }

    /**
     * The galactic map's node on any screen whose map the cursor drives (the
     * main map, a MapHost's); justNamed: the screen's name was just said, so
     * the landing leaves out the stop's own name.
     */
    public NodeVtable mapNode(java.util.function.BooleanSupplier justNamed) {
        return mapNode(justNamed, () -> Loc.get("ui", "map.stop"));
    }

    /** As {@link #mapNode(java.util.function.BooleanSupplier)}, with the stop's own label (a host's view). */
    public NodeVtable mapNode(java.util.function.BooleanSupplier justNamed,
            java.util.function.Supplier<String> stopLabel) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(NodeAnnouncement.kinded(() -> {
            if (GameSession.performingTurn()) {
                return null;
            }
            if (targeting != null) {
                return targeting.instruction();
            }
            return justNamed.getAsBoolean() ? null : stopLabel.get();
        }, AnnouncementKinds.LABEL));
        // The stop's name orients a landing but says nothing about the cell: not
        // in the buffer. While targeting the label is the instruction, which is
        // (the node is rebuilt each render, so this follows targeting).
        parts.get(parts.size() - 1).spokenOnly = targeting == null;
        parts.add(NodeAnnouncement.kinded(() -> {
            if (GameSession.performingTurn()) {
                return null;
            }
            String t = landing;
            landing = null;
            return t != null ? t : cellGlance();
        }, AnnouncementKinds.VALUE).spokenOnly()); // the buffer has the cell line by line (details)
        vt.announcements = parts;
        vt.details = this::cellLines;
        MapMemory cell = mem();
        vt.subject = Arrays.asList("cell", cell.east, cell.north, cell.size); // the buffer starts over on a move
        vt.onFocus = () -> {
            if (!GameSession.performingTurn() && (mapShown() || hostShown())) {
                landing = landed();
                followPending = false;
            }
        };
        // Passive: landing on the map does not hover the cell (only Enter changes the side panel).
        vt.hotspot = new rotpa.module.game.Hotspot(GameMap.mapPanel(), this::cursorRect).passive();
        return vt;
    }

    // What the landing read (landed(), taken once by the readout).
    private String landing;

    // The cursor cell on the main map, in its own coordinates.
    private java.awt.Rectangle cursorRect() {
        rotp.ui.main.GalaxyMapPanel p = GameMap.mapPanel(); // the map the cursor is on
        if (p == null) {
            return null;
        }
        MapMemory m = mem();
        float[] box = GameMap.box(GameMap.frame(), m.east, m.north, m.size);
        int x0 = p.mapX(box[0]);
        int y0 = p.mapY(box[1]);
        return new java.awt.Rectangle(x0, y0, Math.max(6, p.mapX(box[2]) - x0), Math.max(6, p.mapY(box[3]) - y0));
    }

    // The cell's things for the review buffer: one line each, then its coordinates.
    private List<String> cellLines() {
        MapMemory m = mem();
        List<String> out = new ArrayList<String>();
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            out.add(Glance.line(t));
        }
        String routes = Routes.cellPart(m.east, m.north, m.size);
        if (routes != null) {
            out.add(routes);
        }
        out.add(Glance.coords(m.east, m.north));
        return out;
    }

    private void newGame(Object g) {
        game = g;
        sweep.end();
        scanner.forget();
        findQuery = null; // a search of the last game is not a category of this one
        surveyor.reset();
        backSet = false;
        lastInRange = null;
        lastInNebula = null;
        followPending = false;
        selectionSynced = false;
        lastOverlay = null;
        screen.reset();
        picker.close();
        targeting = null;
        wasActive = false; // a new game or seat at the map: its cursor is said when the map shows
        MapMemory m = mem();
        if (!m.placed) {
            m.placed = true;
            m.east = 0;
            m.north = 0; // the homeworld
            m.size = Grid.DEFAULT_SIZE;
        }
        m.size = Grid.clamp(m.size);
        lastInRange = rangeHere();
        lastInNebula = nebulaHere();
        ModLog.info("map: cursor at " + m.east + "," + m.north + " size " + m.size);
    }

    // The game moved the selection (its F-key cycling, a click, a panel's
    // wheel): the cursor follows and says where it landed.
    private void followSelection() {
        MainUI main = GameMap.mainUI();
        Sprite s = main.clickedSprite();
        if (!selectionSynced) {
            selectionSynced = true;
            lastSelection = s;
            return;
        }
        if (s == lastSelection) {
            return;
        }
        lastSelection = s;
        if (!(s instanceof StarSystem || s instanceof Ship)) {
            return;
        }
        IMappedObject o = (IMappedObject) s;
        String ended = endSweep(); // the cursor leaves the sweep's stop
        if (screen.examining()) {
            // The panel shows and reads the new selection; the cursor moves there
            // at once, silently, and its cell (with any range or nebula change) is
            // read when the player leaves the panel (leaveExamine).
            MapFrame f = GameMap.frame();
            jumpTo(GameMap.cellEast(f, o.x()), GameMap.cellNorth(f, o.y()), true);
            MapView.keepVisible(f, mem().east, mem().north, mem().size);
            followPending = true;
            return;
        }
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, o.x()), GameMap.cellNorth(f, o.y()), true);
        // landed(): a range or nebula change from the cell before is said here too (owner ruling).
        speech.speak(join(ended, landed()), true);
    }

    /** The mod changed the selection itself: no follow announcement. */
    void selectionMade() {
        lastSelection = GameMap.mainUI() == null ? null : GameMap.mainUI().clickedSprite();
        selectionSynced = true;
        followPending = false; // the mod's own selection: at the cursor already
    }

    // A prompt over the map the mod does not read yet: at least its title, so
    // the player knows the turn waits on it.
    private void prompts() {
        MainUI main = GameMap.mainUI();
        Object overlay = main == null ? null : main.overlay();
        if (overlay == lastOverlay) {
            return;
        }
        lastOverlay = overlay;
        if (overlay == null || overlay instanceof MapOverlayNone || PromptScreens.reads(overlay)) {
            return; // nothing up, or a prompt a screen of its own reads out
        }
        String title = Prompts.title(overlay);
        if (title != null) {
            events.say(Events.NOTICE, title, true);
        }
    }

    /** Game events the host queued (alerts). */
    public void gameEvent(rotpa.contracts.GameEvent e) {
        alerts.gameEvent(e);
    }

    public void paint(String where, Object component, Graphics g) {
        if (!"rotp.ui.main.GalaxyMapPanel".equals(where) || !GameMap.inGame() || !(mapShown() || hostShown())) {
            return;
        }
        MapMemory m = mem();
        MapView.paint(component, g, GameMap.frame(), m.east, m.north, m.size);
    }

    // ---- the cursor ----

    /** The cursor cell's glance (for a host screen announcing its map). */
    public String cursorGlance() {
        return glanceHere();
    }

    // The cell alone, without the targeting instruction (the map node's label says that).
    private String cellGlance() {
        MapMemory m = mem();
        // Targeting's travel turns go before the coordinates, which end every cell (owner ruling).
        List<String> extra = new ArrayList<String>();
        String target = targetPart();
        if (target != null) {
            extra.add(target);
        }
        String routes = Routes.cellPart(m.east, m.north, m.size); // the drawn lines through the cell
        if (routes != null) {
            extra.add(routes);
        }
        return Glance.cell(GameMap.index(), m.east, m.north, m.size, extra, mixedBands());
    }

    String glanceHere() {
        String glance = cellGlance();
        if (targeting != null) {
            // The map's label while targeting: the instruction, whenever focus comes back to the map.
            glance = Loc.get("ui", "map.then", "first", targeting.instruction(), "then", glance);
        }
        return glance;
    }

    private List<rotp.model.galaxy.Nebula> nebulaHere() {
        MapMemory m = mem();
        float[] box = GameMap.box(GameMap.frame(), m.east, m.north, m.size);
        return GameMap.nebulaeIn(box[0], box[1], box[2], box[3]);
    }

    // The cell's range words: the fleet's own range (two states) while
    // targeting, else the map's three drawn bands (owner ruling 2026-12-01);
    // null where no range applies. Taken per object (owner rulings
    // 2026-12-01): the cell's band is its first object's (the star, else the
    // fleet, transport or monster nearest the centre), an empty cell's its
    // centre point's.
    private String rangeHere() {
        MapMemory m = mem();
        MapFrame f = GameMap.frame();
        float x = (float) f.gameX(m.east);
        float y = (float) f.gameY(m.north);
        return rangeOf(GameMap.rangeObject(m.east, m.north, m.size, x, y), x, y);
    }

    // One object's band (a star: the game's own test for it, as its side
    // panel); null o: the point x, y.
    private String rangeOf(IMappedObject o, float x, float y) {
        if (o != null) {
            x = o.x();
            y = o.y();
        }
        if (targeting == null && o instanceof StarSystem) {
            return GameMap.rangeWord((StarSystem) o);
        }
        if (targeting != null) {
            Boolean in = targeting.inRange(x, y); // the actor's own range; null: the order has none
            return in == null ? null : GameText.t(in ? "MAIN_IN_RANGE_DESC" : "MAIN_OUT_OF_RANGE_DESC");
        }
        return GameMap.rangeWord(x, y);
    }

    // The per-object bands of the cursor's cell (owner ruling 2026-12-01):
    // empty unless its objects fall in different bands (only with ships in
    // transit); then the first object's band and every object's whose band
    // differs from it, keyed by the object. Single cells only.
    private Map<Object, String> mixedBands() {
        MapMemory m = mem();
        MapFrame f = GameMap.frame();
        float x = (float) f.gameX(m.east);
        float y = (float) f.gameY(m.north);
        Map<Object, String> out = new HashMap<Object, String>();
        if (m.size > 1) {
            return out; // a larger cell is a summary of counts, not one line per object
        }
        IMappedObject first = GameMap.rangeObject(m.east, m.north, m.size, x, y);
        if (first == null) {
            return out;
        }
        String cell = rangeOf(first, x, y);
        if (cell == null) {
            return out;
        }
        for (Object o : GameMap.rangeObjects(m.east, m.north, m.size)) {
            String band = rangeOf((IMappedObject) o, x, y);
            if (band != null && !band.equals(cell)) {
                out.put(o, band);
            }
        }
        if (!out.isEmpty()) {
            out.put(first, cell);
        }
        return out;
    }

    // In targeting: the cell's valid destinations with their travel turns.
    private String targetPart() {
        if (targeting == null) {
            return null;
        }
        MapMemory m = mem();
        List<String> parts = new ArrayList<String>();
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            if (t.kind() != Thing.Kind.SYSTEM) {
                continue;
            }
            String part = targeting.glancePart((StarSystem) t.ref());
            if (part != null) {
                parts.add(m.size <= 1 ? part : Loc.get("ui", "target.named", "name", Glance.name(t), "part", part));
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    // The cursor is on a new cell: scroll, hover, and the range word if it crossed.
    private String landed() {
        MapMemory m = mem();
        MapFrame f = GameMap.frame();
        MapIndex index = GameMap.index();
        MapView.keepVisible(f, m.east, m.north, m.size);
        MapView.hover(previewLead());
        // Travel turns and the range word go before the coordinates, which end every cell (owner ruling).
        List<String> extra = new ArrayList<String>();
        String target = targetPart();
        if (target != null) {
            extra.add(target);
        }
        String routes = Routes.cellPart(m.east, m.north, m.size); // the drawn lines through the cell
        if (routes != null) {
            extra.add(routes);
        }
        String range = rangeHere();
        Map<Object, String> bands = mixedBands();
        // A mixed cell says its band after its first object already.
        if (range != null && lastInRange != null && !lastInRange.equals(range) && bands.isEmpty()) {
            extra.add(range);
        }
        lastInRange = range;
        // A nebula is an area: crossing its edge is said, as the range words are
        // (owner ruling 2026-11-29); after the range word when both change.
        // Each nebula by the name the map draws on it (owner ruling 2026-12-01).
        List<rotp.model.galaxy.Nebula> nebulae = nebulaHere();
        extra.addAll(GameMap.nebulaCrossings(lastInNebula, nebulae));
        lastInNebula = nebulae;
        return Glance.cell(index, m.east, m.north, m.size, extra, bands);
    }

    /** Puts the cursor on a cell; a jump remembers where it was for Backspace. */
    void jumpTo(int east, int north, boolean jump) {
        MapMemory m = mem();
        if (jump && (m.east != east || m.north != north)) {
            backSet = true;
            backEast = m.east;
            backNorth = m.north;
        }
        // The cell is centred where the jump lands; moves tile from there.
        m.east = east;
        m.north = north;
    }

    private String endSweep() {
        return sweep.end() ? Sweep.endedText() : null;
    }

    private static String join(String first, String then) {
        if (first == null || first.isEmpty()) {
            return then;
        }
        return Loc.get("ui", "map.then", "first", first, "then", then);
    }

    /** Arrows: one cell. */
    public void move(Heading h) {
        MapMemory m = mem();
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        MapExtent extent = GameMap.extent(f);
        int e = Grid.step(m.east, m.size, h.dx);
        int n = Grid.step(m.north, m.size, h.dy);
        if (!extent.touches(e, n, m.size)) {
            speech.speak(join(ended, Loc.get("ui", "map.edge")), true);
            return;
        }
        m.east = e;
        m.north = n;
        speech.speak(join(ended, landed()), true);
    }

    /** Shift+arrows: the sweep. */
    public void sweep(Heading h) {
        MapMemory m = mem();
        MapIndex index = GameMap.index();
        Predicate<MapEntity> points = Thing::pointLike;
        int fromE = m.east;
        int fromN = m.north;
        String fromName = startPoint(index, fromE, fromN, m.size);
        Sweep.Result r = sweep.press(h, m.east, m.north, m.size, index, points);
        switch (r.outcome()) {
            case NOTHING:
                speech.speak(Sweep.nothingText(h, fromName), true);
                return;
            case CANCELLED:
                // A perpendicular Shift+arrow ends the sweep where it is (owner, 2026-11-30).
                speech.speak(Sweep.endedText(), true);
                return;
            case RETURNED:
                // Back past the first stop: the anchor, and the sweep is over (owner, 2026-11-30).
                m.east = r.anchorEast();
                m.north = r.anchorNorth();
                backSet = false;
                speech.speak(join(Sweep.endedText(), landed()), true);
                return;
            case AT_LAST:
                // Owner ruling: the last stop stays put and speaks as a step does.
                speech.speak(Loc.get("ui", "map.sweep.step", "position", Sweep.stepText(r),
                        "glance", glanceHere()), true);
                return;
            default:
                break;
        }
        boolean starting = r.outcome() == Sweep.Outcome.STARTED;
        if (starting) {
            backSet = true;
            backEast = fromE;
            backNorth = fromN;
        }
        m.east = r.stop().cellEast();
        m.north = r.stop().cellNorth();
        String glance = landed();
        String step = Loc.get("ui", "map.sweep.step", "position", Sweep.stepText(r), "glance", glance);
        String line = starting ? Loc.get("ui", "map.then", "first", Sweep.startText(r, fromName), "then", step) : step;
        if (r.endedPrevious()) {
            line = join(Sweep.endedText(), line);
        }
        speech.speak(line, true);
    }

    // A sweep's start point: the start cell's system by the name the player
    // knows it by, else the cell's coordinates as Shift+C says them.
    private static String startPoint(MapIndex index, int east, int north, int size) {
        for (Thing t : Glance.sorted(index.in(east, north, size))) {
            if (t.kind() == Thing.Kind.SYSTEM) {
                String name = GameMap.player().sv.knownName(((StarSystem) t.ref()).id);
                if (name != null && !name.isEmpty()) {
                    return name;
                }
            }
        }
        return Glance.coords(east, north);
    }

    /** Plus / Minus: the cell size, and the game's zoom to match. */
    public void cellSize(boolean larger) {
        MapMemory m = mem();
        String ended = endSweep();
        int next = larger ? Grid.grow(m.size) : Grid.shrink(m.size);
        if (next == m.size) {
            speech.speak(join(ended, Loc.get("ui", larger ? "map.size.largest" : "map.size.smallest",
                    "size", m.size)), true);
            return;
        }
        m.size = next;
        MapView.zoomFor(next, GameMap.frame(), m.east, m.north);
        String size = Loc.plural("ui", "map.size", next);
        speech.speak(join(ended, Loc.get("ui", "map.then", "first", size, "then", landed())), true);
    }

    /** Backspace: back to where the cursor was before the last jump (during a sweep, its anchor). */
    public void back() {
        MapMemory m = mem();
        if (sweep.active()) {
            int e = sweep.anchorEast();
            int n = sweep.anchorNorth();
            sweep.end();
            m.east = e;
            m.north = n;
            backSet = false;
            speech.speak(join(Sweep.endedText(), landed()), true);
            return;
        }
        if (!backSet) {
            speech.speak(Loc.get("ui", "map.back.none"), true);
            return;
        }
        int e = backEast;
        int n = backNorth;
        backEast = m.east;
        backNorth = m.north;
        m.east = e;
        m.north = n;
        speech.speak(landed(), true);
    }

    /**
     * Shift+C: the cursor's coordinates, then whether the cell is in range
     * (always, where a range applies), then "In nebula" only when it is in
     * one (owner ruling 2026-11-29).
     */
    public void coordinates() {
        MapMemory m = mem();
        List<String> parts = new ArrayList<String>();
        parts.add(Loc.get("ui", "map.coords.full", "coords", Glance.coords(m.east, m.north)));
        String range = rangeHere();
        if (range != null) {
            parts.add(range);
        }
        for (rotp.model.galaxy.Nebula n : nebulaHere()) {
            parts.add(Loc.get("ui", "map.in_nebula", "name", Glance.nebulaName(n)));
        }
        speech.speak(String.join(". ", parts), true);
    }

    /** Ctrl+C: the capital. */
    public void capital() {
        Empire pl = GameMap.player();
        StarSystem cap = GameMap.galaxy().system(pl.capitalSysId());
        if (cap == null) {
            speech.speak(Loc.get("ui", "map.capital.none"), true);
            return;
        }
        jumpToObject(cap);
    }

    private void jumpToObject(IMappedObject o) {
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, o.x()), GameMap.cellNorth(f, o.y()), true);
        speech.speak(join(ended, landed()), true);
    }

    /** The selected sprite as a map object, or null. */
    static IMappedObject selectionObject() {
        MapHost host = MapHosts.shown();
        if (host != null) {
            return host.selection();
        }
        MainUI main = GameMap.mainUI();
        Sprite s = main == null ? null : main.clickedSprite();
        return s instanceof StarSystem || s instanceof Ship ? (IMappedObject) s : null;
    }

    static String selectionName() {
        IMappedObject o = selectionObject();
        if (o instanceof StarSystem) {
            return Glance.systemName((StarSystem) o);
        }
        if (o instanceof ShipFleet) {
            return Glance.fleetTitle((ShipFleet) o);
        }
        if (o instanceof Transport) {
            return Glance.transportTitle((Transport) o);
        }
        return null;
    }

    /** /: the selection and where it is from the cursor. */
    public void speakSelection() {
        MapHost host = MapHosts.shown();
        String summary = host == null ? null : host.selectionSummary();
        if (summary != null) {
            speech.speak(summary, true); // a host's selection of several (the Fleets screen)
            return;
        }
        IMappedObject o = selectionObject();
        if (o == null) {
            speech.speak(Loc.get("ui", "map.selection.none"), true);
            return;
        }
        MapMemory m = mem();
        MapFrame f = GameMap.frame();
        int e = GameMap.cellEast(f, o.x());
        int n = GameMap.cellNorth(f, o.y());
        String where = Compass.offsets(e - m.east, n - m.north);
        speech.speak(Loc.get("ui", "map.selection", "name", selectionName(), "coords", Glance.coords(e, n),
                "offset", where), true);
    }

    /** Ctrl+/: the cursor to the selection. */
    public void jumpToSelection() {
        MapHost host = MapHosts.shown();
        List<? extends IMappedObject> all = host == null ? null : host.selectionList();
        if (all != null && all.size() > 1) {
            // Several selected (the Fleets screen): each press the next, wrapping.
            int i = (all.indexOf(lastCycled) + 1) % all.size();
            IMappedObject o = all.get(i);
            lastCycled = o;
            String ended = endSweep();
            MapFrame f = GameMap.frame();
            jumpTo(GameMap.cellEast(f, o.x()), GameMap.cellNorth(f, o.y()), true);
            speech.speak(join(ended, Loc.get("ui", "map.sweep.step", "position",
                    Loc.get("ui", "position", "index", i + 1, "count", all.size()), "glance", landed())), true);
            return;
        }
        IMappedObject o = selectionObject();
        if (o == null) {
            speech.speak(Loc.get("ui", "map.selection.none"), true);
            return;
        }
        jumpToObject(o);
    }

    /** The cursor's cell: east, north, size (a host's box select marks a corner with it). */
    public int[] cursorCell() {
        MapMemory m = mem();
        return new int[] {m.east, m.north, m.size};
    }

    /** A cell's coordinates as the map says them: "(2, 3)". */
    public static String coordsText(int east, int north) {
        return Glance.coords(east, north);
    }

    /**
     * The game objects (systems, fleets, transports) the map shows the player
     * in the rectangle of cells with corner cells a and b ({east, north,
     * size}, any two opposite corners), on the cells' half-open rule.
     */
    public List<Object> thingsBetween(int[] a, int[] b) {
        double lowE = Math.min(rotpa.core.map.Grid.low(a[0], a[2]), rotpa.core.map.Grid.low(b[0], b[2]));
        double highE = Math.max(rotpa.core.map.Grid.high(a[0], a[2]), rotpa.core.map.Grid.high(b[0], b[2]));
        double lowN = Math.min(rotpa.core.map.Grid.low(a[1], a[2]), rotpa.core.map.Grid.low(b[1], b[2]));
        double highN = Math.max(rotpa.core.map.Grid.high(a[1], a[2]), rotpa.core.map.Grid.high(b[1], b[2]));
        MapFrame f = GameMap.frame();
        List<Object> out = new ArrayList<Object>();
        for (MapEntity e : GameMap.index().entities()) {
            if (!(e instanceof Thing) || !((Thing) e).pointLike()) {
                continue;
            }
            double east = f.east(e.gameX());
            double north = f.north(e.gameY());
            if (east >= lowE && east < highE && north >= lowN && north < highN) {
                out.add(((Thing) e).ref());
            }
        }
        return out;
    }

    // The selected thing Ctrl+/ last went to, when several are selected.
    private IMappedObject lastCycled;

    /** Alt+Left / Alt+Right: the origin / destination of the fleet or transport at the cursor. */
    public void endpoint(boolean destination) {
        MapMemory m = mem();
        Ship ship = null;
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            if (t.kind() == Thing.Kind.FLEET || t.kind() == Thing.Kind.TRANSPORT || t.kind() == Thing.Kind.MONSTER) {
                Ship sh = (Ship) t.ref();
                if (ship == null || (!ship.inTransit() && !ship.isDeployed() && (sh.inTransit() || sh.isDeployed()))) {
                    ship = sh; // a moving one before one in orbit
                }
            }
        }
        if (ship == null) {
            speech.speak(Loc.get("ui", "map.endpoint.none"), true);
            return;
        }
        Empire pl = GameMap.player();
        if (destination) {
            boolean known = ship.empId() == pl.id || pl.knowETA(ship);
            StarSystem dest = ship.destSysId() >= 0 ? GameMap.galaxy().system(ship.destSysId()) : null;
            if (!known || dest == null || !(ship.inTransit() || ship.isDeployed())) {
                speech.speak(Loc.get("ui", "map.endpoint.no_destination"), true);
                return;
            }
            jumpToObject(dest);
            return;
        }
        // The origin is shown for the player's own ships only (the fleet panel's "from").
        if (ship.empId() != pl.id || !(ship.inTransit() || ship.isDeployed())) {
            speech.speak(Loc.get("ui", "map.endpoint.no_origin"), true);
            return;
        }
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, ship.fromX()), GameMap.cellNorth(f, ship.fromY()), true);
        speech.speak(join(ended, landed()), true);
    }

    // ---- bookmarks ----

    public void setBookmark(int digit) {
        MapMemory m = mem();
        m.marked[digit] = true;
        m.markEast[digit] = m.east;
        m.markNorth[digit] = m.north;
        speech.speak(Loc.get("ui", "map.bookmark.set", "n", bookmarkNumber(digit)), true);
    }

    public void jumpToBookmark(int digit) {
        MapMemory m = mem();
        if (!m.marked[digit]) {
            speech.speak(Loc.get("ui", "map.bookmark.none", "n", bookmarkNumber(digit)), true);
            return;
        }
        String ended = endSweep();
        jumpTo(m.markEast[digit], m.markNorth[digit], true);
        speech.speak(join(ended, landed()), true);
    }

    public void bookmarkDistance(int digit) {
        MapMemory m = mem();
        if (!m.marked[digit]) {
            speech.speak(Loc.get("ui", "map.bookmark.none", "n", bookmarkNumber(digit)), true);
            return;
        }
        speech.speak(Loc.get("ui", "map.bookmark.where", "n", bookmarkNumber(digit),
                "where", where(m.markEast[digit], m.markNorth[digit])), true);
    }

    private static int bookmarkNumber(int digit) {
        return digit == 9 ? 0 : digit + 1;
    }

    /** "5 light years northeast, 4 east, 3 north" from the cursor; "here" on it. */
    String where(int east, int north) {
        MapMemory m = mem();
        int de = east - m.east;
        int dn = north - m.north;
        if (de == 0 && dn == 0) {
            return Compass.offsets(0, 0);
        }
        return Loc.get("ui", "map.where", "distance", Compass.distanceText(Math.hypot(de, dn)),
                "direction", Compass.direction(de, dn), "offset", Compass.offsets(de, dn));
    }

    // ---- scanner ----

    // Find's query while its results are a scanner category (the mod's own
    // state, not the game's: the matches are found afresh on every press).
    private String findQuery;

    private Scanner.Query query() {
        MapMemory m = mem();
        List<ScannerCategory> tax = Taxonomy.build(targeting);
        ScannerCategory hostCat = MapHosts.category();
        if (hostCat != null) {
            tax = new ArrayList<ScannerCategory>(tax);
            // The host's view first (the Systems screen's tab, the Fleets
            // screen's selection); while targeting, after the valid destinations.
            tax.add(targeting == null ? 0 : 1, hostCat);
        }
        if (findQuery != null) {
            ScannerCategory results = ScannerSearch.category(tax, findQuery, e -> Glance.name((Thing) e),
                    () -> Loc.get("ui", "find.category", "query", findQuery));
            if (results != null) {
                tax = new ArrayList<ScannerCategory>(tax);
                tax.add(results); // last: the other categories keep their places
            }
        }
        return new Scanner.Query(tax, GameMap.index(), m.east, m.north);
    }

    /**
     * Find on the map: the things whose name matches, as the scanner's
     * "Search results" category, last, with the scanner on its first match.
     * Leaving the category with Ctrl+PgUp/PgDn ends the search.
     */
    public void find(String q) {
        String before = findQuery;
        findQuery = q;
        Scanner.Query query = query();
        // Count first: with nothing found the scanner stays where it was (and
        // on the earlier results, if any), rather than opening an empty
        // category and falling through to the next one that holds something.
        int last = query.taxonomy().size() - 1;
        int total = 0;
        if (last >= 0 && ScannerSearch.ID.equals(query.taxonomy().get(last).id())) {
            for (int sub = 0; sub < query.taxonomy().get(last).subcategories().size(); sub++) {
                total += Scanner.scope(query, last, sub).size();
            }
        }
        if (total == 0 || !scanner.open(ScannerSearch.ID, query)) {
            findQuery = before;
            speech.speak(Loc.get("ui", "find.none", "query", q), true);
            return;
        }
        Scanner.Result r = scanner.current(query);
        if (r.item() == null) {
            findQuery = null;
            speech.speak(Loc.get("ui", "find.none", "query", q), true);
            return;
        }
        speech.speak(Loc.plural("ui", "find.matches", total, "query", q) + ". "
                + Glance.scope(r.category().labelText(), r.subcategory().labelText(), scanItemText(r)), true);
    }

    public void scanCategory(int delta) {
        Scanner.Result r = scanner.category(delta, query());
        if (findQuery != null && (r.category() == null || !ScannerSearch.ID.equals(r.category().id()))) {
            findQuery = null; // left the results: the search ends
        }
        speakScan(r);
    }

    public void scanSubcategory(int delta) {
        speakScan(scanner.subcategory(delta, query()));
    }

    public void scanItem(int delta) {
        speakScan(scanner.item(delta, query()));
    }

    private void speakScan(Scanner.Result r) {
        if (r.answer() == ScannerCursor.Answer.EMPTY || r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        String item = scanItemText(r);
        if (r.answer() == ScannerCursor.Answer.SCOPE) {
            item = Glance.scope(r.category().labelText(),
                    r.subcategory().label() == null ? "" : r.subcategory().label().get(), item);
        }
        speech.speak(item, true);
    }

    private String scanItemText(Scanner.Result r) {
        Thing t = (Thing) r.item().entity();
        String name = Glance.scanName(t);
        if (targeting != null && t.kind() == Thing.Kind.SYSTEM) {
            String part = targeting.glancePart((StarSystem) t.ref());
            if (part != null) {
                name = Loc.get("ui", "target.named", "name", name, "part", part);
            }
        }
        return Loc.get("ui", "scan.item", "name", name, "offset", r.item().offsetText(false),
                "position", Loc.get("ui", "position", "index", r.index() + 1, "count", r.count()));
    }

    /** Alt+Home: the cursor to the scanner's item. */
    public void scanJump() {
        Scanner.Result r = scanner.current(query());
        if (r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        MapEntity e = r.item().entity();
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, e.gameX()), GameMap.cellNorth(f, e.gameY()), true);
        speech.speak(join(ended, landed()), true);
    }

    /** Alt+End: the scanner item's distance and direction again. */
    public void scanDistance() {
        Scanner.Result r = scanner.current(query());
        if (r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        MapEntity e = r.item().entity();
        MapFrame f = GameMap.frame();
        speech.speak(Loc.get("ui", "scan.distance", "name", Glance.name((Thing) e),
                "where", where(GameMap.cellEast(f, e.gameX()), GameMap.cellNorth(f, e.gameY()))), true);
    }

    // ---- surveyor ----

    public void surveyRadius(boolean larger) {
        boolean changed = larger ? surveyor.grow() : surveyor.shrink();
        String text = Surveyor.radiusText(surveyor.radius());
        if (!changed) {
            text = Loc.get("ui", larger ? "survey.radius.max" : "survey.radius.min", "radius", text);
        }
        speech.speak(text, true);
    }

    public void surveySystems() {
        final Empire pl = GameMap.player();
        survey("survey.systems", e -> Taxonomy.kind(e) == Thing.Kind.SYSTEM, e -> ownerLabel(pl,
                (StarSystem) ((Thing) e).ref()));
    }

    private static String ownerLabel(Empire pl, StarSystem s) {
        if (!pl.sv.isScouted(s.id) && !pl.sv.isColonized(s.id)) {
            return Loc.get("ui", "survey.owner.unexplored");
        }
        int e = pl.sv.empId(s.id);
        if (e == pl.id) {
            return Loc.get("ui", "survey.owner.yours");
        }
        if (e == Empire.NULL_ID) {
            return Loc.get("ui", "survey.owner.none");
        }
        Empire emp = GameMap.galaxy().empire(e);
        return emp == null ? Loc.get("ui", "survey.owner.none") : emp.raceName();
    }

    public void surveyOwnFleets() {
        final int pl = GameMap.player().id;
        survey("survey.own_fleets", e -> Taxonomy.kind(e) == Thing.Kind.FLEET
                && ((Ship) ((Thing) e).ref()).empId() == pl, null);
    }

    public void surveyOtherFleets() {
        final Empire pl = GameMap.player();
        survey("survey.other_fleets", e -> (Taxonomy.kind(e) == Thing.Kind.FLEET
                && ((Ship) ((Thing) e).ref()).empId() != pl.id) || Taxonomy.kind(e) == Thing.Kind.MONSTER,
                e -> Taxonomy.kind(e) == Thing.Kind.MONSTER ? Loc.get("ui", "survey.owner.monsters")
                        : ownerOf(pl, (Ship) ((Thing) e).ref()));
    }

    private static String ownerOf(Empire pl, Ship sh) {
        if (!pl.hasContacted(sh.empId())) {
            return GameText.t("MAIN_FLEET_TITLE_UNKNOWN");
        }
        Empire emp = GameMap.galaxy().empire(sh.empId());
        return emp == null ? "" : emp.raceName();
    }

    public void surveyColonizable() {
        final Empire pl = GameMap.player();
        survey("survey.colonizable", e -> Taxonomy.kind(e) == Thing.Kind.SYSTEM
                && Taxonomy.colonizable(pl, (StarSystem) ((Thing) e).ref()), null);
    }

    /** Shift+D: hostile ships near the cursor and how soon each could reach it at its speed. */
    public void surveyThreat() {
        final Empire pl = GameMap.player();
        Predicate<MapEntity> hostile = e -> {
            Thing.Kind k = Taxonomy.kind(e);
            if (k == Thing.Kind.MONSTER) {
                return true;
            }
            if (k != Thing.Kind.FLEET) {
                return false;
            }
            ShipFleet fl = (ShipFleet) ((Thing) e).ref();
            return fl.empId() != pl.id && pl.atWarWith(fl.empId()) && fl.isPotentiallyArmed(pl);
        };
        MapMemory m = mem();
        Surveyor.Survey s = surveyor.survey(GameMap.index(), m.east, m.north, hostile, null, 3);
        if (s.total() == 0) {
            speech.speak(Loc.get("ui", "survey.threat.none", "radius", s.radius()), true);
            return;
        }
        List<String> items = new ArrayList<String>();
        for (Surveyor.Hit h : s.nearest()) {
            Ship sh = (Ship) ((Thing) h.entity()).ref();
            float speed = sh.travelSpeed();
            String reach = speed > 0 ? Loc.plural("ui", "survey.threat.turns", (int) Math.ceil(h.distance() / speed))
                    : "";
            items.add(Loc.get("ui", "survey.threat.item", "name", Glance.name((Thing) h.entity()),
                    "offset", h.offsetText(false), "reach", reach));
        }
        speech.speak(Loc.plural("ui", "survey.threat", s.total(), "radius", s.radius(),
                "items", String.join("; ", items)), true);
    }

    private void survey(String key, Predicate<MapEntity> include, Function<MapEntity, Object> groupBy) {
        MapMemory m = mem();
        Surveyor.Survey s = surveyor.survey(GameMap.index(), m.east, m.north, include, groupBy, 3);
        if (s.total() == 0) {
            speech.speak(Loc.get("ui", key + ".none", "radius", s.radius()), true);
            return;
        }
        List<String> groups = new ArrayList<String>();
        for (Surveyor.Group g : s.groups()) {
            groups.add(Loc.get("ui", "survey.group", "group", String.valueOf(g.group()), "count", g.count()));
        }
        List<String> nearest = new ArrayList<String>();
        for (Surveyor.Hit h : s.nearest()) {
            nearest.add(Loc.get("ui", "survey.hit", "name", Glance.name((Thing) h.entity()),
                    "offset", h.offsetText(false)));
        }
        String line = Loc.plural("ui", key, s.total(), "radius", s.radius());
        if (!groups.isEmpty()) {
            line = Loc.get("ui", "map.then", "first", line, "then", String.join(", ", groups));
        }
        line = Loc.get("ui", "survey.nearest", "line", line, "items", String.join("; ", nearest));
        speech.speak(line, true);
    }

    // ---- selection ----

    /** Enter: select the cell's thing (a picker when there are several). */
    public void select() {
        MapMemory m = mem();
        String ended = endSweep();
        if (targeting != null && !(targeting.host() && targetStar() == null)) {
            commitTarget(ended);
            return;
        }
        // (A host's order with no star in the cell: Enter selects there, as the game's click does.)
        List<Thing> here = new ArrayList<Thing>();
        // Only what the screen's game takes on a click (a host's rules: the
        // Systems map takes stars, the Fleets map what its pane takes).
        MapHost host = MapHosts.shown();
        String refused = null;
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            if (!t.pointLike()) {
                continue;
            }
            String why = host == null || !(t.ref() instanceof Sprite) ? null : host.refusal((Sprite) t.ref());
            if (why == null) {
                here.add(t);
            } else if (refused == null) {
                refused = why;
            }
        }
        if (here.isEmpty()) {
            speech.speak(join(ended, refused != null ? refused : Loc.get("ui", "map.select.nothing")), true);
            return;
        }
        if (here.size() == 1) {
            if (ended != null) {
                speech.speak(ended, true);
            }
            selectThing(here.get(0), ended == null);
            return;
        }
        picker.show(here, ended);
    }

    /**
     * Selects a thing through the game's own path, as its F-key cycling does:
     * a star by hover-and-select (never a click, which would send a selected
     * fleet there), a fleet or transport by the map's click path; then the
     * hover is cleared so the side panel shows the selection.
     */
    void selectThing(Thing t, boolean interrupt) {
        MapHost host = MapHosts.shown();
        if (host != null) {
            host.select((Sprite) t.ref());
            return;
        }
        MainUI main = GameMap.mainUI();
        if (main == null) {
            return;
        }
        Sprite s = (Sprite) t.ref();
        if (t.kind() == Thing.Kind.SYSTEM) {
            main.clickedSprite(s);
        } else if (s.persistOnClick()) {
            main.clickingOnSprite(s, 1, false, true, false, null);
        } else {
            main.selectSprite(s, 1, false, true, false, null); // others' ships: shown, not ordered
        }
        MapView.clearHover();
        selectionMade();
        Sprite now = main.clickedSprite();
        if (now != s) {
            speech.speak(Loc.get("ui", "map.select.refused", "name", Glance.name(t)), interrupt);
            return;
        }
        speech.speak(Loc.get("ui", "map.select.done", "name", Glance.name(t)), interrupt);
    }

    /** Tab: examine the selection (its side panel and action list). */
    public void examine() {
        String ended = endSweep();
        if (ended != null) {
            speech.speak(ended, true);
        }
        MapHost host = MapHosts.shown();
        if (host != null) {
            host.examine();
            return;
        }
        if (targeting != null) {
            // Tab while targeting: on to the side panel (the ship counts), still targeting.
            MapView.hover(null);
        }
        MapView.clearHover();
        // The next stop round the ring (the side panel when there is a selection).
        nav.onAction(rotpa.core.nav.NavAction.NEXT_STOP);
        screen.sync();
    }

    /** Escape off the map (a panel, a bar, the alerts): back to the cursor, its landing reads the cell. */
    void leaveExamine() {
        screen.examine(false);
    }

    // The game changed the selection while the panel was open (followSelection).
    private boolean followPending;

    // ---- targeting ----

    Targeting targeting() {
        return targeting;
    }

    /** An action that needs a destination: focus to the map, its label the instruction, the scanner on valid destinations. */
    void startTargeting(Targeting t) {
        beginTargeting(t);
        if (screen.examining()) {
            screen.examine(false); // the landing reads the instruction and the cell
        } else {
            speech.speak(glanceHere(), true);
        }
    }

    private void beginTargeting(Targeting t) {
        endSweep();
        targeting = t;
        t.syncPanel();
        lastInRange = rangeHere();
        lastInNebula = nebulaHere();
        scanner.open(Taxonomy.VALID, query());
        MapView.hover(previewLead());
    }

    /**
     * A host screen's order waits for a destination (the Fleets screen's
     * rally, deploy and transport panes): targeting mode on the host's map.
     * speak: say the instruction and the cell now (the cursor already has
     * focus); otherwise the map's landing says them.
     */
    public void startHostTargeting(HostOrder order, boolean speak) {
        beginTargeting(new Targeting(order));
        if (speak) {
            speech.speak(glanceHere(), true);
        }
    }

    /** A host's order is being targeted. */
    public boolean hostTargeting() {
        return targeting != null && targeting.host();
    }

    /** Ends a host's targeting without a word (its pane closed or was cancelled; the host says why). */
    public void endHostTargeting() {
        if (hostTargeting()) {
            endTargeting();
        }
    }

    // What the cursor hovers while targeting (the game's preview of the order
    // to it): a host's order hovers only the cell's star (hovering a fleet
    // there would leave the game's preview of the star before); otherwise the
    // cell's lead thing.
    private Sprite previewLead() {
        if (targeting != null && targeting.host()) {
            return targetStar();
        }
        return leadHere();
    }

    private Sprite leadHere() {
        MapMemory m = mem();
        List<Thing> here = Glance.sorted(GameMap.index().in(m.east, m.north, m.size));
        return here.isEmpty() || here.get(0).kind() == Thing.Kind.NEBULA ? null : (Sprite) here.get(0).ref();
    }

    /** Ends targeting without a word (the caller says why). */
    void endTargeting() {
        if (targeting == null) {
            return;
        }
        Targeting t = targeting;
        targeting = null;
        if (t.order != null) {
            t.order.endPreview();
        }
        // The preview's hover is undone through the game's own unhover even
        // when the main map is no longer shown (a screen change ended targeting).
        MapView.endPreview();
        if (GameMap.mainUI() != null) {
            MapView.clearHover();
        }
        lastInRange = rangeHere();
        lastInNebula = nebulaHere();
    }

    /** Escape while targeting (on the map or in its side panel): cancelled, back to the action list. */
    void cancelTargeting() {
        Targeting t = targeting;
        endTargeting();
        if (t != null && t.fromColony) {
            Examine.cancelOrder(); // the transport or rally panel closes: back to the colony
        }
        speech.speak(Loc.get("ui", "target.cancelled"), true);
        if (t != null && t.returnTo != null) {
            screen.examineAt(t.returnTo);
        } else {
            screen.examine(true);
        }
    }

    // The star the order would go to: the cursor cell's system (the first valid one when the cell holds several).
    private StarSystem targetStar() {
        MapMemory m = mem();
        StarSystem first = null;
        for (Thing t : Glance.sorted(GameMap.index().in(m.east, m.north, m.size))) {
            if (t.kind() != Thing.Kind.SYSTEM) {
                continue;
            }
            StarSystem s = (StarSystem) t.ref();
            if (targeting.valid(s)) {
                return s;
            }
            if (first == null) {
                first = s;
            }
        }
        return first;
    }

    /** Space while targeting: the preview, from the model (never a click). */
    public void previewTarget() {
        if (targeting == null) {
            return;
        }
        String ended = endSweep();
        speech.speak(join(ended, targeting.preview(targetStar())), true);
    }

    /** The order panel's own send button while targeting (the fleet panel's Deploy Fleet): the same commit. */
    void commitFromPanel() {
        if (targeting != null) {
            commitTarget(null);
        }
    }

    private void commitTarget(String ended) {
        StarSystem sys = targetStar();
        if (sys == null) {
            speech.speak(join(ended, Loc.get("ui", "target.no_star")), true);
            return;
        }
        if (!targeting.valid(sys)) {
            speech.speak(join(ended, Loc.get("ui", "target.invalid", "preview", targeting.preview(sys))), true);
            return;
        }
        if (GameSession.performingTurn()) {
            speech.speak(Loc.get("ui", "turn.busy"), true);
            return;
        }
        Targeting t = targeting;
        MapView.hover(null);
        MapView.clearHover();
        Targeting.Result r;
        try {
            r = t.commit(sys);
        } catch (RuntimeException e) {
            ModLog.error("targeting commit failed", e);
            r = Targeting.Result.failed("commit (exception)");
        }
        targeting = null;
        selectionMade();
        lastInRange = rangeHere();
        lastInNebula = nebulaHere();
        if (t.host()) {
            // The host's pane goes on: its confirm button (or the game's own next step, a dialog).
            if (!r.text().isEmpty() || ended != null) {
                orderResult(ended, r, true);
            }
            if (r.ok()) {
                t.order.after();
            }
            return;
        }
        // The transports' destination is a step: Send, in their panel, is the order.
        orderResult(ended, r, !r.panel());
        if (r.panel()) {
            // The order goes on in its panel: the transports' population, then Send.
            screen.examineAt(Orders.AMOUNT);
        }
    }

    /** The cursor onto a game object (an alert's system) and say where it landed. */
    void showOnMap(IMappedObject o) {
        if (o == null) {
            return;
        }
        if (screen.examining() && mapShown()) {
            // The cursor moves first; the map's landing reads where it landed.
            String ended = endSweep();
            MapFrame f = GameMap.frame();
            jumpTo(GameMap.cellEast(f, o.x()), GameMap.cellNorth(f, o.y()), true);
            if (ended != null) {
                speech.speak(ended, true);
            }
            screen.examine(false);
            return;
        }
        jumpToObject(o);
    }

    SpeechPipeline speech() {
        return speech;
    }

    EventLog events() {
        return events;
    }

    GraphNavigator nav() {
        return nav;
    }
}
