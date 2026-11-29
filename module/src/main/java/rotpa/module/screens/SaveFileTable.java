package rotpa.module.screens;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphSheet;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;

/**
 * What the load and save screens share: the game's sortable file list
 * (LoadGameUI / SaveGameUI keep it in parallel package-private lists, sizes
 * and dates as the game formats them for drawing) read as a table, the whole
 * list rather than the game's 20-row window, and the three sort buttons.
 */
final class SaveFileTable {
    private SaveFileTable() {
    }

    // LoadGameUI/SaveGameUI sort orders (their SORT_* constants).
    private static final int FN_UP = 1;
    private static final int FN_DN = 2;
    private static final int DT_UP = 3;
    private static final int DT_DN = 4;
    private static final int SZ_UP = 5;
    private static final int SZ_DN = 6;

    /** The sort buttons: labelKeys are the game's for name, size and date, in its drawing order. */
    static void sortButtons(GraphBuilder b, final BasePanel ui, String prefix, String nameKey, String sizeKey,
            String dateKey) {
        b.beginStop("sort");
        sortButton(b, ui, prefix, "name", nameKey, "sortByFileName", FN_UP, FN_DN, "sort.name_up", "sort.name_down",
                "fileNameBox");
        sortButton(b, ui, prefix, "size", sizeKey, "sortBySize", SZ_UP, SZ_DN, "sort.size_up", "sort.size_down",
                "fileSizeBox");
        sortButton(b, ui, prefix, "date", dateKey, "sortByDate", DT_UP, DT_DN, "sort.date_up", "sort.date_down",
                "fileDateBox");
    }

    private static void sortButton(GraphBuilder b, final BasePanel ui, String prefix, String key,
            final String labelKey, final String method, final int up, final int down, final String upWord,
            final String downWord, final String boxField) {
        final Supplier<String> state = () -> {
            Integer order = Reflect.get(ui, "sortOrder");
            if (order == null) {
                return null;
            }
            return order == up ? Loc.get("ui", "sort.sorted", "order", Loc.get("ui", upWord))
                    : order == down ? Loc.get("ui", "sort.sorted", "order", Loc.get("ui", downWord)) : null;
        };
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> GameText.t(labelKey), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(state, AnnouncementKinds.VALUE));
        vt.onActivate = () -> Reflect.call(ui, method);
        vt.stateText = state;
        vt.hotspot = area(ui, boxField);
        b.addItem(ControlId.structural(CompositeKey.of(prefix, "sort", key)), vt);
    }

    /**
     * The file rows from first (index into the game's lists) on, as a table
     * of name, size and date. onFocus(i) runs when focus lands on row i;
     * onActivate(i) is the row's Enter.
     */
    static void rows(GraphBuilder b, final BasePanel ui, String prefix, String title, int first,
            final IntConsumer onFocus, final IntConsumer onActivate) {
        final List<String> names = Reflect.get(ui, "saveFiles");
        final List<Long> sizes = Reflect.get(ui, "saveSizes");
        final List<String> dates = Reflect.get(ui, "saveDates");
        b.beginStop("files");
        if (names == null || sizes == null || dates == null) {
            return;
        }
        GraphSheet sheet = new GraphSheet(b, CompositeKey.of(prefix, "files"));
        sheet.region(title, new String[] {Loc.get("ui", "column.size"), Loc.get("ui", "column.date")});
        int count = Math.min(names.size(), Math.min(sizes.size(), dates.size()));
        if (count <= first) {
            NodeVtable none = new NodeVtable();
            none.controlType = ControlTypes.TEXT;
            none.announcements = Arrays.asList(NodeAnnouncement.of(Loc.get("ui", "files.none")));
            sheet.line(none);
            sheet.finish();
            return;
        }
        for (int i = first; i < count; i++) {
            final int index = i;
            final String name = names.get(i);
            NodeVtable primary = new NodeVtable();
            primary.controlType = ControlTypes.TEXT;
            primary.announcements = Arrays.asList(
                    NodeAnnouncement.kinded(() -> name, AnnouncementKinds.LABEL),
                    NodeAnnouncement.kinded(() -> Loc.get("ui", "position", "index", index - first + 1,
                            "count", count - first), AnnouncementKinds.POSITION));
            primary.speaksOwnPosition = true;
            primary.onFocus = () -> onFocus.accept(index);
            primary.onActivate = () -> onActivate.accept(index);
            primary.hotspot = row(ui, index);
            final String size = ui.shortFmt((float) sizes.get(i).longValue());
            final String date = dates.get(i);
            List<GraphSheet.CellAt> cells = new ArrayList<GraphSheet.CellAt>();
            NodeVtable sizeCell = cell(() -> size, index, onFocus);
            NodeVtable dateCell = cell(() -> date, index, onFocus);
            sizeCell.hotspot = primary.hotspot;
            dateCell.hotspot = primary.hotspot;
            cells.add(new GraphSheet.CellAt(1, sizeCell));
            cells.add(new GraphSheet.CellAt(2, dateCell));
            sheet.rowAt(primary, name, cells);
        }
        sheet.finish();
    }

    /** A shape field of the panel (a button, a tab), where the game last drew it. */
    static Hotspot area(final BasePanel ui, final String field) {
        return new Hotspot(ui, () -> {
            java.awt.Shape s = Reflect.get(ui, field);
            return s == null ? null : s.getBounds();
        });
    }

    /**
     * Where the game draws list entry index (LoadGameUI, SaveGameUI and
     * SelectRestartEmpireUI alike): row index-start of its listing panel's
     * 20-row window (gameBox), or nowhere while scrolled out of it.
     */
    static Hotspot row(final BasePanel ui, final int index) {
        final java.awt.Component listing = Reflect.get(ui, "listingPanel");
        return new Hotspot(listing, () -> {
            Rectangle[] boxes = Reflect.get(listing, "gameBox");
            Integer start = Reflect.get(ui, "start");
            if (boxes == null || start == null) {
                return null;
            }
            int k = index - start;
            return k >= 0 && k < boxes.length ? boxes[k] : null;
        });
    }

    private static NodeVtable cell(Supplier<String> text, final int index, final IntConsumer onFocus) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(text, AnnouncementKinds.LABEL));
        vt.onFocus = () -> onFocus.accept(index);
        return vt;
    }

    /**
     * Brings file index into the save screen's window (rows start+1 to
     * start+19 under the fixed new-file row) with the game's own Up/Down
     * steps, which scroll the window (and move its highlight, if any).
     */
    static void reveal(BasePanel ui, int index) {
        for (int guard = 0; guard < 10000; guard++) {
            Integer start = Reflect.get(ui, "start");
            if (start == null) {
                return;
            }
            boolean above = index < start + 1;
            boolean below = index > start + WINDOW - 1;
            if (!above && !below) {
                return;
            }
            Reflect.call(ui, above ? "scrollUp" : "scrollDown");
            Integer after = Reflect.get(ui, "start");
            if (start.equals(after)) {
                ModLog.error("save list: the game's window stuck at " + start + " short of " + index, null);
                return;
            }
        }
    }

    // The game's list window (SaveGameUI.MAX_FILES).
    private static final int WINDOW = 20;

    /**
     * Moves the game's own selection to file index with its own Up/Down steps
     * (scrollUp/scrollDown move the selection one file, scrolling the 20-row
     * window as needed), so the sighted list shows what focus is on.
     */
    static void select(BasePanel ui, int index) {
        for (int guard = 0; guard < 10000; guard++) {
            Integer start = Reflect.get(ui, "start");
            Integer sel = Reflect.get(ui, "selectIndex");
            if (start == null || sel == null || sel < 0) {
                return;
            }
            int current = start + sel;
            if (current == index) {
                return;
            }
            Reflect.call(ui, current < index ? "scrollDown" : "scrollUp");
            Integer start2 = Reflect.get(ui, "start");
            Integer sel2 = Reflect.get(ui, "selectIndex");
            if (start.equals(start2) && sel.equals(sel2)) {
                ModLog.error("file list: the game's selection stuck at " + current + " short of " + index, null);
                return;
            }
        }
    }
}
