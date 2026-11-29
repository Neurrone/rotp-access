package rotpa.module.screens;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.text.JTextComponent;

import rotp.ui.game.SaveGameUI;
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
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;

/**
 * Save game (SaveGameUI): the save name (the game's own text field, which
 * the game focuses when the screen opens: type, then Enter saves, as the
 * game binds it; Escape leaves the field), the sort buttons, the existing
 * saves as a table (Enter on one copies its name into the field, as the
 * game's click does; saving then overwrites it, with no confirmation, as in
 * the game), then Save and Cancel.
 */
public final class SaveGameScreen extends GameScreen {
    private static final ControlId NAME = ControlId.structural(CompositeKey.of("save-game", "name"));

    public SaveGameScreen() {
        super(SaveGameUI.class);
    }

    @Override
    public String key() {
        return "save-game";
    }

    @Override
    public String screenName() {
        return GameText.t("SAVE_GAME_TITLE");
    }

    @Override
    public void build(GraphBuilder b) {
        final SaveGameUI ui = (SaveGameUI) panel();
        if (ui == null) {
            return; // another panel took over since the screen was chosen
        }
        if (Boolean.TRUE.equals(Reflect.get(ui, "saving"))) {
            b.beginStop("saving");
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT;
            vt.announcements = Arrays.asList(NodeAnnouncement.of(GameText.t("SAVE_GAME_SAVING")));
            b.addItem(ControlId.structural(CompositeKey.of("save-game", "saving")), vt);
            return;
        }
        final JTextComponent field = Reflect.get(ui, "newFileField");
        b.beginStop("name");
        if (field != null) {
            TextEdit.Spec spec = new TextEdit.Spec(() -> Loc.get("ui", "save.file_name"), null, null, false);
            NodeVtable vt = TextEdit.node(field, spec, () -> TextEdit.isFocused(field)
                    ? Hints.of().add("hint.enter", GameText.t("SAVE_GAME_OK")).lines()
                    : Collections.<String>emptyList());
            vt.hotspot = new rotpa.module.game.Hotspot(field,
                    () -> new java.awt.Rectangle(0, 0, field.getWidth(), field.getHeight()));
            b.addItem(NAME, vt);
            b.setStart(NAME);
        }
        SaveFileTable.sortButtons(b, ui, "save-game", "SAVE_GAME_FILENAME", "SAVE_GAME_SIZE", "SAVE_GAME_DATE", 1);
        // Row 0 of the game's list is the empty new-file row the field sits on.
        SaveFileTable.rows(b, ui, "save-game", GameText.t("SAVE_GAME_TITLE"), 1, i -> SaveFileTable.reveal(ui, i), i -> {
            List<String> names = Reflect.get(ui, "saveFiles");
            if (field == null || names == null || i >= names.size()) {
                return;
            }
            field.setText(names.get(i).trim());
            Speech.say(Loc.get("ui", "save.name_set", "name", field.getText()));
        });
        b.beginStop("buttons");
        b.startRow();
        // The turn and year the game writes either side of the buttons
        // (FileListingPanel.paintComponent; its words are hard-coded English there).
        b.addItem(ControlId.structural(CompositeKey.of("save-game", "turn")), info(ui,
                () -> "Turn: " + rotp.model.game.GameSession.instance().galaxy().currentTurn(), true));
        NodeVtable save = LoadGameScreen.button(() -> GameText.t("SAVE_GAME_OK"), () -> save(ui, field));
        save.hotspot = SaveFileTable.area(ui, "saveBox");
        b.addItem(ControlId.structural(CompositeKey.of("save-game", "save")), save);
        NodeVtable cancel = LoadGameScreen.button(() -> GameText.t("SAVE_GAME_CANCEL"), ui::cancelSave);
        cancel.hotspot = SaveFileTable.area(ui, "cancelBox");
        b.addItem(ControlId.structural(CompositeKey.of("save-game", "cancel")), cancel);
        b.addItem(ControlId.structural(CompositeKey.of("save-game", "year")), info(ui,
                () -> "Year: " + rotp.model.game.GameSession.instance().galaxy().currentYear(), false));
        b.endRow();
    }

    // A line of text by the buttons: left of Save (the turn) or right of Cancel (the year).
    private static NodeVtable info(final SaveGameUI ui, java.util.function.Supplier<String> text, final boolean left) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(text, AnnouncementKinds.LABEL));
        final java.awt.Component listing = Reflect.get(ui, "listingPanel");
        vt.hotspot = new rotpa.module.game.Hotspot(ui, () -> {
            java.awt.Rectangle list = listing == null ? null : Reflect.get(listing, "listBox");
            java.awt.Rectangle save = Reflect.get(ui, "saveBox");
            java.awt.Rectangle cancel = Reflect.get(ui, "cancelBox");
            if (list == null || save == null || cancel == null) {
                return null;
            }
            int x = left ? list.x : cancel.x + cancel.width;
            int w = left ? save.x - list.x : list.x + list.width - x;
            return new java.awt.Rectangle(x, save.y, w, save.height);
        });
        return vt;
    }

    // The game's own Save (SaveGameUI.saveGame()): an empty name does nothing there.
    private static void save(SaveGameUI ui, JTextComponent field) {
        if (field == null || field.getText().trim().isEmpty()) {
            Speech.say(Loc.get("ui", "save.no_name"));
            return;
        }
        Reflect.call(ui, "saveGame");
    }
}
