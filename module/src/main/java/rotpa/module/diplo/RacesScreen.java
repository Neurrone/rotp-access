package rotpa.module.diplo;

import java.awt.Component;
import java.awt.Container;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.DiplomaticTreaty;
import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.empires.TreatyAlliance;
import rotp.model.game.GameSession;
import rotp.ui.BasePanel;
import rotp.ui.ExitButton;
import rotp.ui.races.RacesDiplomacyUI;
import rotp.ui.races.RacesUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Speech;
import rotpa.module.game.Hints;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;

/**
 * The Races screen (RacesUI): its four tabs, the empire list (the player
 * first, then every contact in the game's order), the selected tab's content
 * for the selected empire, and the screen's own buttons (help, exit). Moving
 * onto a tab or an empire selects it, as the game's Tab and Up/Down do; the
 * tab content follows. Each tab's content is declared by its own class from
 * the game's model, as the tab's paint code draws it.
 *
 * <p>Arrow edges are kept from the game (its Up/Down would change the empire
 * unseen). The game's letter keys (A audience, D diplomats, S spies, M mute,
 * R recall, H tips) stay the game's and are listed in the key help.</p>
 */
final class RacesScreen extends GameScreen {
    static final String DIPLOMACY = "Diplomacy";
    static final String INTELLIGENCE = "Intelligence";
    static final String MILITARY = "Military";
    static final String STATUS = "Status";
    private static final String[] TABS = {DIPLOMACY, INTELLIGENCE, MILITARY, STATUS};
    private static final String[] TAB_LABELS = {"RACES_TAB_DIPLOMACY", "RACES_TAB_INTELLIGENCE",
            "RACES_TAB_MILITARY", "RACES_TAB_STATUS"};
    private static final String[] TAB_BOXES = {"diplomacyBox", "intelligenceBox", "militaryBox", "statusBox"};

    private final RacesDiplomacyTab diplomacy = new RacesDiplomacyTab(this);
    private final RacesIntelTab intel = new RacesIntelTab(this);
    private final RacesMilitaryTab military = new RacesMilitaryTab(this);
    private final RacesStatusTab status = new RacesStatusTab(this);

    RacesScreen() {
        super(RacesUI.class);
    }

    @Override
    public String key() {
        return "races";
    }

    @Override
    public String screenName() {
        return Game.t("RACES_TITLE");
    }

    // Covered by one of its own dialogs (a glass pane from rotp.ui.races) the
    // screen stays active beneath it, so focus comes back where it was.
    @Override
    public boolean isActive() {
        if (!Game.inGame()) {
            return false;
        }
        if (panelUncovered()) {
            return true;
        }
        BasePanel p = panel();
        BasePanel glass = rotp.ui.RotPUI.instance().glassPane();
        return p != null && p.isShowing() && glass != null
                && glass.getClass().getName().startsWith("rotp.ui.races.");
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    RacesUI ui() {
        return (RacesUI) panel();
    }

    Empire selected() {
        return ui().selectedEmpire();
    }

    /** The selected empire's view from the player, or null for the player. */
    EmpireView view() {
        Empire e = selected();
        return e.isPlayer() ? null : Game.player().viewForEmpire(e.id);
    }

    static String tab() {
        String t = Reflect.getStatic(RacesUI.class, "selectedPanel");
        return t == null ? DIPLOMACY : t;
    }

    BasePanel tabPanel(String field) {
        return Reflect.get(ui(), field);
    }

    BasePanel militaryPanel() {
        return ui().militaryPanel;
    }

    @Override
    public Object initialFocusStop() {
        return "empires";
    }

    @Override
    public void build(GraphBuilder b) {
        RacesUI ui = ui();
        b.beginStop("tabs");
        b.startRow("tabs");
        for (int i = 0; i < TABS.length; i++) {
            b.addItem(ControlId.structural(CompositeKey.of("races", "tab", TABS[i])), tabNode(i));
        }
        b.endRow();

        b.beginStop("empires");
        b.pushContext(Game.t("RACES_SELECTOR_TITLE"), Loc.get("ui", "role.list"));
        List<Empire> empires = Reflect.get(ui, "empires");
        if (empires != null) {
            for (final Empire e : new ArrayList<Empire>(empires)) {
                b.addItem(ControlId.referenced(e, CompositeKey.of("races", "emp", e.id)), empireNode(e));
            }
        }
        b.popContext();

        b.beginStop("content");
        switch (tab()) {
            case INTELLIGENCE:
                intel.build(b);
                break;
            case MILITARY:
                military.build(b);
                break;
            case STATUS:
                status.build(b);
                break;
            default:
                diplomacy.build(b);
                break;
        }

        b.beginStop("screen");
        // The selected empire's colour icon in the list (a click opens the picker).
        b.addItem(ControlId.structural("races-color"), colorNode());
        BasePanel title = Reflect.get(ui, "titlePanel");
        NodeVtable help = Ctl.shapeButton(() -> Loc.get("ui", "races.help"), title,
                () -> Reflect.get(ui(), "titlePanel") == null ? null
                        : Reflect.<Shape>get(Reflect.get(ui(), "titlePanel"), "helpBox"), null);
        Ctl.hinted(help, () -> Hints.of().add("hint.backslash", Loc.get("ui", "races.hotkeys")).lines());
        b.addItem(ControlId.structural("races-help"), help);
        final ExitButton exit = find(ui, ExitButton.class);
        if (exit != null) {
            NodeVtable ex = Ctl.button(() -> Reflect.call(exit, "label"), null,
                    () -> Mouse.click(exit, Mouse.center(new java.awt.Rectangle(0, 0, exit.getWidth(),
                            exit.getHeight())), 1, 0));
            Ctl.at(ex, exit, () -> new java.awt.Rectangle(0, 0, exit.getWidth(), exit.getHeight()));
            b.addItem(ControlId.structural("races-exit"), ex);
        }
    }

    private NodeVtable tabNode(final int i) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TAB;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(() -> Game.t(TAB_LABELS[i]), false, AnnouncementKinds.LABEL));
        vt.selected = () -> TABS[i].equals(tab());
        vt.onFocus = () -> selectTab(i);
        vt.onActivate = () -> selectTab(i);
        BasePanel title = Reflect.get(ui(), "titlePanel");
        return Ctl.at(vt, title, () -> Reflect.get(ui(), TAB_BOXES[i]));
    }

    // The tab's box on the title bar, clicked as the mouse would.
    private void selectTab(int i) {
        if (TABS[i].equals(tab())) {
            return;
        }
        BasePanel title = Reflect.get(ui(), "titlePanel");
        Ctl.click(title, () -> Reflect.get(ui(), TAB_BOXES[i]), 1, 0);
        if (!TABS[i].equals(tab())) {
            // Not drawn yet: the game's Tab key goes round to it.
            for (int n = 0; n < TABS.length && !TABS[i].equals(tab()); n++) {
                Game.press(KeyEvent.VK_TAB);
            }
        }
    }

    private NodeVtable empireNode(final Empire e) {
        // Moving onto an empire selects it (the game's Up/Down), so "selected"
        // is not said of each one.
        NodeVtable vt = new NodeVtable();
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(e::civilizationName, false, AnnouncementKinds.LABEL));
        vt.announcements.add(new NodeAnnouncement(() -> String.join(", ", contactLines(e)), false,
                AnnouncementKinds.VALUE));
        vt.selected = () -> selected() == e;
        vt.details = () -> contactLines(e);
        vt.onFocus = () -> {
            select(e);
            scrollTo(e);
        };
        vt.onActivate = () -> select(e);
        Component pane = Reflect.get(ui(), "raceListingPanel");
        return Ctl.at(vt, pane, () -> {
            java.util.Map<Empire, Shape> boxes = Reflect.get(pane, "contactBoxes");
            return boxes == null ? null : boxes.get(e);
        });
    }

    // The list pane draws the player fixed at the top and scrolls the contacts.
    private void scrollTo(Empire e) {
        List<Empire> empires = Reflect.get(ui(), "empires");
        if (empires == null || e.isPlayer()) {
            return;
        }
        int index = empires.indexOf(e) - 1;
        Scroll.fields(() -> Reflect.get(ui(), "raceListingPanel"), "contactsY", "contactsYMax")
                .to(index, empires.size() - 1);
    }

    private void select(Empire e) {
        if (selected() != e) {
            ui().selectedEmpire(e);
            ui().repaint();
        }
    }

    // RacePlayerRelationsPane.drawContact: the lines under an empire's name.
    static List<String> contactLines(Empire emp) {
        Empire pl = Game.player();
        List<String> out = new ArrayList<String>();
        int age = emp.status().age(pl);
        if (age > 0) {
            out.add(emp.status().lastViewTurn(pl) < 0 ? Loc.get("ui", "races.report_age_none")
                    : Loc.get("ui", "races.report_age", "age", age));
        }
        if (emp.isPlayer()) {
            List<EmpireView> views = pl.contacts();
            out.add(Game.t("RACES_KNOWN_EMPIRES", views.size()));
            if (!views.isEmpty()) {
                int r = 0;
                for (EmpireView v : views) {
                    if (!v.diplomats()) {
                        r++;
                    }
                }
                out.add(Game.t("RACES_RECALLED_DIPLOMATS", r));
            }
            return out;
        }
        EmpireView view = pl.viewForEmpire(emp.id);
        if (view.inEconomicRange()) {
            out.add(treatyLine(view.embassy().treaty()));
            int level = view.trade().level();
            out.add(level == 0 ? Game.t("RACES_TRADE_NONE") : Game.t("RACES_TRADE_LEVEL", level));
        } else {
            out.add(Game.t("RACES_OUT_OF_RANGE"));
        }
        String portrait = portraitText(emp, view);
        if (portrait != null) {
            out.add(portrait);
        }
        if (!emp.masksDiplomacy()) {
            out.add(relations(view));
        }
        if (view.embassy().muted()) {
            out.add(Loc.get("ui", "races.muted"));
        }
        return out;
    }

    // RacePlayerRelationsPane.drawRaceImage: the text written over the
    // portrait (out of range is already the line beside it; out of range
    // with our diplomat recalled the game strikes the portrait through
    // instead, said with its own recalled words).
    private static String portraitText(Empire emp, EmpireView view) {
        Empire pl = Game.player();
        boolean ours = view.embassy().diplomatGone();
        boolean theirs = view.otherView().embassy().diplomatGone();
        if (!view.inEconomicRange()) {
            return ours ? pl.replaceTokens(Game.t("RACES_DIPLOMAT_RECALLED"), "alien") : null;
        }
        if (ours && theirs) {
            return Game.t("RACES_DIPLOMATS_RECALLED");
        }
        if (ours) {
            return pl.replaceTokens(Game.t("RACES_DIPLOMAT_RECALLED"), "alien");
        }
        if (theirs) {
            return emp.replaceTokens(Game.t("RACES_DIPLOMAT_RECALLED", emp.raceName()), "alien");
        }
        return null;
    }

    /** The treaty as the game words it, with the cold-war note and an alliance's stars. */
    static String treatyLine(DiplomaticTreaty treaty) {
        Empire pl = Game.player();
        String s = treaty.status(pl);
        if (treaty.isPeace() && GameSession.instance().options().isColdWarMode()) {
            s += " " + Game.t("RACES_COLD_WAR");
        }
        if (treaty.isAlliance()) {
            int val = ((TreatyAlliance) treaty).standing(pl);
            int halves = val < 0 ? 0 : Math.min(10, val / 10 + 1);
            s = Loc.get("ui", "races.stars", "treaty", s, "stars",
                    halves % 2 == 0 ? String.valueOf(halves / 2) : (halves / 2) + ".5");
        }
        return s;
    }

    /** The relations bar's word (RacesDiplomacyUI's meter scale). */
    static String relations(EmpireView view) {
        float relations = view.otherView().embassy().relations();
        String[] ids = RacesDiplomacyUI.relationIds;
        float pct = (relations + 100) / 200.0f;
        int i = (int) (pct / (1.0f / ids.length));
        i = Math.max(0, Math.min(ids.length - 1, i));
        return Game.t(ids[i]);
    }

    // The empire's colour icon in the list, as a dropdown (owner, 2026-12-01:
    // dropdowns work the same everywhere): Enter is the icon's click, which
    // opens the game's colour picker (RacesDialogs.SetColor), its list.
    private NodeVtable colorNode() {
        Supplier<String> label = () -> Loc.get("ui", "races.color", "empire", selected().raceName());
        Supplier<String> value = () -> rotpa.module.game.EmpireColors.name(
                GameSession.instance().options().color(selected().colorId()));
        NodeVtable vt = Ctl.button(label, null, () -> clickColor(1, 0));
        vt.controlType = rotpa.core.graph.ControlTypes.DROPDOWN;
        vt.announcements = new java.util.ArrayList<rotpa.core.graph.NodeAnnouncement>(vt.announcements);
        vt.announcements.add(1, new rotpa.core.graph.NodeAnnouncement(value, true,
                rotpa.core.graph.AnnouncementKinds.VALUE));
        vt.onAdjust = rotpa.module.game.Dropdown.NO_ARROWS;
        // Every click goes to the icon as the mouse's would: Ctrl+Shift+right
        // click there is the game's empire swap (RACES_HELP_0H).
        vt.onClick = this::clickColor;
        Ctl.at(vt, Reflect.get(ui(), "raceListingPanel"), () -> {
            java.util.Map<Empire, Shape> icons = Reflect.get(ui(), "colorIcons");
            return icons == null ? null : icons.get(selected());
        });
        return Ctl.hinted(vt, () -> Hints.of().add("hint.ctrl_shift_backslash", Loc.get("ui", "races.hint.swap"))
                .lines());
    }

    private void clickColor(int button, int mods) {
        Empire e = selected();
        Object pane = Reflect.get(ui(), "raceListingPanel");
        java.util.Map<Empire, Shape> icons = Reflect.get(ui(), "colorIcons");
        Shape icon = icons == null ? null : icons.get(e);
        if (pane instanceof Component && Ctl.drawn(icon)) {
            Mouse.click((Component) pane, Ctl.center(icon), button, mods);
        } else {
            Speech.say(Loc.get("ui", "state.unavailable"));
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T find(Container c, Class<T> type) {
        for (Component child : c.getComponents()) {
            if (type.isInstance(child)) {
                return (T) child;
            }
            if (child instanceof Container) {
                T found = find((Container) child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> offers = new ArrayList<KeyOffer>();
        Empire e = selected();
        if (!e.isPlayer()) {
            offers.add(new KeyOffer("races.a", "A", Game.t("RACES_DIPLOMACY_AUDIENCE"),
                    () -> Game.press(KeyEvent.VK_A)));
            offers.add(new KeyOffer("races.m", "M", Loc.get("ui", "races.key.mute"), () -> {
                Game.press(KeyEvent.VK_M);
                Speech.say(String.join(", ", contactLines(selected())));
            }));
            offers.add(new KeyOffer("races.r", "R", Loc.get("ui", "races.key.recall"), () -> {
                Game.press(KeyEvent.VK_R);
                Speech.say(Game.player().viewForEmpire(selected().id).embassy().diplomatGone()
                        ? Game.t("RACES_MANAGE_OUR_RECALLED") : Game.t("RACES_DIPLOMACY_AUDIENCE"));
            }));
        } else {
            offers.add(new KeyOffer("races.d", "D", Game.t("RACES_DIPLOMACY_MANAGE_DIPLOMATS"),
                    () -> Game.press(KeyEvent.VK_D)));
            offers.add(new KeyOffer("races.s", "S", Game.t("RACES_INTEL_BUREAU_MANAGE"),
                    () -> Game.press(KeyEvent.VK_S)));
        }
        return offers;
    }
}
