package rotpa.module.design;

import java.util.ArrayList;
import java.util.List;

import rotp.model.ships.ShipComponent;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.design.DesignSelectionUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.GameControls;
import rotpa.module.game.Reflect;

/**
 * A component picker of the design screen (the Design*SelectionUI glass
 * panes: engine, computer, armor, shield, ECM, maneuver, weapon, special).
 * Its rows are a list, each the component's type and then every column the
 * picker draws ("Space: 12"); the current one is selected. Enter takes the
 * row through the picker's own select and closes it, as its click does; the
 * design screen then reads the part's new value and the totals back. The
 * column headers, which sort the list on click, follow as a second section.
 * Escape is the picker's own (it closes without a change).
 */
final class PickerScreen extends AccessScreen {
    @Override
    public String key() {
        return "design-picker";
    }

    @Override
    public int layer() {
        return 20;
    }

    // The picker's own Up/Down change the selected component.
    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    private static DesignSelectionUI pane() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.glassPane();
        return p instanceof DesignSelectionUI && p.isVisible() ? (DesignSelectionUI) p : null;
    }

    @Override
    public boolean isActive() {
        return pane() != null;
    }

    @Override
    public Object occasion() {
        return pane();
    }

    @Override
    public String screenName() {
        DesignSelectionUI p = pane();
        String title = p == null ? null : Reflect.call(p, "title");
        return title;
    }

    private static List<ShipComponent> components(DesignSelectionUI p) {
        List<ShipComponent> list = Reflect.call(p, "components");
        return list == null ? new ArrayList<ShipComponent>() : list;
    }

    private static int columns(DesignSelectionUI p) {
        Integer n = Reflect.call(p, "numColumns");
        return n == null ? 0 : n;
    }

    private static String header(DesignSelectionUI p, int i) {
        String h = Calls.call(p, "header", i);
        return h == null ? "" : h;
    }

    private static String value(DesignSelectionUI p, int row, int col) {
        Integer bank = Reflect.call(p, "bank");
        String v = Calls.call(p, "value", row, col, bank == null ? 0 : bank);
        return v == null ? "" : v;
    }

    @Override
    public void build(GraphBuilder b) {
        final DesignSelectionUI p = pane();
        if (p == null) {
            return;
        }
        List<ShipComponent> comps = components(p);
        b.beginStop("components");
        for (int i = 0; i < comps.size(); i++) {
            b.addItem(ControlId.referenced(comps.get(i), CompositeKey.of("picker", comps.get(i).name(), i)),
                    row(p, comps.get(i)));
        }
        b.beginStop("sort");
        for (int c = 0; c < columns(p); c++) {
            final int col = c;
            NodeVtable vt = GameControls.button(() -> Loc.get("ui", "design.sort_by", "column", header(p, col)),
                    null, null);
            vt.onActivate = () -> {
                Calls.call(p, "sortByColumn", col);
                p.repaint();
            };
            vt.stateText = () -> Loc.get("ui", "design.sorted", "column", header(p, col));
            vt.hotspot = new rotpa.module.game.Hotspot(p, () -> {
                List<java.awt.Rectangle> boxes = Reflect.get(p, "sortingBoxes");
                return boxes == null || col >= boxes.size() ? null : boxes.get(col);
            });
            b.addItem(ControlId.structural(CompositeKey.of("picker", "sort", c)), vt);
        }
    }

    // The row's index is looked up afresh at every use: sorting reorders the list.
    private NodeVtable row(final DesignSelectionUI p, final ShipComponent comp) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.RADIO;
        vt.subject = comp;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(() -> cell(p, comp, 0), false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> isCurrent(p, comp) ? Loc.get("ui", "state.selected") : null, true,
                AnnouncementKinds.SELECTED));
        // The row's other columns, as drawn: readout, not a tooltip.
        parts.add(NodeAnnouncement.kinded(() -> String.join(", ", otherCells(p, comp)), "cells"));
        vt.announcements = parts;
        vt.selected = () -> isCurrent(p, comp);
        vt.searchText = () -> cell(p, comp, 0);
        vt.details = () -> otherCells(p, comp);
        vt.onFocus = () -> reveal(p, comp);
        vt.hotspot = new rotpa.module.game.Hotspot(p, () -> {
            List<java.awt.Rectangle> boxes = Reflect.get(p, "selectionBoxes");
            Integer start = Reflect.get(p, "startIndex");
            int row = components(p).indexOf(comp) - (start == null ? 0 : start);
            return boxes == null || row < 0 || row >= boxes.size() ? null : boxes.get(row);
        });
        vt.onActivate = () -> {
            int idx = components(p).indexOf(comp);
            if (idx < 0) {
                rotpa.contracts.ModLog.error("picker row no longer in the list: " + comp, null);
                rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            p.softClick();
            Calls.call(p, "select", idx);
            p.disableGlassPane();
        };
        return vt;
    }

    // The picker shows 30 rows from its startIndex: move that window (the
    // game's own scroll position; its arrows also change the selection, so
    // they are not used) so the row is drawn, then hover it.
    private static void reveal(DesignSelectionUI p, ShipComponent comp) {
        int idx = components(p).indexOf(comp);
        Integer start = Reflect.get(p, "startIndex");
        Integer max = Reflect.get(p, "MAX_LIST_SIZE");
        if (idx < 0 || start == null || max == null) {
            return;
        }
        int want = start;
        if (idx < start) {
            want = idx;
        } else if (idx >= start + max) {
            want = idx - max + 1;
        }
        if (want != start) {
            try {
                java.lang.reflect.Field f = DesignSelectionUI.class.getDeclaredField("startIndex");
                f.setAccessible(true);
                f.setInt(p, want);
            } catch (ReflectiveOperationException e) {
                rotpa.contracts.ModLog.error("cannot scroll the design picker", e);
                return;
            }
            p.paintImmediately(0, 0, p.getWidth(), p.getHeight());
        }
        List<java.awt.Rectangle> boxes = Reflect.get(p, "selectionBoxes");
        int row = idx - want;
        if (boxes != null && row >= 0 && row < boxes.size()) {
            rotpa.module.game.Mouse.hover(p, rotpa.module.game.Mouse.center(boxes.get(row)));
        }
    }

    private static boolean isCurrent(DesignSelectionUI p, ShipComponent comp) {
        return comp == Reflect.call(p, "selectedComponent");
    }

    private static String cell(DesignSelectionUI p, ShipComponent comp, int col) {
        int idx = components(p).indexOf(comp);
        return idx < 0 ? "" : GameControls.clean(value(p, idx, col));
    }

    private static List<String> otherCells(DesignSelectionUI p, ShipComponent comp) {
        List<String> cells = new ArrayList<String>();
        for (int c = 1; c < columns(p); c++) {
            String v = cell(p, comp, c);
            if (!v.isEmpty()) {
                cells.add(Loc.get("ui", "design.pair", "label", header(p, c), "value", v));
            }
        }
        return cells;
    }
}
