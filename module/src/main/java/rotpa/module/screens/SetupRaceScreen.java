package rotpa.module.screens;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JTextField;

import rotp.model.empires.species.Species;
import rotp.model.game.IGameOptions;
import rotp.model.game.IRaceOptions;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.SetupRaceUI;
import rotp.util.LanguageManager;
import rotp.util.ModifierKeysState;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.EmpireColors;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.ModBoxes;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;

/**
 * Species setup (SetupRaceUI): the species to play, then the player's own
 * settings (the species chosen, the custom-species switch and the DNA
 * Workshop, ship set, homeworld and leader names, empire colour, random
 * species, renaming), then the screen's buttons. Every control is one of the
 * game's hit boxes, clicked where the game drew it, so each click runs the
 * game's own handler; the two names are the game's own text fields.
 */
public final class SetupRaceScreen extends GameScreen {
    private static final String[] COLOR_FIELD = {"colorBox"};
    // The species the game shows in its two-column list (SetupRaceUI.paint: 5 rows of 2).
    private static final int ORIGINAL_SPECIES = 10;

    private final rotpa.module.game.Dropdown colors;

    public SetupRaceScreen(rotpa.core.nav.GraphNavigator nav) {
        super(SetupRaceUI.class);
        colors = new rotpa.module.game.Dropdown(nav, ControlId.structural(CompositeKey.of("setup-race", "color")));
    }

    @Override
    public String key() {
        return "setup-race";
    }

    @Override
    public String screenName() {
        return GameText.t("SETUP_SELECT_RACE");
    }

    // selectSetupRacePanel(String) registers the galaxy setup as the selected
    // panel while showing this one (RotPUI.java:370), so the panel is read
    // from RotPUI's own reference.
    @Override
    protected BasePanel panel() {
        RotPUI ui = RotPUI.instance();
        return ui == null ? null : ui.setupRaceUI();
    }

    @Override
    public boolean isActive() {
        BasePanel p = panel();
        restoreAfterRename(p);
        return p != null && p.isShowing() && RotPUI.instance().glassPane() == null && p.glassPane() == null;
    }

    // Game bug (SetupRaceUI.goToRenameSpecies): opening the species-names
    // page hides this panel, and closing the page re-inits it without showing
    // it again, so the window shows the main menu's backdrop while this panel
    // still takes the keys. As the page closes, the panel is opened again the
    // way the game opens it (selectSetupRacePanel), which is all the game's
    // close was missing.
    private static void restoreAfterRename(BasePanel p) {
        RotPUI ui = RotPUI.instance();
        if (p != null && !p.isVisible() && ui.selectedPanel() == p && ui.glassPane() == null
                && p.glassPane() == null) {
            ModLog.info("species setup: reopened after the species-names page left it hidden (game bug)");
            ui.selectSetupRacePanel();
        }
    }

    @Override
    public Object initialFocusStop() {
        if (returnToHelp) {
            returnToHelp = false;
            return null; // the start node set in build: Help
        }
        return "species";
    }

    @Override
    public void build(GraphBuilder b) {
        BasePanel ui = panel();
        IGameOptions opts = RotPUI.instance().newGameOptions();
        buildSpecies(b, ui, opts);
        buildPlayer(b, ui, opts);
        buildButtons(b, ui);
    }

    // ---- the species ----

    private void buildSpecies(GraphBuilder b, final BasePanel ui, final IGameOptions opts) {
        b.beginStop("species");
        b.pushContext(GameText.t("SETUP_RACE_LABEL"), Loc.get("ui", "role.list"));
        Rectangle[] boxes = Reflect.get(ui, "raceBox");
        List<String> races = opts.startingRaceOptions();
        if (boxes == null || races == null) {
            b.popContext();
            return;
        }
        // With original species only, the game paints its centre portrait over
        // the column of the six newer ones (SetupRaceUI.w6Ext): only the first
        // ten show, although all sixteen keep their hit boxes.
        int shown = opts.originalSpeciesOnly() ? Math.min(ORIGINAL_SPECIES, races.size()) : races.size();
        for (int i = 0; i < shown && i < boxes.length; i++) {
            final String id = races.get(i);
            final Rectangle box = boxes[i];
            if (!ModBoxes.shown(box)) {
                continue;
            }
            NodeVtable vt = ModBoxes.control(ui, box, ControlTypes.RADIO, () -> new Species(id).setupName(), null);
            List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
            parts.add(new NodeAnnouncement(
                    () -> id.equals(opts.selectedPlayerRace()) ? Loc.get("ui", "state.selected") : null, true,
                    AnnouncementKinds.SELECTED));
            vt.announcements = parts;
            vt.stateText = () -> Loc.get("ui", "setup.species_selected", "species",
                    new Species(opts.selectedPlayerRace()).setupName());
            b.addItem(ControlId.referenced(id, CompositeKey.of("setup-race", "species", id)), vt);
        }
        b.popContext();
    }

    // What the game's panel shows for a species: its descriptions, in the
    // order SetupRaceUI.paintComponent draws them (1, 2, 4, then the story, 3).
    private static List<String> descriptions(Species s) {
        List<String> out = new ArrayList<String>();
        if (s == null) {
            return out;
        }
        for (int i : new int[] {1, 2, 4, 3}) {
            String d = s.getDescription(i);
            if (d != null && !TextFilter.clean(d).isEmpty()) {
                out.add(d);
            }
        }
        return out;
    }

    // ---- the player's settings ----

    private void buildPlayer(GraphBuilder b, final BasePanel ui, final IGameOptions opts) {
        b.beginStop("player");

        // The species the panel shows (a custom one, when chosen): its name
        // and the four descriptions the game writes under it.
        NodeVtable chosen = new NodeVtable();
        chosen.controlType = ControlTypes.TEXT;
        chosen.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> {
            Species s = Reflect.get(ui, "playerSpecies");
            return s == null ? "" : s.setupName();
        }, AnnouncementKinds.LABEL), NodeAnnouncement.kinded(() -> {
            List<String> lines = new ArrayList<String>();
            for (String d : descriptions(Reflect.get(ui, "playerSpecies"))) {
                String line = TextFilter.clean(d).trim();
                lines.add(line.matches(".*[.!?]$") ? line : line + ".");
            }
            return lines.isEmpty() ? null : String.join(" ", lines);
        }, AnnouncementKinds.VALUE));
        chosen.hotspot = new Hotspot(ui, () -> chosenArea(ui));
        b.addItem(ControlId.structural(CompositeKey.of("setup-race", "chosen")), chosen);

        Rectangle check = ModBoxes.box(ui, "checkBox");
        if (ModBoxes.shown(check)) {
            NodeVtable vt = ModBoxes.control(ui, check, ControlTypes.TOGGLE,
                    () -> Loc.get("ui", "setup.custom_species"), null);
            addState(vt, () -> Loc.get("ui", IRaceOptions.playerIsCustom.get() ? "state.checked" : "state.unchecked"));
            ModBoxes.wheelAdjust(vt, ui, check);
            b.addItem(ControlId.structural(CompositeKey.of("setup-race", "custom")), vt);
        }
        button(b, ui, "playerRaceSettingBox", "dna", () -> GameText.t("SETUP_BUTTON_CUSTOM_PLAYER_RACE"), null);

        Rectangle shipSet = ModBoxes.box(ui, "shipSetBox");
        if (ModBoxes.shown(shipSet)) {
            final JTextField shown = Reflect.get(ui, "shipSetTxt");
            // A dropdown of the game's ship sets (PlayerShipSet, a list parameter: its Ctrl+click opens the list).
            NodeVtable vt = ModBoxes.control(ui, shipSet, ControlTypes.DROPDOWN,
                    () -> label("SETUP_SHIP_SET_LABEL"),
                    () -> Hints.of()
                            .add("hint.delete", Loc.get("ui", "setup.default"))
                            .lines());
            addValue(vt, () -> shown == null ? null : shown.getText());
            // The ship pictures under it show the set's ships (no click of their own; their hover is the set's).
            final Rectangle[] ships = Reflect.get(ui, "shipBox");
            if (ships != null && vt.hotspot instanceof Hotspot) {
                Hotspot h = (Hotspot) vt.hotspot;
                for (final Rectangle ship : ships) {
                    h = h.with(() -> ship);
                }
                vt.hotspot = h;
            }
            rotpa.module.game.ParamNodes.gameListDropdown(vt);
            b.addItem(ControlId.structural(CompositeKey.of("setup-race", "shipset")), vt);
        }

        nameField(b, ui, "homeWorld", "homeworld", "SETUP_HOMEWORLD_NAME_LABEL", "homeWorldBox");
        nameField(b, ui, "leaderName", "leader", "SETUP_LEADER_NAME_LABEL", "leaderBox");
        color(b, ui, opts);

        // R and N: the game's hotkeys, which have no on-screen control.
        NodeVtable random = new NodeVtable();
        random.controlType = ControlTypes.BUTTON;
        random.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> Loc.get("ui", "setup.random_species"),
                AnnouncementKinds.LABEL));
        random.onActivate = () -> gameKey(KeyEvent.VK_R);
        random.stateText = () -> Loc.get("ui", "setup.species_selected", "species",
                new Species(opts.selectedPlayerRace()).setupName());
        b.addItem(ControlId.structural(CompositeKey.of("setup-race", "random")), random);
        if (canRename()) {
            NodeVtable rename = new NodeVtable();
            rename.controlType = ControlTypes.BUTTON;
            rename.announcements = Arrays.asList(NodeAnnouncement.kinded(
                    () -> Loc.get("ui", "setup.rename_species"), AnnouncementKinds.LABEL));
            rename.onActivate = () -> gameKey(KeyEvent.VK_N);
            b.addItem(ControlId.structural(CompositeKey.of("setup-race", "rename")), rename);
        }
    }

    // SetupRaceUI.goToRenameSpecies: English and French only.
    private static boolean canRename() {
        String dir = LanguageManager.selectedLanguageDir();
        return "en".equals(dir) || "fr".equals(dir);
    }

    private void nameField(GraphBuilder b, final BasePanel ui, String field, String key, final String labelKey,
            String boxField) {
        final JTextField tf = Reflect.get(ui, field);
        if (tf == null || !tf.isShowing()) {
            return;
        }
        // The game's own focus and commit: the mouse entering the field
        // focuses it, and leaving stores the name (SetupRaceUI.mouseExited).
        TextEdit.Spec spec = new TextEdit.Spec(() -> label(labelKey),
                () -> fieldMouse(tf, MouseEvent.MOUSE_ENTERED),
                () -> fieldMouse(tf, MouseEvent.MOUSE_EXITED), true);
        NodeVtable vt = TextEdit.node(tf, spec, null);
        final Rectangle box = ModBoxes.box(ui, boxField);
        vt.hotspot = new Hotspot(ui, () -> box);
        // The field's box (Box("SETUP_RACE_HOMEWORLD"/"_LEADER")): hovered, the
        // game outlines it and, with the Guide on, pops up its help.
        vt.tooltip = ModBoxes.tooltip(box);
        final Runnable focus = vt.onFocus;
        vt.onFocus = () -> {
            ModBoxes.hover(ui, box);
            if (focus != null) {
                focus.run();
            }
        };
        b.addItem(ControlId.structural(CompositeKey.of("setup-race", key)), vt);
    }

    // The selected species' panel: its emblem at the frame's top down to the ship set's heading.
    private static Rectangle chosenArea(BasePanel ui) {
        Rectangle[] colors = Reflect.get(ui, COLOR_FIELD[0]);
        Rectangle shipSet = ModBoxes.box(ui, "shipSetBox");
        Integer top = Reflect.get(ui, "yIcon");
        if (colors == null || colors.length == 0 || shipSet == null || top == null) {
            return null;
        }
        int bottom = shipSet.y - ui.scaled(25);
        return new Rectangle(colors[0].x, top, ui.scaled(200), bottom - top);
    }

    private static void fieldMouse(Component field, int id) {
        field.dispatchEvent(new MouseEvent(field, id, System.currentTimeMillis(), 0, 1, 1, 0, false));
    }

    // The empire colour: the game's colour squares (colorBox), each clicked
    // on its own. A dropdown (owner ruling): closed it reads the current
    // colour; open, one choice per square, named by its closest common
    // colour; Enter clicks the square.
    private void color(GraphBuilder b, final BasePanel ui, final IGameOptions opts) {
        final Rectangle[] boxes = Reflect.get(ui, COLOR_FIELD[0]);
        if (boxes == null || boxes.length == 0 || !ModBoxes.shown(boxes[0])) {
            return;
        }
        final int n = Math.min(boxes.length, opts.numColors());
        List<rotpa.module.game.Dropdown.Option> options = new ArrayList<rotpa.module.game.Dropdown.Option>();
        Hotspot all = new Hotspot(ui, () -> boxes[Math.max(0, Math.min(n - 1, opts.selectedPlayerColor()))]);
        for (int i = 0; i < n; i++) {
            final int c = i;
            final Rectangle square = boxes[c];
            all = all.with(() -> square);
            options.add(new rotpa.module.game.Dropdown.Option(
                    ControlId.structural(CompositeKey.of("setup-race", "color", c)),
                    () -> EmpireColors.name(opts.color(c)),
                    () -> opts.selectedPlayerColor() == c,
                    (button, mods) -> ModBoxes.click(ui, square, button, mods),
                    () -> ModBoxes.hover(ui, square),
                    new Hotspot(ui, () -> square)));
        }
        colors.build(b, () -> label("SETUP_RACE_COLOR"),
                () -> EmpireColors.name(opts.color(opts.selectedPlayerColor())), all,
                () -> ModBoxes.hover(ui, boxes[Math.max(0, Math.min(n - 1, opts.selectedPlayerColor()))]),
                null, null, options);
    }

    // ---- the buttons ----

    private void buildButtons(GraphBuilder b, final BasePanel ui) {
        b.beginStop("buttons");
        button(b, ui, "exitBox", "next", () -> GameText.t(keyOf(ui, "exitButtonKey")), null);
        button(b, ui, "cancelBox", "cancel", () -> GameText.t("SETUP_BUTTON_CANCEL"), null);
        button(b, ui, "helpBox", "help", () -> Loc.get("ui", "setup.help"),
                () -> Hints.of().add("hint.backslash", Loc.get("ui", "setup.hot_keys")).lines());
        modifierButton(b, ui, "defaultBox", "default", "defaultButtonKey");
        modifierButton(b, ui, "lastBox", "last", "lastButtonKey");
        modifierButton(b, ui, "userBox", "user", "userButtonKey");
        button(b, ui, "guideBox", "guide", () -> GameText.t(keyOf(ui, "guideButtonKey")), null);
    }

    private static String keyOf(Object panel, String method) {
        String k = Reflect.call(panel, method);
        return k == null ? "" : k;
    }

    private void button(GraphBuilder b, BasePanel ui, String field, String key, Supplier<String> label,
            Supplier<List<String>> hints) {
        Rectangle box = ModBoxes.box(ui, field);
        if (!ModBoxes.shown(box)) {
            return;
        }
        NodeVtable vt = ModBoxes.button(ui, box, label, hints);
        ControlId id = ControlId.structural(CompositeKey.of("setup-race", key));
        if ("help".equals(key)) {
            // The help overlay (and the hot-key list) replaces this screen; coming
            // back from it, focus returns to Help rather than to the species list.
            if (returnToHelp) {
                b.setStart(id);
            }
            final Runnable act = vt.onActivate;
            vt.onActivate = () -> {
                returnToHelp = true;
                if (act != null) {
                    act.run();
                }
            };
            final NodeVtable.Click click = vt.onClick;
            if (click != null) {
                vt.onClick = (button, mods) -> {
                    returnToHelp = true;
                    click.click(button, mods);
                };
            }
        }
        b.addItem(id, vt);
    }

    // Set when Help opens its overlay; the next landing on this screen is Help.
    private boolean returnToHelp;

    // The standard buttons whose action and label follow the modifier held
    // (BaseModPanel: Shift, Ctrl, Ctrl+Shift), each variant named in the
    // label the game shows while it is held. The User button's right click
    // opens a file chooser.
    private void modifierButton(GraphBuilder b, final BasePanel ui, String field, String key, final String method) {
        final boolean user = "userButtonKey".equals(method);
        button(b, ui, field, key, () -> GameText.t(keyOf(ui, method)), () -> {
            String plain = labelUnder(ui, method, 0);
            Hints h = Hints.of();
            String shift = labelUnder(ui, method, InputEvent.SHIFT_DOWN_MASK);
            String ctrl = labelUnder(ui, method, InputEvent.CTRL_DOWN_MASK);
            String both = labelUnder(ui, method, InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK);
            if (!shift.equals(plain)) {
                h.add("hint.shift_enter", shift);
            }
            if (!ctrl.equals(plain)) {
                h.add("hint.ctrl_enter", ctrl);
            }
            if (!both.equals(plain) && !both.equals(ctrl)) {
                h.add("hint.ctrl_shift_enter", both);
            }
            if (user) {
                h.add("hint.backslash", Loc.get("ui", "setup.choose_file"));
            }
            return h.lines();
        });
    }

    // The label a button would show with these modifiers held: the game
    // reads them from its global modifier state, set for the read and put
    // back.
    private static String labelUnder(Object panel, String method, int mods) {
        ModifierKeysState saved = ModifierKeysState.get();
        try {
            ModifierKeysState.checkForChange(fakeKey(mods));
            return GameText.t(keyOf(panel, method));
        } finally {
            ModifierKeysState.checkForChange(fakeKey(maskOf(saved)));
        }
    }

    private static int maskOf(ModifierKeysState s) {
        switch (s) {
            case SHIFT:
                return InputEvent.SHIFT_DOWN_MASK;
            case CTRL:
                return InputEvent.CTRL_DOWN_MASK;
            case CTRL_SHIFT:
                return InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK;
            default:
                return 0;
        }
    }

    private static KeyEvent fakeKey(int mods) {
        return new KeyEvent(RotPUI.instance(), KeyEvent.KEY_PRESSED, 0L, mods, KeyEvent.VK_UNDEFINED,
                KeyEvent.CHAR_UNDEFINED);
    }

    // ---- shared bits ----

    // A game label that heads a field ("Leader:"), without its colon.
    static String label(String key) {
        String t = GameText.t(key);
        return t == null ? "" : t.trim().replaceAll("[:\uFF1A]+$", "").trim();
    }

    private static void addState(NodeVtable vt, Supplier<String> state) {
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        parts.add(new NodeAnnouncement(state, true, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.stateText = state;
    }

    private static void addValue(NodeVtable vt, Supplier<String> value) {
        addState(vt, value);
    }

    // A game hotkey, delivered down the game's own key path.
    private static void gameKey(int code) {
        RotPUI ui = RotPUI.instance();
        try {
            ui.keyPressed(new KeyEvent(ui, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code,
                    KeyEvent.CHAR_UNDEFINED));
            ui.keyReleased(new KeyEvent(ui, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, code,
                    KeyEvent.CHAR_UNDEFINED));
        } catch (Throwable t) {
            ModLog.error("species setup: game key " + KeyEvent.getKeyText(code) + " failed", t);
        }
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        out.add(new KeyOffer("setup-race.random", "R", Loc.get("ui", "setup.random_species"),
                () -> gameKey(KeyEvent.VK_R)));
        if (canRename()) {
            out.add(new KeyOffer("setup-race.rename", "N", Loc.get("ui", "setup.rename_species"),
                    () -> gameKey(KeyEvent.VK_N)));
        }
        out.add(new KeyOffer("setup-race.fog", "F", Loc.get("ui", "setup.fog"), () -> gameKey(KeyEvent.VK_F)));
        out.add(new KeyOffer("setup-race.guide", "G", GameText.t("SETTINGS_GUIDE"), () -> gameKey(KeyEvent.VK_G)));
        return out;
    }

    /** Escape closes an open dropdown; otherwise it is the game's. */
    @Override
    public boolean onCancel() {
        return colors.cancel();
    }
}
