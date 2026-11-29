package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphSheet;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * The restart picker (SelectRestartEmpireUI, a glass pane over the load
 * screen in restart-with-new-options mode, reached from galaxy setup's
 * Restart): the old game's empires as a table (empire, homeworld, species,
 * abilities, value), Enter on one plays it, then Select and Cancel. Focus on
 * a row moves the game's own selection there, and Enter passes the row's own
 * index to the game's setOpponent (its double-click passes the window row,
 * which is wrong once the list has scrolled).
 */
public final class RestartEmpireScreen extends AccessScreen {
    private static final String CLASS = "rotp.ui.game.SelectRestartEmpireUI";

    @Override
    public String key() {
        return "restart-empire";
    }

    @Override
    public int layer() {
        return 20;
    }

    private static BasePanel picker() {
        RotPUI ui = RotPUI.instance();
        BasePanel glass = ui == null ? null : ui.glassPane();
        return glass != null && CLASS.equals(glass.getClass().getName()) && glass.isShowing() ? glass : null;
    }

    @Override
    public boolean isActive() {
        return picker() != null;
    }

    @Override
    public String screenName() {
        return GameText.t("SETUP_SELECT_EMPIRE_TITLE");
    }

    @Override
    public Object initialFocusStop() {
        return "empires";
    }

    @Override
    public void build(GraphBuilder b) {
        final BasePanel ui = picker();
        if (ui == null) {
            return;
        }
        if (Boolean.TRUE.equals(Reflect.get(ui, "loading"))) {
            b.beginStop("loading");
            b.addItem(ControlId.structural(CompositeKey.of("restart-empire", "loading")),
                    ErrorScreens.line(GameText.t("LOAD_GAME_LOADING")));
            return;
        }
        List<String> empires = Reflect.get(ui, "empireList");
        List<String> homes = Reflect.get(ui, "homeworldList");
        List<String> races = Reflect.get(ui, "raceList");
        List<String> abilities = Reflect.get(ui, "abilitiesList");
        List<Integer> values = Reflect.get(ui, "valueList");
        b.beginStop("empires");
        if (empires != null && homes != null && races != null && abilities != null && values != null) {
            GraphSheet sheet = new GraphSheet(b, CompositeKey.of("restart-empire", "rows"));
            sheet.region(GameText.t("SETUP_SELECT_EMPIRE_TITLE"), new String[] {
                    GameText.t("SETUP_SELECT_EMPIRE_HOME"), GameText.t("SETUP_SELECT_EMPIRE_RACE"),
                    GameText.t("SETUP_SELECT_EMPIRE_ABILITIES"), GameText.t("SETUP_SELECT_EMPIRE_VALUE")});
            int n = Math.min(empires.size(), Math.min(homes.size(), Math.min(races.size(),
                    Math.min(abilities.size(), values.size()))));
            for (int i = 0; i < n; i++) {
                final int index = i;
                final String name = empires.get(i);
                NodeVtable primary = new NodeVtable();
                primary.controlType = ControlTypes.TEXT;
                final int count = n;
                primary.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> name, AnnouncementKinds.LABEL),
                        NodeAnnouncement.kinded(() -> Loc.get("ui", "position", "index", index + 1, "count", count),
                                AnnouncementKinds.POSITION));
                primary.speaksOwnPosition = true;
                primary.onFocus = () -> select(ui, index);
                primary.onActivate = () -> play(ui, index);
                primary.hotspot = SaveFileTable.row(ui, index);
                String[] cells = {homes.get(i), races.get(i), abilities.get(i), String.valueOf(values.get(i))};
                List<GraphSheet.CellAt> at = new ArrayList<GraphSheet.CellAt>();
                for (int c = 0; c < cells.length; c++) {
                    NodeVtable cell = ErrorScreens.line(cells[c]);
                    cell.onFocus = () -> select(ui, index);
                    cell.hotspot = primary.hotspot;
                    at.add(new GraphSheet.CellAt(c + 1, cell));
                }
                sheet.rowAt(primary, CompositeKey.of("empire", i), at);
            }
            sheet.finish();
        }
        b.beginStop("buttons");
        b.startRow();
        NodeVtable select = LoadGameScreen.button(() -> GameText.t("SETUP_SELECT_EMPIRE_SELECT_BUTTON"), () -> {
            Integer sel = Reflect.get(ui, "selectedOpponent");
            play(ui, sel == null ? -1 : sel);
        });
        select.hotspot = SaveFileTable.area(ui, "loadBox");
        b.addItem(ControlId.structural(CompositeKey.of("restart-empire", "select")), select);
        NodeVtable cancel = LoadGameScreen.button(() -> GameText.t("SETUP_SELECT_EMPIRE_CANCEL_BUTTON"),
                () -> Reflect.call(ui, "cancelSelect"));
        cancel.hotspot = SaveFileTable.area(ui, "cancelBox");
        b.addItem(ControlId.structural(CompositeKey.of("restart-empire", "cancel")), cancel);
        b.endRow();
    }

    // The game's own Up/Down steps (scrollUp/scrollDown) to the row.
    private static void select(BasePanel ui, int index) {
        for (int guard = 0; guard < 1000; guard++) {
            Integer sel = Reflect.get(ui, "selectedOpponent");
            if (sel == null || sel < 0 || sel == index) {
                return;
            }
            Reflect.call(ui, sel < index ? "scrollDown" : "scrollUp");
            Integer after = Reflect.get(ui, "selectedOpponent");
            if (sel.equals(after)) {
                rotpa.contracts.ModLog.error("restart picker: selection stuck at " + sel, null);
                return;
            }
        }
    }

    private static void play(BasePanel ui, int index) {
        if (index < 0) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        Reflect.call(ui, "setOpponent", new Class<?>[] {int.class}, index);
    }
}
