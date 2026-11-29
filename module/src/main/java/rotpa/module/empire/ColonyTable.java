package rotpa.module.empire;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.fleets.SystemListingUI;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphSheet;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.map.MapText;

/**
 * The game's sortable colony table (SystemListingUI: the Planets screen's
 * list and the mass-transport dialog's) read as a table: a header row whose
 * cells sort by their column as a click on the header does, then one row per
 * system with a cell per column of the current view, every row whatever the
 * game's scrolled window shows. Focus on a row scrolls the game's list so the
 * row is drawn. Each column type reads its value the way its draw code does.
 */
final class ColonyTable {
    private ColonyTable() {
    }

    /** What a row does when clicked (button 1 left, 2 middle, 3 right; modifiers held). */
    interface RowClick {
        void click(StarSystem sys, int button, int mods);
    }

    /** What the row's primary cell says beyond the name (selected, governed...). */
    interface RowState {
        List<String> parts(StarSystem sys);
    }

    static List<SystemListingUI.Column> columns(SystemListingUI ui) {
        Object view = Reflect.call(ui, "dataView");
        List<SystemListingUI.Column> cols = view == null ? null : Reflect.get(view, "columns");
        return cols == null ? new ArrayList<SystemListingUI.Column>() : new ArrayList<SystemListingUI.Column>(cols);
    }

    static List<StarSystem> systems(SystemListingUI ui) {
        List<StarSystem> s = Reflect.call(ui, "systems");
        return s == null ? new ArrayList<StarSystem>() : s;
    }

    private static String attributeKey(SystemListingUI.Column c) {
        String cls = c.getClass().getSimpleName();
        if (cls.equals("SystemFlagColumn") || cls.endsWith("DataColumn") || cls.equals("SystemNameColumn")) {
            return Reflect.get(c, "attributeKey");
        }
        return null;
    }

    /** The column's header as the game draws it, or the mod's word for an icon header. */
    static String header(SystemListingUI.Column col) {
        String key = Reflect.get(col, "headerKey");
        if (key == null) {
            return "";
        }
        String cls = col.getClass().getSimpleName();
        switch (cls) {
            case "SystemFlagColumn":
                return Loc.get("ui", "empire.col.flag");
            case "SystemStargateColumn":
                return Loc.get("ui", "empire.col.stargate");
            case "SystemGovPlanColumn":
                return Loc.get("ui", "empire.col.mandate");
            default:
                break;
        }
        if ("YEARS_OR_TURNS".equals(key)) {
            return W.t(rotp.model.game.GameSession.instance().options().displayYear() ? "PLANETS_LIST_YEARS"
                    : "PLANETS_LIST_TURNS");
        }
        String t = W.t(key);
        return t.trim().isEmpty() ? Loc.get("ui", "empire.col.number") : t;
    }

    /** A cell's value, as the column's draw method paints it. */
    static String value(SystemListingUI ui, SystemListingUI.Column col, StarSystem sys) {
        Empire pl = Empire.thePlayer();
        String cls = col.getClass().getSimpleName();
        switch (cls) {
            case "RowNumColumn": {
                String n = String.valueOf(systems(ui).indexOf(sys) + 1);
                // Drawn black instead of maroon when the system has an event (RowNumColumn.draw).
                return sys.hasEvent() ? Loc.get("ui", "empire.row.event", "n", n) : n;
            }
            case "SystemFlagColumn": {
                // The column always draws the flag image: the grey one when there is no flag.
                List<String> f = MapText.flags(sys);
                return f.isEmpty() ? Loc.get("ui", "empire.flag.none") : String.join(", ", f);
            }
            case "SystemStargateColumn": {
                float raw = sys.colony().starGateTimeToComplete();
                if (raw == Float.MAX_VALUE) {
                    return "";
                }
                int time = (int) Math.ceil(raw);
                return time == 0 ? Loc.get("ui", "empire.stargate.built") : String.valueOf(time);
            }
            case "SystemGovPlanColumn": {
                Colony c = sys.colony();
                return c != null && c.hasFundColonyTag() ? Loc.get("ui", "empire.mandate.on") : "";
            }
            case "SystemDeltaDataColumn": {
                String attr = Reflect.get(col, "attributeKey");
                String v = sys.getAttribute(attr);
                String d = sys.getAttribute("DELTA_" + attr);
                int delta = 0;
                try {
                    delta = Integer.parseInt(d.trim());
                } catch (NumberFormatException e) {
                    // the game draws no arrow then either
                }
                if (delta == 0) {
                    return v;
                }
                return Loc.get("ui", delta > 0 ? "empire.delta.up" : "empire.delta.down", "value", v, "delta",
                        Math.abs(delta));
            }
            case "SystemSetTransportsColumn":
                return "";
            case "PlanetTypeColumn": {
                // The type's colour (maroon hostile, green fertile or gaia), in the game's planet words.
                String type = sys.getAttribute(Reflect.get(col, "attributeKey"));
                String env = pl.isEnvironmentHostile(sys) ? W.t("PLANET_HOSTILE")
                        : pl.isEnvironmentFertile(sys) ? W.t("PLANET_FERTILE")
                        : pl.isEnvironmentGaia(sys) ? W.t("PLANET_GAIA") : null;
                return env == null ? type : W.join(type, env);
            }
            default: {
                String attr = Reflect.get(col, "attributeKey");
                if (attr == null || attr.isEmpty()) {
                    return "";
                }
                Function<StarSystem, String> provider = cls.equals("PlanetTypeColumn") ? null
                        : Reflect.get(col, "valueProvider");
                return provider == null ? sys.getAttribute(attr) : provider.apply(sys);
            }
        }
    }

    /**
     * Declares the table in its own stop: the header row (sort buttons), then
     * the rows. The primary cell of a row is its name column (or the first
     * column with text); the row-number column is the row's position.
     */
    static void build(GraphBuilder b, Object prefix, String title, SystemListingUI ui, RowClick click,
            RowState state, Supplier<List<String>> rowHints, Function<StarSystem, List<GraphSheet.CellAt>> extraCells) {
        build(b, prefix, title, ui, click, state, rowHints, null, extraCells, null);
    }

    /** As above; start is the row focus lands on when the table's stop is entered fresh (the anchor row). */
    static void build(GraphBuilder b, Object prefix, String title, SystemListingUI ui, RowClick click,
            RowState state, Supplier<List<String>> rowHints, String[] extraHeaders,
            Function<StarSystem, List<GraphSheet.CellAt>> extraCells, StarSystem start) {
        List<SystemListingUI.Column> cols = columns(ui);
        List<SystemListingUI.Column> shown = new ArrayList<SystemListingUI.Column>();
        SystemListingUI.Column nameCol = null;
        for (SystemListingUI.Column c : cols) {
            String cls = c.getClass().getSimpleName();
            if (cls.equals("RowNumColumn") || cls.equals("SystemSetTransportsColumn")) {
                continue; // the row's position says it
            }
            if (nameCol == null && (cls.equals("SystemNameColumn") || "NAME".equals(attributeKey(c)))) {
                nameCol = c;
                continue;
            }
            shown.add(c);
        }
        if (nameCol == null && !shown.isEmpty()) {
            nameCol = shown.remove(0);
        }
        final SystemListingUI.Column primaryCol = nameCol;
        String[] headers = new String[shown.size() + (extraHeaders == null ? 0 : extraHeaders.length)];
        for (int i = 0; i < shown.size(); i++) {
            headers[i] = header(shown.get(i));
        }
        for (int i = 0; extraHeaders != null && i < extraHeaders.length; i++) {
            headers[shown.size() + i] = extraHeaders[i];
        }
        GraphSheet sheet = new GraphSheet(b, CompositeKey.of(prefix, "table"));
        sheet.region(title, headers);

        // The header row: each header sorts by its column (the game's header click).
        if (primaryCol != null) {
            NodeVtable head = sortNode(ui, primaryCol, true);
            List<GraphSheet.CellAt> heads = new ArrayList<GraphSheet.CellAt>();
            for (int i = 0; i < shown.size(); i++) {
                heads.add(new GraphSheet.CellAt(i + 1, sortNode(ui, shown.get(i), false)));
            }
            sheet.rowAt(head, "header", heads);
        }

        final List<StarSystem> systems = new ArrayList<StarSystem>(systems(ui));
        final int count = systems.size();
        for (int r = 0; r < count; r++) {
            final StarSystem sys = systems.get(r);
            NodeVtable primary = new NodeVtable();
            primary.controlType = ControlTypes.TEXT;
            List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
            parts.add(new NodeAnnouncement(() -> primaryCol == null ? "" : value(ui, primaryCol, sys), false,
                    AnnouncementKinds.LABEL));
            parts.add(new NodeAnnouncement(() -> state == null ? null : String.join(", ", state.parts(sys)), true,
                    AnnouncementKinds.STATE));
            parts.add(NodeAnnouncement.kinded(() -> Loc.get("ui", "position", "index",
                    systems(ui).indexOf(sys) + 1, "count", systems(ui).size()), AnnouncementKinds.POSITION));
            if (rowHints != null) {
                parts.add(NodeAnnouncement.kinded(() -> String.join(". ", rowHints.get()), Hints.KIND));
                primary.details = rowHints;
            }
            primary.announcements = parts;
            primary.speaksOwnPosition = true;
            primary.subject = sys;
            primary.onFocus = () -> scrollTo(ui, sys);
            primary.onClick = (button, mods) -> {
                if (W.busy()) {
                    return;
                }
                click.click(sys, button, mods);
            };
            primary.onActivate = () -> primary.onClick.click(1, 0);
            primary.searchText = () -> primaryCol == null ? "" : value(ui, primaryCol, sys);
            primary.hotspot = cellSpot(ui, sys, primaryCol);
            List<GraphSheet.CellAt> cells = new ArrayList<GraphSheet.CellAt>();
            for (int i = 0; i < shown.size(); i++) {
                final SystemListingUI.Column col = shown.get(i);
                NodeVtable cell = new NodeVtable();
                cell.controlType = ControlTypes.TEXT;
                cell.announcements = Arrays.asList(new NodeAnnouncement(() -> {
                    String v = value(ui, col, sys);
                    return v == null || v.trim().isEmpty() ? GraphSheet.blankWord : v.trim();
                }, true, AnnouncementKinds.LABEL));
                cell.onFocus = () -> scrollTo(ui, sys);
                cell.onClick = primary.onClick;
                cell.subject = sys;
                cell.hotspot = cellSpot(ui, sys, col);
                cells.add(new GraphSheet.CellAt(i + 1, cell));
            }
            if (extraCells != null) {
                for (GraphSheet.CellAt extra : extraCells.apply(sys)) {
                    extra.vtable.column = shown.size() + extra.col;
                    cells.add(new GraphSheet.CellAt(shown.size() + extra.col, extra.vtable));
                }
            }
            sheet.rowAt(primary, sys, cells);
            if (sys == start) {
                b.setStart(rotpa.core.graph.ControlId.referenced(sys,
                        CompositeKey.of(CompositeKey.of(prefix, "table"), "row", sys, 0)));
            }
        }
        sheet.finish();
    }

    private static NodeVtable sortNode(SystemListingUI ui, SystemListingUI.Column col, boolean first) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        Supplier<String> state = () -> Reflect.get(ui, "selectedColumn") == col ? Loc.get("ui", "empire.sorted") : null;
        vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                // A header cell's column is said by the move onto it (the sheet's edge label).
                new NodeAnnouncement(() -> first ? Loc.get("ui", "empire.sort_by", "column", header(col))
                        : Loc.get("ui", "empire.sort"), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(state, true, AnnouncementKinds.STATE)));
        vt.searchText = () -> header(col);
        // The header's help (headerKey_HELP) is the On-demand Advisor's, shown only while it is on.
        vt.details = () -> new ArrayList<String>(Arrays.asList(header(col)));
        vt.onActivate = () -> {
            if (W.busy()) {
                return;
            }
            if (!sortable(col)) {
                Speech.say(Loc.get("ui", "empire.not_sortable", "column", header(col)));
                return;
            }
            col.click();
            ui.repaint();
            List<StarSystem> now = systems(ui);
            String firstName = now.isEmpty() ? "" : W.join(value(ui, nameColumn(ui), now.get(0)),
                    value(ui, col, now.get(0)));
            Speech.say(Loc.get("ui", "empire.sorted_by", "column", header(col), "first", firstName));
        };
        vt.hotspot = new Hotspot(ui, () -> {
            Integer x = Reflect.get(col, "x");
            Integer h = Reflect.call(ui, "rowHeight");
            return x == null || h == null ? null : new Rectangle(x, 0, col.width(), h);
        });
        return vt;
    }

    // The column has a sort comparator (SystemDataColumn.enabled, Column.click's sort).
    private static boolean sortable(SystemListingUI.Column col) {
        String cls = col.getClass().getSimpleName();
        if (cls.equals("RowNumColumn") || cls.equals("SystemSetTransportsColumn")) {
            return false;
        }
        return Reflect.get(col, "comp") != null;
    }

    private static SystemListingUI.Column nameColumn(SystemListingUI ui) {
        for (SystemListingUI.Column c : columns(ui)) {
            if (c.getClass().getSimpleName().equals("SystemNameColumn")) {
                return c;
            }
        }
        List<SystemListingUI.Column> all = columns(ui);
        return all.size() > 1 ? all.get(1) : all.isEmpty() ? null : all.get(0);
    }

    /** Where the game draws a system's cell (its row, the column's x), whether or not it is scrolled into view. */
    private static Hotspot cellSpot(SystemListingUI ui, StarSystem sys, SystemListingUI.Column col) {
        return new Hotspot(ui, () -> {
            Rectangle row = rowArea(ui, sys);
            if (row == null) {
                return null;
            }
            if (col == null) {
                return row;
            }
            Integer x = Reflect.get(col, "x");
            return x == null ? row : new Rectangle(x, row.y, col.width(), row.height);
        });
    }

    /** The row's area on the list (SystemListingUI.paintComponent's row layout). */
    static Rectangle rowArea(SystemListingUI ui, StarSystem sys) {
        Integer h = Reflect.call(ui, "rowHeight");
        Integer startY = Reflect.get(ui, "startY");
        int i = systems(ui).indexOf(sys);
        if (h == null || startY == null || i < 0) {
            return null;
        }
        int top = h + i * h - startY; // below the header row
        return new Rectangle(0, top, ui.getWidth(), h);
    }

    /** Scrolls the game's list (its startY) so the row is drawn whole, as its wheel would. */
    static void scrollTo(SystemListingUI ui, StarSystem sys) {
        Integer h = Reflect.call(ui, "rowHeight");
        Integer startY = Reflect.get(ui, "startY");
        Integer maxY = Reflect.get(ui, "maxY");
        int i = systems(ui).indexOf(sys);
        if (h == null || startY == null || maxY == null || i < 0) {
            ModLog.error("colony table: cannot scroll to " + sys, null);
            return;
        }
        int listH = ui.getHeight() - h;
        int top = i * h;
        int next = startY;
        if (top < next) {
            next = top;
        } else if (top + h > next + listH) {
            next = top + h - listH;
        }
        next = Math.max(0, Math.min(maxY, next));
        if (next != startY) {
            Reflect.set(ui, "startY", next);
            ui.repaint();
        }
    }

    static Component owner(SystemListingUI ui) {
        return ui;
    }
}
