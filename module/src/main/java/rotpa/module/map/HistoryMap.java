package rotpa.module.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import rotp.model.empires.Empire;
import rotp.model.galaxy.Galaxy;
import rotp.model.galaxy.Location;
import rotp.model.galaxy.Nebula;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.history.HistoryUI;
import rotp.ui.main.GalaxyMapPanel;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.loc.Loc;
import rotpa.core.map.Compass;
import rotpa.core.map.Grid;
import rotpa.core.map.Heading;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapExtent;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;
import rotpa.core.map.Scanner;
import rotpa.core.map.ScannerCategory;
import rotpa.core.map.ScannerCursor;
import rotpa.core.map.Surveyor;
import rotpa.core.map.Sweep;
import rotpa.module.game.Reflect;

/**
 * The map cursor over the History screen's replay (HistoryUI): the galaxy
 * map's cursor, sweep, scanner and surveyor (keymap "Galaxy map (also the
 * Fleets, Systems and History screens)"), over what the replay draws for the
 * turn on show. The replay draws the stars the player's map shows (no fleets,
 * flags or ranges: its map handler's drawShips is false), each labelled in the
 * colour of its owner at that turn (HistoryUI.sysData), and the nebulae. The
 * cursor's position is its own (the History screen opens on the player's
 * homeworld cell), never the main map's; the coordinates are the main map's
 * (origin the original homeworld).
 */
public final class HistoryMap {
    private final SpeechPipeline speech;
    private final Sweep sweep = new Sweep();
    private final Scanner scanner = new Scanner();
    private final Surveyor surveyor = new Surveyor();
    private int east;
    private int north;
    private int size = Grid.DEFAULT_SIZE;
    private boolean backSet;
    private int backEast;
    private int backNorth;
    private Object opened; // the history's empire and mode when the cursor was placed

    public HistoryMap(SpeechPipeline speech) {
        this.speech = speech;
    }

    /** The History screen on show (the game's glass pane over the frame), or null. */
    public static HistoryUI ui() {
        RotPUI ui = RotPUI.instance();
        BasePanel glass = ui == null ? null : ui.glassPane();
        return glass instanceof HistoryUI && glass.isShowing() && hasGalaxy() ? (HistoryUI) glass : null;
    }

    // A game is loaded (in progress or over: the game-over screen opens the replay too).
    private static boolean hasGalaxy() {
        rotp.model.game.GameSession s = rotp.model.game.GameSession.instance();
        return s != null && s.galaxy() != null && s.galaxy().player() != null;
    }

    static GalaxyMapPanel mapPanel(HistoryUI h) {
        return Reflect.get(h, "map");
    }

    /** The turn on show. */
    public static int turn(HistoryUI h) {
        Integer t = Reflect.get(h, "turn");
        return t == null ? 0 : t;
    }

    public static int maxTurn(HistoryUI h) {
        Integer t = Reflect.get(h, "maxTurn");
        return t == null ? 0 : t;
    }

    /** The owner of a system at the turn on show, as the replay colours it, or null. */
    static Empire owner(HistoryUI h, StarSystem s) {
        int id = h.sysData(s.id, turn(h));
        return id == Empire.NULL_ID ? null : GameMap.galaxy().empire(id);
    }

    /** Puts the cursor on the history's empire's home system when a replay opens. */
    void opened(HistoryUI h) {
        Empire emp = Reflect.get(h, "empire");
        Object key = emp == null ? h : emp;
        if (key == opened) {
            return;
        }
        opened = key;
        sweep.end();
        scanner.forget();
        surveyor.reset();
        backSet = false;
        MapFrame f = GameMap.frame();
        StarSystem home = emp == null ? null : GameMap.galaxy().system(emp.homeSysId());
        east = home == null ? 0 : GameMap.cellEast(f, home.x());
        north = home == null ? 0 : GameMap.cellNorth(f, home.y());
        size = Grid.DEFAULT_SIZE;
    }

    /** The replay was closed: the next one places the cursor afresh. */
    void closed() {
        opened = null;
        sweep.end();
    }

    // ---- what the replay shows ----

    private static MapIndex index() {
        MapFrame f = GameMap.frame();
        Galaxy g = GameMap.galaxy();
        Empire pl = GameMap.player();
        List<Thing> things = new ArrayList<Thing>();
        for (int i = 0; i < g.numStarSystems(); i++) {
            StarSystem sys = g.system(i);
            if (sys == null || pl.hiddenSystem(sys)) {
                continue; // StarSystem.draw skips what the player's map hides
            }
            things.add(new Thing("s" + sys.id, Thing.Kind.SYSTEM, sys.x(), sys.y(), sys));
        }
        List<Nebula> nebulas = g.nebulas();
        for (int i = 0; i < nebulas.size(); i++) {
            Nebula n = nebulas.get(i);
            things.add(new Thing("n" + i, Thing.Kind.NEBULA, n.x(), n.y(), n));
        }
        return new MapIndex(f, things);
    }

    /** A system as the replay labels it: its name and the owner at the turn on show. */
    static String system(HistoryUI h, StarSystem s) {
        Empire e = owner(h, s);
        String name = Glance.systemName(s);
        return e == null ? name : Loc.get("ui", "history.system_owned", "name", name, "owner", e.raceName());
    }

    private static String name(HistoryUI h, Thing t) {
        return t.kind() == Thing.Kind.SYSTEM ? system(h, (StarSystem) t.ref()) : Glance.nebulaName((Nebula) t.ref());
    }

    /** The cell glance over the replay. */
    String glance(HistoryUI h) {
        return glance(h, null);
    }

    // extra: parts said before the coordinates (a nebula edge crossed).
    private String glance(HistoryUI h, String extra) {
        MapIndex index = index();
        List<String> parts = new ArrayList<String>();
        List<String> names = new ArrayList<String>();
        for (MapEntity e : index.in(east, north, size)) {
            Thing t = (Thing) e;
            if (t.kind() == Thing.Kind.SYSTEM) {
                names.add(system(h, (StarSystem) t.ref()));
            }
        }
        if (size <= 1 || names.size() <= 1) {
            parts.addAll(names);
        } else {
            List<String> shown = names.subList(0, Math.min(Glance.SUMMARY_NAMES, names.size()));
            String list = String.join(", ", shown);
            if (names.size() > Glance.SUMMARY_NAMES) {
                list = Loc.get("ui", "map.summary.more", "names", list, "count", names.size() - Glance.SUMMARY_NAMES);
            }
            parts.add(Loc.plural("ui", "map.summary.systems", names.size(), "names", list));
        }
        if (extra != null) {
            parts.add(extra);
        }
        parts.add(Glance.coords(east, north)); // always last (owner ruling 2026-11-29)
        return String.join(". ", parts);
    }

    // ---- moves ----

    private String landed(HistoryUI h) {
        keepVisible(h);
        // A nebula is an area: crossing its edge is said, as on the galaxy map (owner ruling 2026-11-29).
        List<Nebula> nebulae = nebulaHere();
        List<String> edges = GameMap.nebulaCrossings(lastInNebula, nebulae);
        lastInNebula = nebulae;
        return glance(h, edges.isEmpty() ? null : String.join(". ", edges));
    }

    private List<Nebula> lastInNebula;

    private List<Nebula> nebulaHere() {
        float[] box = GameMap.box(index().frame(), east, north, size);
        return GameMap.nebulaeIn(box[0], box[1], box[2], box[3]);
    }

    private void jumpTo(int e, int n) {
        if (e != east || n != north) {
            backSet = true;
            backEast = east;
            backNorth = north;
        }
        east = e;
        north = n;
    }

    private String endSweep() {
        return sweep.end() ? Sweep.endedText() : null;
    }

    private static String join(String first, String then) {
        return first == null || first.isEmpty() ? then : Loc.get("ui", "map.then", "first", first, "then", then);
    }

    void move(HistoryUI h, Heading dir) {
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        MapExtent extent = GameMap.extent(f);
        int e = Grid.step(east, size, dir.dx);
        int n = Grid.step(north, size, dir.dy);
        if (!extent.touches(e, n, size)) {
            speech.speak(join(ended, Loc.get("ui", "map.edge")), true);
            return;
        }
        east = e;
        north = n;
        speech.speak(join(ended, landed(h)), true);
    }

    void sweep(HistoryUI h, Heading dir) {
        MapIndex index = index();
        Predicate<MapEntity> points = Thing::pointLike;
        int fromE = east;
        int fromN = north;
        String fromName = startPoint(h, index);
        Sweep.Result r = sweep.press(dir, east, north, size, index, points);
        switch (r.outcome()) {
            case NOTHING:
                speech.speak(Sweep.nothingText(dir, fromName), true);
                return;
            case CANCELLED:
                speech.speak(Sweep.endedText(), true);
                return;
            case RETURNED:
                east = r.anchorEast();
                north = r.anchorNorth();
                backSet = false;
                speech.speak(join(Sweep.endedText(), landed(h)), true);
                return;
            case AT_LAST:
                speech.speak(Loc.get("ui", "map.sweep.step", "position", Sweep.stepText(r), "glance", glance(h)), true);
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
        east = r.stop().cellEast();
        north = r.stop().cellNorth();
        String step = Loc.get("ui", "map.sweep.step", "position", Sweep.stepText(r), "glance", landed(h));
        String line = starting ? Loc.get("ui", "map.then", "first", Sweep.startText(r, fromName), "then", step) : step;
        if (r.endedPrevious()) {
            line = join(Sweep.endedText(), line);
        }
        speech.speak(line, true);
    }

    private String startPoint(HistoryUI h, MapIndex index) {
        for (MapEntity e : index.in(east, north, size)) {
            Thing t = (Thing) e;
            if (t.kind() == Thing.Kind.SYSTEM) {
                String name = GameMap.player().sv.knownName(((StarSystem) t.ref()).id);
                if (name != null && !name.isEmpty()) {
                    return name;
                }
            }
        }
        return Glance.coords(east, north);
    }

    void cellSize(HistoryUI h, boolean larger) {
        String ended = endSweep();
        int next = larger ? Grid.grow(size) : Grid.shrink(size);
        if (next == size) {
            speech.speak(join(ended, Loc.get("ui", larger ? "map.size.largest" : "map.size.smallest", "size", size)),
                    true);
            return;
        }
        size = next;
        GalaxyMapPanel map = mapPanel(h);
        if (map != null && map.getHeight() > 0) {
            float most = Math.max(GameMap.galaxy().width(), GameMap.galaxy().height()) * 1.2f;
            map.setScale(Math.max(4f, Math.min(most, MapView.viewHeight(size))));
            MapFrame f = GameMap.frame();
            map.recenterMapOn(new Location((float) f.gameX(east), (float) f.gameY(north)));
            map.repaint();
        }
        speech.speak(join(ended, Loc.get("ui", "map.then", "first", Loc.plural("ui", "map.size", next),
                "then", landed(h))), true);
    }

    void back(HistoryUI h) {
        if (sweep.active()) {
            int e = sweep.anchorEast();
            int n = sweep.anchorNorth();
            sweep.end();
            east = e;
            north = n;
            backSet = false;
            speech.speak(join(Sweep.endedText(), landed(h)), true);
            return;
        }
        if (!backSet) {
            speech.speak(Loc.get("ui", "map.back.none"), true);
            return;
        }
        int e = backEast;
        int n = backNorth;
        backEast = east;
        backNorth = north;
        east = e;
        north = n;
        speech.speak(landed(h), true);
    }

    void coordinates() {
        // Shift+C: the coordinates, and "In nebula" only when in one (no ship range on the replay).
        String coords = Loc.get("ui", "map.coords.full", "coords", Glance.coords(east, north));
        List<String> parts = new ArrayList<String>();
        parts.add(coords);
        for (Nebula n : nebulaHere()) {
            parts.add(Loc.get("ui", "map.in_nebula", "name", Glance.nebulaName(n)));
        }
        speech.speak(String.join(". ", parts), true);
    }

    /** Ctrl+C: the history's empire's home system (the player's capital in the full replay). */
    void home(HistoryUI h) {
        Empire emp = Reflect.get(h, "empire");
        if (emp == null) {
            return;
        }
        StarSystem s = GameMap.galaxy().system(emp.capitalSysId() >= 0 ? emp.capitalSysId() : emp.homeSysId());
        if (s == null) {
            speech.speak(Loc.get("ui", "map.capital.none"), true);
            return;
        }
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, s.x()), GameMap.cellNorth(f, s.y()));
        speech.speak(join(ended, landed(h)), true);
    }

    // ---- scanner: the replay's systems by owner at the turn on show ----

    private Scanner.Query query(HistoryUI h) {
        return new Scanner.Query(taxonomy(h), index(), east, north);
    }

    private static List<ScannerCategory> taxonomy(final HistoryUI h) {
        List<ScannerCategory> out = new ArrayList<ScannerCategory>();
        List<ScannerCategory.Sub> systems = new ArrayList<ScannerCategory.Sub>();
        systems.add(new ScannerCategory.Sub("unowned", () -> Loc.get("ui", "history.scan.unowned"), 0,
                e -> isSystem(e) && owner(h, (StarSystem) ((Thing) e).ref()) == null));
        int order = 1;
        for (final Empire emp : GameMap.galaxy().empires()) {
            if (emp == null) {
                continue;
            }
            final int id = emp.id;
            systems.add(new ScannerCategory.Sub("empire." + id, emp::raceName, order++,
                    e -> isSystem(e) && h.sysData(((StarSystem) ((Thing) e).ref()).id, turn(h)) == id));
        }
        out.add(ScannerCategory.of("systems", () -> Loc.get("ui", "scan.cat.systems"), systems));
        List<ScannerCategory.Sub> nebulae = new ArrayList<ScannerCategory.Sub>();
        nebulae.add(new ScannerCategory.Sub("nebulae", () -> Loc.get("ui", "scan.sub.nebulae"), 0,
                e -> Taxonomy.kind(e) == Thing.Kind.NEBULA));
        out.add(ScannerCategory.of("nebulae", () -> Loc.get("ui", "scan.cat.nebulae"), nebulae));
        return out;
    }

    private static boolean isSystem(MapEntity e) {
        return Taxonomy.kind(e) == Thing.Kind.SYSTEM;
    }

    void scan(HistoryUI h, int level, int delta) {
        Scanner.Query q = query(h);
        Scanner.Result r = level == 0 ? scanner.category(delta, q)
                : level == 1 ? scanner.subcategory(delta, q) : scanner.item(delta, q);
        if (r.answer() == ScannerCursor.Answer.EMPTY || r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        Thing t = (Thing) r.item().entity();
        String item = Loc.get("ui", "scan.item", "name", name(h, t), "offset", r.item().offsetText(false),
                "position", Loc.get("ui", "position", "index", r.index() + 1, "count", r.count()));
        if (r.answer() == ScannerCursor.Answer.SCOPE) {
            item = Glance.scope(r.category().labelText(),
                    r.subcategory().label() == null ? "" : r.subcategory().label().get(), item);
        }
        speech.speak(item, true);
    }

    void scanJump(HistoryUI h) {
        Scanner.Result r = scanner.current(query(h));
        if (r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        MapEntity e = r.item().entity();
        String ended = endSweep();
        MapFrame f = GameMap.frame();
        jumpTo(GameMap.cellEast(f, e.gameX()), GameMap.cellNorth(f, e.gameY()));
        speech.speak(join(ended, landed(h)), true);
    }

    void scanDistance(HistoryUI h) {
        Scanner.Result r = scanner.current(query(h));
        if (r.item() == null) {
            speech.speak(Scanner.emptyText(), true);
            return;
        }
        MapEntity e = r.item().entity();
        MapFrame f = GameMap.frame();
        int de = GameMap.cellEast(f, e.gameX()) - east;
        int dn = GameMap.cellNorth(f, e.gameY()) - north;
        String where = de == 0 && dn == 0 ? Compass.offsets(0, 0)
                : Loc.get("ui", "map.where", "distance", Compass.distanceText(Math.hypot(de, dn)),
                        "direction", Compass.direction(de, dn), "offset", Compass.offsets(de, dn));
        speech.speak(Loc.get("ui", "scan.distance", "name", name(h, (Thing) e), "where", where), true);
    }

    // ---- surveyor ----

    void surveyRadius(boolean larger) {
        boolean changed = larger ? surveyor.grow() : surveyor.shrink();
        String text = Surveyor.radiusText(surveyor.radius());
        if (!changed) {
            text = Loc.get("ui", larger ? "survey.radius.max" : "survey.radius.min", "radius", text);
        }
        speech.speak(text, true);
    }

    /** Shift+Q: the systems around the cursor by their owner at the turn on show. */
    void surveySystems(final HistoryUI h) {
        Surveyor.Survey s = surveyor.survey(index(), east, north, HistoryMap::isSystem, e -> {
            Empire emp = owner(h, (StarSystem) ((Thing) e).ref());
            return emp == null ? Loc.get("ui", "survey.owner.none") : emp.raceName();
        }, 3);
        if (s.total() == 0) {
            speech.speak(Loc.get("ui", "survey.systems.none", "radius", s.radius()), true);
            return;
        }
        List<String> groups = new ArrayList<String>();
        for (Surveyor.Group g : s.groups()) {
            groups.add(Loc.get("ui", "survey.group", "group", String.valueOf(g.group()), "count", g.count()));
        }
        List<String> nearest = new ArrayList<String>();
        for (Surveyor.Hit hit : s.nearest()) {
            nearest.add(Loc.get("ui", "survey.hit", "name", name(h, (Thing) hit.entity()),
                    "offset", hit.offsetText(false)));
        }
        String line = Loc.plural("ui", "survey.systems", s.total(), "radius", s.radius());
        if (!groups.isEmpty()) {
            line = Loc.get("ui", "map.then", "first", line, "then", String.join(", ", groups));
        }
        speech.speak(Loc.get("ui", "survey.nearest", "line", line, "items", String.join("; ", nearest)), true);
    }

    // ---- what onlookers see ----

    private void keepVisible(HistoryUI h) {
        GalaxyMapPanel map = mapPanel(h);
        if (map == null || map.getWidth() <= 0) {
            return;
        }
        MapFrame f = GameMap.frame();
        float[] box = GameMap.box(f, east, north, size);
        int x0 = map.mapX(box[0]);
        int x1 = map.mapX(box[2]);
        int y0 = map.mapY(box[1]);
        int y1 = map.mapY(box[3]);
        int margin = Math.max(8, map.getHeight() / 20);
        // The empire list covers the map's right side, the buttons its foot.
        int right = map.getWidth() - Math.max(margin, map.getWidth() / 6);
        int bottom = map.getHeight() - Math.max(margin, map.getHeight() / 8);
        if (!(x0 >= margin && x1 <= right && y0 >= margin && y1 <= bottom)) {
            map.recenterMapOn(new Location((float) f.gameX(east), (float) f.gameY(north)));
        }
        map.repaint();
    }

    private static final Color OUTLINE = new Color(255, 255, 0);
    private static final Color OUTLINE_SHADOW = new Color(0, 0, 0, 160);

    /** The cursor's outline over the replay's map (the paint hook's GalaxyMapPanel). */
    public void paint(Object component, Graphics g) {
        HistoryUI h = ui();
        if (h == null || opened == null) {
            return;
        }
        GalaxyMapPanel map = mapPanel(h);
        if (map == null || component != map) {
            return;
        }
        try {
            float[] box = GameMap.box(GameMap.frame(), east, north, size);
            int x0 = map.mapX(box[0]);
            int x1 = map.mapX(box[2]);
            int y0 = map.mapY(box[1]);
            int y1 = map.mapY(box[3]);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setStroke(new BasicStroke(3f));
                g2.setColor(OUTLINE_SHADOW);
                g2.drawRect(x0 + 1, y0 + 1, Math.max(6, x1 - x0), Math.max(6, y1 - y0));
                g2.setStroke(new BasicStroke(2f));
                g2.setColor(OUTLINE);
                g2.drawRect(x0, y0, Math.max(6, x1 - x0), Math.max(6, y1 - y0));
            } finally {
                g2.dispose();
            }
        } catch (RuntimeException e) {
            ModLog.error("history cursor paint failed", e);
        }
    }
}
