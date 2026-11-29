package rotpa.module.screens;

import java.util.Arrays;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotp.ui.game.LoadGameUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * Load game (LoadGameUI, also the restart-with-new-options file pick): the
 * save and backup directories as tabs (when a backup directory exists), the
 * sort buttons, every save as a table row (name, size, date), then Load and
 * Cancel. Focus on a row moves the game's own selection there; Enter on a
 * row loads it, by the game's loadGame, so the game's double-click quirk
 * (which loads the previous selection) never applies.
 */
public final class LoadGameScreen extends GameScreen {
    public LoadGameScreen() {
        super(LoadGameUI.class);
    }

    @Override
    public String key() {
        return "load-game";
    }

    @Override
    public String screenName() {
        return GameText.t("LOAD_GAME_TITLE");
    }

    @Override
    public Object initialFocusStop() {
        return "files";
    }

    @Override
    public void build(GraphBuilder b) {
        final LoadGameUI ui = (LoadGameUI) panel();
        if (ui == null) {
            return; // another panel took over since the screen was chosen
        }
        if (Boolean.TRUE.equals(Reflect.get(ui, "loading"))) {
            b.beginStop("loading");
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT;
            vt.announcements = Arrays.asList(NodeAnnouncement.of(GameText.t("LOAD_GAME_LOADING")));
            b.addItem(ControlId.structural(CompositeKey.of("load-game", "loading")), vt);
            return;
        }
        if (Boolean.TRUE.equals(Reflect.get(ui, "hasBackupDir"))) {
            b.beginStop("dirs");
            b.startRow();
            dirTab(b, ui, "save", "saveDirInfo", false, "saveDirBox");
            dirTab(b, ui, "backup", "backupDirInfo", true, "backupDirBox");
            b.endRow();
        }
        SaveFileTable.sortButtons(b, ui, "load-game", "LOAD_GAME_FILENAME", "LOAD_GAME_SIZE", "LOAD_GAME_DATE");
        SaveFileTable.rows(b, ui, "load-game", GameText.t("LOAD_GAME_TITLE"), 0,
                i -> SaveFileTable.select(ui, i),
                i -> {
                    SaveFileTable.select(ui, i);
                    load(ui);
                });
        b.beginStop("buttons");
        b.startRow();
        NodeVtable load = button(() -> GameText.t("LOAD_GAME_OK"), () -> load(ui));
        load.announcements = Arrays.asList(load.announcements.get(0), NodeAnnouncement.kinded(
                () -> canLoad(ui) ? null : Loc.get("ui", "state.unavailable"), AnnouncementKinds.ENABLED));
        load.hotspot = SaveFileTable.area(ui, "loadBox");
        b.addItem(ControlId.structural(CompositeKey.of("load-game", "load")), load);
        NodeVtable cancel = button(() -> GameText.t("LOAD_GAME_CANCEL"), ui::cancelLoad);
        cancel.hotspot = SaveFileTable.area(ui, "cancelBox");
        b.addItem(ControlId.structural(CompositeKey.of("load-game", "cancel")), cancel);
        b.endRow();
    }

    private static boolean canLoad(LoadGameUI ui) {
        String f = Reflect.get(ui, "selectedFile");
        return f != null && !f.isEmpty();
    }

    private static void load(LoadGameUI ui) {
        if (!canLoad(ui)) {
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        String file = Reflect.get(ui, "selectedFile");
        ui.loadGame(file);
    }

    // The game's directory tabs: each shows its file count; moving onto the
    // other one switches the listing (LoadGameUI.toggleSaveBackupListing).
    private static void dirTab(GraphBuilder b, final BasePanel ui, String key, final String infoField,
            final boolean backups, String boxField) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TAB;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> Reflect.get(ui, infoField),
                AnnouncementKinds.LABEL));
        vt.selected = () -> backups == Boolean.TRUE.equals(Reflect.get(ui, "showingBackups"));
        // As tabs do, moving onto one shows it (the game's click on it).
        vt.onFocus = () -> {
            if (backups != Boolean.TRUE.equals(Reflect.get(ui, "showingBackups"))) {
                Reflect.call(ui, "toggleSaveBackupListing");
            }
        };
        vt.onActivate = vt.onFocus;
        vt.hotspot = SaveFileTable.area(ui, boxField);
        b.addItem(ControlId.structural(CompositeKey.of("load-game", "dir", key)), vt);
    }

    static NodeVtable button(Supplier<String> label, Runnable action) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        vt.onActivate = action;
        return vt;
    }
}
