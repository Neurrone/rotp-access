package rotpa.module.screens;

import java.awt.Rectangle;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import rotp.model.empires.species.Species;
import rotp.model.galaxy.AllShapes;
import rotp.model.galaxy.GalaxyShape;
import rotp.model.game.IGameOptions;
import rotp.model.game.IInGameOptions;
import rotp.model.game.IPreGameOptions;
import rotp.ui.game.SetupGalaxyUI;
import rotp.ui.util.IParam;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.text.HtmlLines;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.ModBoxes;
import rotpa.module.game.ModPanels;
import rotpa.module.game.ParamNodes;
import rotpa.module.game.Reflect;

/**
 * Galaxy setup (SetupGalaxyUI): the galaxy (shape and its options, size,
 * difficulty, random source, the preview in words), the opponents (count or
 * random range, the AI and abilities for all, the species list, then each
 * opponent's species, AI and abilities), then the buttons (Back, the option
 * pages, Default/Last/User/Guide, hot seat, Start).
 *
 * <p>Every control is one of the game's hit boxes, present while the game
 * draws it (bounds from the last paint: an option the shape lacks, the random
 * range when the count is fixed, a slot beyond the opponent count are not),
 * and acted on by the game's own mouse handler at its position, so the
 * screen's post-processing (preview regeneration, opponent portraits) runs.
 * The opponent slots act on the slot under the mouse, which is how the game
 * knows which opponent its shared parameters mean (inventory 3, Hover): the
 * click is sent there, never through the parameter.</p>
 *
 * <p>Values are what the game paints, computed the same way: the difficulty's
 * percentage is composed in paint code, so it is composed here from the
 * options the same way.</p>
 */
public final class GalaxySetupScreen extends GameScreen {
    private final GraphNavigator nav;

    public GalaxySetupScreen(GraphNavigator nav) {
        super(SetupGalaxyUI.class);
        this.nav = nav;
    }

    @Override
    public String key() {
        return "galaxy-setup";
    }

    // Where focus stood while the screen was last on top: an option page or a
    // dialog covering it drops the screen's cursor, and returning lands here.
    private ControlId lastFocus;

    @Override
    public boolean isActive() {
        boolean active = super.isActive();
        if (active && nav.screen() == this && nav.focusedId() != null) {
            lastFocus = nav.focusedId();
        }
        return active;
    }

    @Override
    public String screenName() {
        return GameText.t("SETUP_SELECT_GALAXY");
    }

    private SetupGalaxyUI ui() {
        return (SetupGalaxyUI) panel();
    }

    private IGameOptions opts() {
        return Reflect.get(ui(), "opts");
    }

    @Override
    public void build(GraphBuilder b) {
        SetupGalaxyUI g = ui();
        IGameOptions opts = opts();
        if (g == null || opts == null) {
            return;
        }
        Boolean starting = Reflect.get(g, "starting");
        if (starting != null && starting) {
            b.addLabel(ControlId.structural("creating"), () -> GameText.t("SETUP_CREATING_GALAXY"));
            return;
        }
        // Until the game has painted the page its boxes have no bounds and
        // only the Swing hot-seat button would be declared: focus would land
        // there, before its text is set. Declare nothing until the first paint.
        java.awt.Rectangle shape = Reflect.get(g, "shapeBox");
        if (shape == null || shape.width <= 0) {
            return;
        }
        if (lastFocus != null) {
            b.setStart(lastFocus);
        }
        galaxy(b, g, opts);
        opponents(b, g, opts);
        buttons(b, g);
    }

    // ---- the galaxy ----

    private void galaxy(GraphBuilder b, SetupGalaxyUI g, IGameOptions opts) {
        b.beginStop("galaxy");
        // Shape, Size and Difficulty are named by the headings the game paints over them (drawGalaxyBoxes).
        param(b, g, "shapeBox", () -> GameText.t(opts.selectedGalaxyShape()), null,
                () -> GameText.t("SETUP_GALAXY_SHAPE_LABEL"));
        for (int n = 1; n <= 4; n++) {
            final int option = n;
            param(b, g, "mapOption" + n + "Box", () -> shapeOption(opts, option));
        }
        param(b, g, "sizeBox", () -> GameText.t(opts.selectedGalaxySize()), null,
                () -> GameText.t("SETUP_GALAXY_SIZE_LABEL"));
        param(b, g, "sizeOptionBox",
                () -> GameText.t("SETUP_GALAXY_SIZE_STAR_PER_EMPIRE", opts.dynStarsPerEmpire().guideValue()));
        param(b, g, "sizeMinBox", () -> sizeLimit(opts, true));
        param(b, g, "sizeMaxBox", () -> sizeLimit(opts, false));
        param(b, g, "diffBox", () -> difficulty(opts), null, () -> GameText.t("SETUP_GAME_DIFFICULTY_LABEL"));
        param(b, g, "wysiwygBox", () -> randomSource(g));
        preview(b, g, opts);
        // The warning the game writes under the preview while the AI plays for the player (drawAutoplayWarning).
        if (opts.isAutoPlay()) {
            b.addLabel(ControlId.structural("autoplay-warning"), () -> GameText.t("SETTINGS_AUTOPLAY_WARNING"));
        }
        plain(b, g, "tuneGalaxyBox", () -> GameText.t("SETUP_BUTTON_TUNE_GALAXY"), null);
    }

    // What the paint code draws for shape option n (drawGalaxyTopOptions).
    private static String shapeOption(IGameOptions opts, int n) {
        GalaxyShape shape = opts.galaxyShape();
        String raw;
        switch (n) {
            case 1:
                raw = shape.getOption1();
                break;
            case 2:
                raw = shape.getOption2();
                break;
            case 3:
                raw = shape.getOption3();
                break;
            default:
                raw = shape.getOption4();
        }
        if (raw == null) {
            return "";
        }
        boolean text = AllShapes.isTextShape(opts.selectedGalaxyShape());
        if (n == 3 && AllShapes.isBitMapShape(opts.selectedGalaxyShape())) {
            return raw.isEmpty() ? GameText.t("SETUP_BITMAP_NO_SELECTION") : new File(raw).getName();
        }
        if (n == 4 || text && (n == 1 || n == 3)) {
            return raw;
        }
        return GameText.t(raw);
    }

    // drawGalaxySizeAndDiff: the two limits swap their min/max words when crossed.
    private static String sizeLimit(IGameOptions opts, boolean first) {
        int lim1 = opts.randomNumStarsLim1();
        int lim2 = opts.randomNumStarsLim2();
        int value = first ? lim1 : lim2;
        boolean isMax = first ? lim1 > lim2 : lim1 <= lim2;
        return GameText.t(isMax ? "SETUP_RANDOM_NUM_STARS_LIM_MAX" : "SETUP_RANDOM_NUM_STARS_LIM_MIN",
                String.valueOf(value));
    }

    // The percentage is only composed in paint code (drawGalaxySizeAndDiff): the same composition.
    private static String difficulty(IGameOptions opts) {
        String label = GameText.t(opts.selectedGameDifficulty());
        if (label.equals("Custom")) {
            return label + " (" + IInGameOptions.customDifficulty.get() + "%)";
        }
        return label + " (" + Math.round(100 * opts.aiProductionModifier()) + "%)";
    }

    private static String randomSource(SetupGalaxyUI g) {
        IParam<?> p = rotp.model.game.IGalaxyOptions.galaxyRandSource;
        Object v = p.get();
        if (v instanceof Integer && (Integer) v == 0) {
            return GameText.t("SETTINGS_MOD_GALAXY_RAND_RANDOM");
        }
        return GameText.t("SETTINGS_MOD_GALAXY_RAND_WYSIWYG", p.guideValue());
    }

    // The preview, in words: the shape, its size in light years, the systems
    // and opponents the game prints under it, the empires' spread.
    private void preview(GraphBuilder b, SetupGalaxyUI g, IGameOptions opts) {
        Supplier<String> value = () -> previewText(opts);
        NodeVtable vt = spec(g, "galaxyBox")
                .label(() -> Loc.get("ui", "galaxy.preview"))
                .value(value)
                .hints(() -> Hints.of()
                        .add("hint.enter", Loc.get("ui", "hint.act.grid"))
                        .add("hint.delete", Loc.get("ui", "hint.act.spread")).lines())
                .tooltip(ModBoxes.tooltip(Reflect.get(g, "galaxyBox")))
                .type(ControlTypes.SLIDER)
                .wheel()
                .build();
        add(b, g, "galaxyBox", vt);
    }

    /**
     * The preview's words, as the game paints them: the systems and opponents
     * under it, and the galaxy's size and the empires' spacing it writes on
     * it while the grid shows or the mouse is over it (drawGalaxy), which is
     * while focus is on it or the "tune galaxy" page is open.
     */
    public static String previewText(IGameOptions opts) {
        GalaxyShape shape = opts.galaxyShape();
        List<String> parts = new ArrayList<String>();
        parts.add(GameText.t("SETUP_GALAXY_NUMBER_SYSTEMS", shape.numberOfStarSystem()));
        parts.add(GameText.t("SETUP_GALAXY_MAX_OPPONENTS", String.valueOf(opts.maximumOpponentsOptions())));
        parts.add(GameText.t("SETTINGS_MOD_GALAXY_SIZE", String.valueOf(shape.width()),
                String.valueOf(shape.height())));
        parts.add(GameText.t(opts.empireSpreadingFactorMapKey(), String.valueOf(opts.selectedEmpireSpreadingPct()),
                String.format("%.01f", shape.empireBuffer())));
        return String.join(", ", parts);
    }

    // ---- the opponents ----

    private void opponents(GraphBuilder b, SetupGalaxyUI g, IGameOptions opts) {
        b.beginStop("opponents");
        b.pushContext("opponents", () -> GameText.t("SETUP_SELECT_OPPONENTS"));
        // The count sits inside the heading the game paints: "<species> vs. 3 Rival Empires".
        param(b, g, "oppBox", () -> String.valueOf(opts.selectedNumberOpponents()), null,
                () -> GameText.t("SETUP_OPPONENTS_HEADER_1", playerSpecies(opts)) + " "
                        + GameText.t("SETUP_OPPONENTS_HEADER_2"));
        param(b, g, "oppRandomBox", null);
        param(b, g, "oppMinBox", () -> String.valueOf(opts.randomNumAliensLim1()));
        param(b, g, "oppMaxBox", () -> String.valueOf(opts.randomNumAliensLim2()));
        // Named by the headings the game paints beside them (drawOpponentsOptions).
        param(b, g, "aiBox", null, null, () -> noColon(GameText.t("SETUP_OPPONENT_AI")));
        param(b, g, "abilitiesBox", null, null, () -> noColon(GameText.t("SETUP_OPPONENT_CR")));
        // toggleNewRaces and toggleShowAbility toggle on any button; Ctrl+click on the latter resets
        // every opponent's abilities.
        param(b, g, "newRacesBox", null, () -> new ArrayList<String>(),
                () -> noColon(GameText.t("SETUP_NEW_RACES_HEADER")));
        param(b, g, "showAbilitiesBox", null,
                () -> Hints.of().add("hint.ctrl_enter", Loc.get("ui", "hint.act.reset_abilities")).lines(),
                () -> noColon(GameText.t("SETUP_SHOW_ABILITIES_HEADER")));
        b.popContext();

        Rectangle[] species = Reflect.get(g, "oppSet");
        Rectangle[] ai = Reflect.get(g, "oppAI");
        Rectangle[] abilities = Reflect.get(g, "oppAbilities");
        if (species == null || ai == null || abilities == null) {
            return;
        }
        for (int i = 0; i < species.length; i++) {
            if (!ParamNodes.shown(species[i])) {
                continue;
            }
            final int slot = i;
            b.pushContext(CompositeKey.of("opponent", i), () -> Loc.get("ui", "galaxy.opponent", "n", slot + 1));
            speciesDropdown(b, g, opts, species[i], slot);
            // drawOpponentBoxes bounds every slot box but draws the AI and the abilities only when selectable.
            if (opts.selectableAI() && ParamNodes.shown(ai[i])) {
                b.addItem(ControlId.structural(CompositeKey.of("opp-ai", i)), slotAi(g, opts, ai[i], slot));
            }
            if (rotp.model.game.IGalaxyOptions.useSelectableAbilities.get() && ParamNodes.shown(abilities[i])) {
                b.addItem(ControlId.structural(CompositeKey.of("opp-abilities", i)),
                        slotAbilities(g, opts, abilities[i], slot));
            }
            b.popContext();
        }
    }

    // The player's species as the screen names it (SetupGalaxyUI.drawOpponentsBox): a custom one by its own name.
    private static String playerSpecies(IGameOptions opts) {
        Species species = new Species(opts.selectedPlayerRace());
        if (opts.selectedPlayerIsCustom()) {
            species.setSpeciesSkills(rotp.model.empires.species.DNAFactory.CUSTOM_RACE_KEY,
                    (rotp.model.game.DynOptions) null);
        }
        return species.setupName();
    }

    private static String speciesName(IGameOptions opts, int slot) {
        String key = opts.selectedOpponentRace(slot);
        return key == null ? Loc.get("ui", "galaxy.random") : Species.getSpeciesName(key);
    }

    // The species slots' dropdowns, one per slot (their open state is the mod's).
    private final java.util.Map<Integer, rotpa.module.game.Dropdown> speciesLists =
            new java.util.HashMap<Integer, rotpa.module.game.Dropdown>();

    /** Escape on the screen: an open species list closes unchanged (true). */
    boolean closeSpeciesList() {
        for (rotpa.module.game.Dropdown d : speciesLists.values()) {
            if (d.cancel()) {
                return true;
            }
        }
        return false;
    }

    // A species slot as a dropdown (owner, 2026-12-01: dropdowns work the same everywhere).
    // The game only cycles it (IGameOptions.nextOpponent); the list is what that cycle
    // reaches (random, then each species with room for another, MAX_OPPONENT_TYPE),
    // and choosing one steps the game's own click until it is the slot's.
    private void speciesDropdown(GraphBuilder b, SetupGalaxyUI g, IGameOptions opts, Rectangle box, int slot) {
        ControlId id = ControlId.structural(CompositeKey.of("opp-species", slot));
        rotpa.module.game.Dropdown dd = speciesLists.get(slot);
        if (dd == null) {
            dd = new rotpa.module.game.Dropdown(nav, id);
            speciesLists.put(slot, dd);
        }
        final NodeVtable game = species(g, opts, box, slot); // its hints, tooltip, hover and other clicks
        List<rotpa.module.game.Dropdown.Option> options = new java.util.ArrayList<rotpa.module.game.Dropdown.Option>();
        for (final String key : speciesChoices(opts, slot)) {
            options.add(new rotpa.module.game.Dropdown.Option(
                    ControlId.structural(CompositeKey.of("opp-species", slot, "choice", String.valueOf(key))),
                    () -> key == null ? Loc.get("ui", "galaxy.random") : Species.getSpeciesName(key),
                    () -> java.util.Objects.equals(opts.selectedOpponentRace(slot), key),
                    (button, mods) -> {
                        if (button == 1) {
                            chooseSpecies(g, opts, slot, key);
                        }
                    }, null, game.hotspot));
        }
        dd.build(b, () -> Loc.get("ui", "galaxy.opponent", "n", slot + 1), () -> speciesName(opts, slot),
                game.hotspot, game.onFocus, null, null, options, head -> {
                    head.tooltip = game.tooltip;
                    head.details = game.details;
                    for (rotpa.core.graph.NodeAnnouncement a : game.announcements) {
                        if (Hints.KIND.equals(a.kind)) {
                            head.announcements.add(a);
                        }
                    }
                    // Enter opens the list; the game's other clicks (Delete: random, Shift+Enter, Ctrl+Delete) stay.
                    final NodeVtable.Click open = head.onClick;
                    head.onClick = (button, mods) -> {
                        if (button == 1 && mods == 0) {
                            open.click(button, mods);
                        } else if (button != 3) {
                            game.onClick.click(button, mods);
                        }
                    };
                });
    }

    // What the game's cycle reaches for a slot: random, then each species another of may join.
    private static List<String> speciesChoices(IGameOptions opts, int slot) {
        List<String> out = new java.util.ArrayList<String>();
        out.add(null);
        String player = opts.selectedPlayerRace();
        String[] chosen = opts.selectedOpponentRaces();
        for (String s : opts.getInternalSpeciesList()) {
            int count = s.equals(player) ? 1 : 0;
            for (int i = 0; i < chosen.length; i++) {
                if (i != slot && s.equals(chosen[i])) {
                    count++;
                }
            }
            if (count < IGameOptions.MAX_OPPONENT_TYPE) {
                out.add(s);
            }
        }
        return out;
    }

    // The game's own left click on the slot (toggleOpponent), until the slot holds key.
    private void chooseSpecies(SetupGalaxyUI g, IGameOptions opts, int slot, String key) {
        int limit = opts.getInternalSpeciesList().size() + 2;
        for (int i = 0; i < limit && !java.util.Objects.equals(opts.selectedOpponentRace(slot), key); i++) {
            if (!rotpa.module.game.Invoke.call(g, "toggleOpponent",
                    new Class<?>[] {int.class, boolean.class, boolean.class, boolean.class}, slot, false, true, false)) {
                break;
            }
        }
        if (!java.util.Objects.equals(opts.selectedOpponentRace(slot), key)) {
            rotpa.contracts.ModLog.error("galaxy setup: the slot's cycle never reached " + key, null);
            rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
        }
        g.repaint();
    }

    // A species slot: the portrait the game draws, by name (toggleOpponent and mouseReleased).
    private NodeVtable species(SetupGalaxyUI g, IGameOptions opts, Rectangle box, int slot) {
        return new ParamNodes.Spec(g, ModPanels.box(box), nav::speakState)
                .label(() -> Loc.get("ui", "galaxy.opponent", "n", slot + 1))
                .value(() -> speciesName(opts, slot))
                .type(ControlTypes.DROPDOWN)
                .hints(() -> Hints.of()
                        .add("hint.delete", Loc.get("ui", "galaxy.random"))
                        .add("hint.shift_enter", Loc.get("ui", "hint.act.fill_empty"))
                        .add("hint.ctrl_delete", Loc.get("ui", "hint.act.random_all")).lines())
                .tooltip(ModBoxes.tooltip(box))
                .wheel().invertedWheel()
                .build();
    }

    // An AI slot (toggleSpecificOpponentAI): a dropdown of the game's AI list (its Ctrl+click);
    // middle resets it.
    private NodeVtable slotAi(SetupGalaxyUI g, IGameOptions opts, Rectangle box, int slot) {
        return new ParamNodes.Spec(g, ModPanels.box(box), nav::speakState)
                .label(() -> noColon(GameText.t("SETUP_OPPONENT_AI")))
                .value(() -> GameText.t(opts.specificOpponentAIOption(slot + 1)))
                .type(ControlTypes.DROPDOWN)
                .gameList() // Enter: the game's AI list (its Ctrl+click)
                .hints(() -> Hints.of()
                        .add("hint.delete", Loc.get("ui", "hint.act.default")).lines())
                .tooltip(ModBoxes.tooltip(box))
                .build();
    }

    private NodeVtable slotAbilities(SetupGalaxyUI g, IGameOptions opts, Rectangle box, int slot) {
        IParam<?> p = Reflect.get(g, "specificAbilities");
        return new ParamNodes.Spec(g, ModPanels.box(box), nav::speakState)
                .param(p)
                .tooltip(ModBoxes.tooltip(box))
                .label(() -> noColon(GameText.t("SETUP_OPPONENT_CR")))
                // What drawOpponentBoxes paints on the slot: the parameter's value for that opponent.
                .value(() -> p instanceof rotp.model.empires.species.ISpecies.ParamListSpecificAbilities
                        ? ((rotp.model.empires.species.ISpecies.ParamListSpecificAbilities) p).guideValue(slot + 1)
                        : opts.specificOpponentCROption(slot + 1))
                .type(ControlTypes.DROPDOWN)
                .wheel()
                .build();
    }

    // ---- the buttons ----

    private void buttons(GraphBuilder b, SetupGalaxyUI g) {
        b.beginStop("buttons");
        plain(b, g, "backBox", () -> GameText.t("SETUP_BUTTON_BACK"), null);
        plain(b, g, "helpBox", () -> Loc.get("ui", "button.help"), "hint.act.hotkeys");
        plain(b, g, "settingsBox", () -> GameText.t("SETUP_BUTTON_SETTINGS"), null);
        plain(b, g, "compactSetupBox", () -> GameText.t("SETUP_BUTTON_MERGED_STATIC_SETTINGS"), null);
        plain(b, g, "compactOptionBox", () -> GameText.t("SETUP_BUTTON_MERGED_DYNAMIC_SETTINGS"), null);
        hotSeat(b, g);
        ModPanels.buttons(b, g, nav::speakState);
    }

    // The hot-seat button is a real JButton over the panel.
    private void hotSeat(GraphBuilder b, SetupGalaxyUI g) {
        JButton button = Reflect.get(g, "hotSeatButton");
        if (button == null || !button.isShowing()) {
            return;
        }
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        vt.announcements = Arrays.asList(new NodeAnnouncement(button::getText, true, AnnouncementKinds.LABEL));
        vt.onActivate = () -> SwingUtilities.invokeLater(button::doClick);
        vt.hotspot = new Hotspot(button, () -> new Rectangle(0, 0, button.getWidth(), button.getHeight()));
        b.addItem(ControlId.structural("hot-seat"), vt);
    }

    // ---- boxes ----

    private ParamNodes.Spec spec(SetupGalaxyUI g, String field) {
        return new ParamNodes.Spec(g, ModPanels.box(g, field), nav::speakState);
    }

    private static void add(GraphBuilder b, SetupGalaxyUI g, String field, NodeVtable vt) {
        Rectangle r = Reflect.get(g, field);
        if (ParamNodes.shown(r)) {
            vt.hotspot = withArrows(g, field, vt.hotspot);
            b.addItem(ControlId.structural(CompositeKey.of("galaxy-setup", field)), vt);
        }
    }

    // The arrows the game draws beside a value box (its PolyBoxes, named after
    // it: shapeBoxL/R, oppBoxU/D; SetupGalaxyUI.mouseReleased), which step it
    // as Left and Right do here.
    private static final java.util.Map<String, String[]> ARROWS = new java.util.HashMap<String, String[]>();
    static {
        String[] lr = {"L", "R"};
        String[] ud = {"U", "D"};
        for (String f : new String[] {"shapeBox", "mapOption1Box", "mapOption2Box", "mapOption3Box",
                "mapOption4Box", "sizeBox", "sizeOptionBox", "sizeMinBox", "sizeMaxBox", "diffBox", "wysiwygBox",
                "aiBox", "abilitiesBox"}) {
            ARROWS.put(f, lr);
        }
        for (String f : new String[] {"oppBox", "oppMinBox", "oppMaxBox"}) {
            ARROWS.put(f, ud);
        }
    }

    private static Object withArrows(SetupGalaxyUI g, String field, Object hotspot) {
        String[] sides = ARROWS.get(field);
        if (sides == null || !(hotspot instanceof Hotspot)) {
            return hotspot;
        }
        Hotspot h = (Hotspot) hotspot;
        for (String side : sides) {
            final String arrow = field + side;
            h = h.with(() -> Reflect.<java.awt.Shape>get(g, arrow));
        }
        return h;
    }

    // A box holding a parameter: its label from the parameter, its value as painted (null: the parameter's own).
    private void param(GraphBuilder b, SetupGalaxyUI g, String field, Supplier<String> value) {
        param(b, g, field, value, null);
    }

    // hints: the box's own usage hints where its handler is not its parameter's toggle (null: by type).
    private void param(GraphBuilder b, SetupGalaxyUI g, String field, Supplier<String> value,
            Supplier<List<String>> hints) {
        param(b, g, field, value, hints, null);
    }

    // label: the name the game paints for it (null: the parameter's own label).
    private void param(GraphBuilder b, SetupGalaxyUI g, String field, Supplier<String> value,
            Supplier<List<String>> hints, Supplier<String> label) {
        Object box = Reflect.get(g, field);
        if (!(box instanceof Rectangle) || !ParamNodes.shown((Rectangle) box)) {
            return;
        }
        IParam<?> p = Reflect.call(box, "getParam");
        if (p == null) {
            ModLog.error("galaxy setup: " + field + " holds no parameter", null);
            return;
        }
        Supplier<String> v = value != null ? value : p::guideValue;
        Supplier<String> name = label != null ? label : () -> ParamNodes.label(p, false);
        add(b, g, field, spec(g, field).param(p).label(name).value(v).hints(hints)
                .tooltip(ModBoxes.tooltip((Rectangle) box)).build());
    }

    // A box with a label key and no parameter: a button.
    private void plain(GraphBuilder b, SetupGalaxyUI g, String field, Supplier<String> label, String rightHint) {
        Object box = Reflect.get(g, field);
        if (!(box instanceof Rectangle) || !ParamNodes.shown((Rectangle) box)) {
            return;
        }
        add(b, g, field, spec(g, field)
                .label(label)
                .type(ControlTypes.BUTTON)
                .hints(() -> rightHint == null ? new ArrayList<String>()
                        : Hints.of().add("hint.backslash", Loc.get("ui", rightHint)).lines())
                .tooltip(ModBoxes.tooltip((Rectangle) box))
                .build());
    }

    // A heading the game paints with its colon ("Play against:") used as a control's name.
    private static String noColon(String s) {
        String t = s == null ? "" : s.trim();
        return t.endsWith(":") ? t.substring(0, t.length() - 1).trim() : t;
    }

    @Override
    public boolean onCancel() {
        return closeSpeciesList(); // an open species list closes; otherwise Escape is the game's Back
    }

    /** The game's own hot keys here, in its words (SETUP_GALAXY_HELP_HK, its Shift+F1 list); F1 is the mod's key help. */
    @Override
    public java.util.List<rotpa.core.nav.KeyOffer> keys() {
        return rotpa.module.game.HelpHotkeys.offers("SETUP_GALAXY_HELP_HK", "galaxy-setup.game", rotpa.module.game.HelpHotkeys::modHelpKey);
    }
}
