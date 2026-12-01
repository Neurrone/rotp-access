package rotpa.module.empire;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JTextArea;

import rotp.model.Sprite;
import rotp.model.empires.SystemView;
import rotp.model.events.StarSystemEvent;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.ExitButton;
import rotp.ui.map.SystemsUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;
import rotpa.module.map.GalaxyMap;
import rotpa.module.map.MapText;

/**
 * The Systems screen (SystemsUI): the galaxy map with the cursor, where each
 * star's glance adds what the selected tab shows (its label under the star
 * and its alert), and the side panel (SystemInfoPanel) for the system shown:
 * its name and planet, flag, alert, notes and history. Tab from the cursor
 * goes into the tabs and the panel; Enter on a star selects it as a click
 * does, and the panel follows the hover as the cursor moves, as it does for
 * the mouse.
 */
final class SystemsScreen extends MapHostScreen {
    private static final String[] TABS = {"Explore", "Expand", "Exploit", "Exterminate"};
    private static final String[] TAB_LABELS = {"SYSTEMS_TAB_EXPLORE", "SYSTEMS_TAB_EXPAND", "SYSTEMS_TAB_EXPLOIT",
            "SYSTEMS_TAB_EXTERMINATE"};
    private static final String[] TAB_BOXES = {"exploreBox", "expandBox", "exploitBox", "exterminateBox"};

    SystemsScreen(GraphNavigator nav, GalaxyMap map) {
        super(SystemsUI.class, nav, map);
    }

    @Override
    public String key() {
        return "systems";
    }

    SystemsUI ui() {
        return (SystemsUI) panel();
    }

    @Override
    String hotKeysLabel() {
        return "SYSTEMS_HELP_HK";
    }

    static String tab(SystemsUI ui) {
        String t = Reflect.get(ui, "selectedTab");
        return t == null ? TABS[0] : t;
    }

    private static int tabIndex(SystemsUI ui) {
        String t = tab(ui);
        for (int i = 0; i < TABS.length; i++) {
            if (TABS[i].equals(t)) {
                return i;
            }
        }
        return 0;
    }

    @Override
    String title() {
        SystemsUI ui = ui();
        return Loc.get("ui", "empire.title_tab", "title", Loc.get("ui", "screen.named", "name", W.t("SYSTEMS_TITLE")), "tab",
                W.t(TAB_LABELS[tabIndex(ui)]));
    }

    // ---- the map ----

    @Override
    public int visibleRight() {
        Component side = Reflect.get(ui(), "displayPanel");
        return side == null || !side.isShowing() ? Integer.MAX_VALUE : side.getX();
    }

    // SystemsUI.clickingOnSprite ignores ships: only stars are taken.
    @Override
    public String refusal(Sprite s) {
        return s instanceof StarSystem ? null : Loc.get("ui", "empire.systems.not_selectable");
    }

    @Override
    public void select(Sprite s) {
        SystemsUI ui = ui();
        if (!(s instanceof StarSystem)) {
            // The game ignores clicks on ships here (SystemsUI.clickingOnSprite).
            Speech.say(Loc.get("ui", "empire.systems.not_selectable"));
            return;
        }
        ui.clickingOnSprite(s, 1, false, true, false, null);
        ui.repaint();
        StarSystem now = ui.lastSystemSelected();
        Speech.say(Loc.get("ui", now == s ? "map.select.done" : "map.select.refused", "name",
                MapText.systemName((StarSystem) s)));
    }

    @Override
    public IMappedObject selection() {
        SystemsUI ui = ui();
        Sprite s = ui == null ? null : ui.clickedSprite();
        return s instanceof StarSystem ? (IMappedObject) s : null;
    }

    /** The tab's label under the star and the tab's alert for it (the side panel's System Alert). */
    @Override
    public String extra(Object ref) {
        if (!(ref instanceof StarSystem)) {
            return null;
        }
        SystemsUI ui = ui();
        StarSystem sys = (StarSystem) ref;
        String label = ui.systemLabel2(sys);
        label = label == null ? null : label.trim().replaceAll("\s{2,}", " "); // the game pads its label with spaces
        SystemView sv = rotp.model.empires.Empire.thePlayer().sv.view(sys.id);
        // The tab's alert marker on the star (SystemsUI.alertColor: a coloured
        // cross), said by what it is rather than how it looks (owner,
        // 2026-11-30): the game's "System Alert" and its text; no marker, no
        // alert (the text is otherwise only in the side panel of the selected system).
        String alert = null;
        if (ui.alertColor(sv) != null) {
            String text = alertText(ui, sv, SystemAlerts.of(ui, tabIndex(ui), sv));
            alert = text == null || text.isEmpty() ? W.t("SYSTEMS_ALERT")
                    : Loc.get("ui", "empire.systems.alert", "label", W.t("SYSTEMS_ALERT"), "alert", text);
        }
        return W.join(label, alert);
    }


    /**
     * What the marker means: the game's alert text, except where it does not
     * explain the marker (the year display on Expand and Exploit, whose text
     * still follows the turn display's logic, or no text): then the marker's
     * kind in words.
     */
    static String alertText(SystemsUI ui, SystemView sv, SystemAlerts.Kind k) {
        boolean known = k != null && k != SystemAlerts.Kind.OTHER;
        int tab = tabIndex(ui);
        if (known && SystemAlerts.yearMode(ui) && (tab == SystemAlerts.EXPAND || tab == SystemAlerts.EXPLOIT)) {
            return k.text();
        }
        String text = plainKeys(ui.alertDescription(sv));
        return (text == null || text.trim().isEmpty()) && known ? k.text() : text;
    }

    private static final java.util.regex.Pattern MONSTER_KEY = java.util.regex.Pattern
            .compile("SYSTEMS_STATUS_SPACE([A-Z]+)");

    /**
     * The game's monster event status comes as a raw key
     * ("SYSTEMS_STATUS_SPACEAMOEBA": its key lacks the underscore its label
     * has): said with the label it means, or plainly when there is none.
     */
    static String plainKeys(String text) {
        if (text == null) {
            return null;
        }
        java.util.regex.Matcher m = MONSTER_KEY.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String key = "SYSTEMS_STATUS_SPACE_" + m.group(1);
            String label = W.t(key);
            if (label == null || label.equals(key)) {
                label = Loc.get("ui", "empire.systems.monster");
            }
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(label));
        }
        m.appendTail(out);
        return out.toString();
    }

    @Override
    public rotpa.core.map.ScannerCategory scannerCategory() {
        final SystemsUI ui = ui();
        final int tab = tabIndex(ui);
        return SystemAlerts.category(ui, tab, TABS[tab], () -> W.t(TAB_LABELS[tab]));
    }

    @Override
    String stopLabel() {
        return Loc.get("ui", "empire.systems.map_stop", "map", Loc.get("ui", "map.stop"), "tab",
                W.t(TAB_LABELS[tabIndex(ui())]));
    }

    // ---- the panels ----


    // Entering the screen lands on its view tabs along the top (owner,
    // 2026-11-30); Tab and Shift+Tab go round in screen order from there.
    @Override
    public Object initialFocusStop() {
        return "systems.tabs";
    }

    // The view tabs along the top: after the toolbar, just before the map (owner, 2026-11-30).
    @Override
    void buildBars(GraphBuilder b) {
        final SystemsUI ui = ui();
        b.beginStop("systems.tabs");
        b.startRow("systems.tabs");
        BasePanel titlePanel = Reflect.get(ui, "titlePanel");
        for (int i = 0; i < TABS.length; i++) {
            b.addItem(W.id("systems", "tab", i), tabNode(ui, titlePanel, i));
        }
        b.endRow();
    }

    @Override
    void buildPanels(GraphBuilder b) {
        final SystemsUI ui = ui();
        b.beginStop("systems.panel");
        BasePanel info = Reflect.get(ui, "displayPanel");
        Component graphic = Reflect.get(info, "graphicPane");
        BasePanel summary = Reflect.get(info, "summaryPane");
        BasePanel flags = Reflect.get(info, "systemFlagsPane");
        Component history = W.find(info, "SystemHistoryPane");
        b.pushContext(Loc.get("ui", "empire.systems.panel"));
        // Top to bottom: the planet picture with what it draws, then the summary's descriptive name.
        StarSystem now = shown(ui);
        if (now != null && !String.join("", ColonyPanes.planetLines(now, false)).trim().isEmpty()) {
            // An unscouted, unnamed star's picture draws no text at all.
            b.addItem(W.id("systems", "planet"), W.line(() -> {
                StarSystem sys = shown(ui);
                return sys == null ? "" : String.join(", ", ColonyPanes.planetLines(sys, false));
            }, graphic));
        }
        b.addItem(W.id("systems", "name"), W.line(() -> {
            StarSystem sys = shown(ui);
            return sys == null ? "" : rotp.model.empires.Empire.thePlayer().sv.descriptiveName(sys.id);
        }, summary));
        flagNode(b, summary);
        b.addItem(W.id("systems", "alert"), W.line(() -> {
            StarSystem sys = shown(ui);
            if (sys == null) {
                return "";
            }
            String desc = plainKeys(ui.alertDescription(rotp.model.empires.Empire.thePlayer().sv.view(sys.id)));
            return Loc.get("ui", "diplo.pair", "label", W.t("SYSTEMS_ALERT"), "value",
                    desc == null ? W.t("SYSTEMS_NO_ALERTS") : desc);
        }, flags, () -> flags == null ? null : new Rectangle(0, 0, flags.getWidth(), Math.max(0, flags.getHeight() - 100))));
        JTextArea notes = Reflect.get(flags, "comments");
        if (notes != null) {
            NodeVtable vt = TextEdit.node(notes, new TextEdit.Spec(() -> Loc.get("ui", "empire.systems.notes"),
                    () -> {
                        notes.dispatchEvent(new MouseEvent(notes, MouseEvent.MOUSE_ENTERED,
                                System.currentTimeMillis(), 0, 1, 1, 0, false));
                        // The game's prompt text is not a note: typing replaces it, as a
                        // player selecting it with the mouse would.
                        if (notes.getText().equals(W.t("SYSTEMS_ENTER_NOTES"))) {
                            notes.selectAll();
                        }
                    },
                    () -> notes.dispatchEvent(new MouseEvent(notes, MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, 1, 1, 0, false)),
                    false), null);
            vt.hotspot = GameControls.spot(notes);
            b.addItem(W.id("systems", "notes"), vt);
        }
        b.popContext();
        historyLines(b, ui, history);

        b.beginStop("systems.screen");
        BasePanel titlePanel = Reflect.get(ui, "titlePanel");
        b.addItem(W.id("systems", "help"), W.hints(W.painted(GameControls.button(() -> Loc.get("ui", "races.help"),
                null, null), titlePanel, () -> W.field(titlePanel, "helpBox"), null),
                () -> Hints.of().add("hint.backslash", Loc.get("ui", "races.hotkeys")).lines()));
        ExitButton exit = GameControls.find(ui, ExitButton.class);
        if (exit != null) {
            b.addItem(W.id("systems", "exit"), W.painted(GameControls.button(() -> Reflect.call(exit, "label"), null,
                    null), exit, () -> W.whole(exit), null));
        }
    }

    // The system the panel shows: the hovered one, else the selected one (SystemsUI.systemToDisplay).
    private static StarSystem shown(SystemsUI ui) {
        return ui == null ? null : ui.systemToDisplay();
    }

    private NodeVtable tabNode(SystemsUI ui, BasePanel titlePanel, int i) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TAB;
        vt.announcements = new ArrayList<NodeAnnouncement>();
        vt.announcements.add(new NodeAnnouncement(() -> W.t(TAB_LABELS[i]), false, AnnouncementKinds.LABEL));
        vt.selected = () -> tabIndex(ui()) == i;
        Runnable select = () -> {
            if (tabIndex(ui()) != i) {
                W.click(titlePanel, W.field(ui(), TAB_BOXES[i]), 1, 0);
            }
        };
        vt.onFocus = select;
        vt.onActivate = select;
        return W.at(vt, titlePanel, () -> W.field(ui(), TAB_BOXES[i]));
    }

    // The shown system's flag, as a dropdown (game/FlagChoice): choosing steps
    // the game's left click on it; Delete is its middle click (no flag).
    private void flagNode(GraphBuilder b, BasePanel summary) {
        rotpa.module.game.FlagChoice.build(b, W.id("systems", "flag"), () -> {
            StarSystem sys = shown(ui());
            return sys == null ? -1 : sys.id;
        }, W.at(new NodeVtable(), summary, () -> W.field(summary, "flagBox")).hotspot,
                () -> W.hover(summary, W.field(summary, "flagBox")),
                mods -> {
                    boolean ok = !W.busy() && W.click(summary, W.field(summary, "flagBox"), 1, mods);
                    ui().repaint();
                    return ok;
                },
                mods -> {
                    if (!W.busy() && W.click(summary, W.field(summary, "flagBox"), 2, mods)) {
                        ui().repaint();
                    }
                }, null, null);
    }

    // SystemHistoryPane: the shown system's events, newest first, those up to its last report.
    // The System History box: a stop named by its title as the game draws it,
    // whose items are its rows (owner, 2026-11-30); an empty box reads "None".
    private void historyLines(GraphBuilder b, SystemsUI ui, Component pane) {
        b.beginStop("systems.history");
        b.pushContext(W.id("systems", "history", "box"), () -> W.t("SYSTEMS_HISTORY"));
        List<String> events = events(shown(ui));
        final int count = events.size();
        if (count == 0) {
            b.addItem(W.id("systems", "history", "none"), W.line(() -> Loc.get("ui", "empire.none"), pane,
                    () -> W.field(pane, "eventsBox")));
        }
        for (int i = 0; i < count; i++) {
            final int n = i;
            NodeVtable vt = W.line(() -> {
                List<String> live = events(shown(ui()));
                return n < live.size() ? live.get(n) : "";
            }, pane, () -> W.field(pane, "eventsBox"));
            vt.onFocus = () -> scrollHistory(pane, n, count);
            b.addItem(W.id("systems", "history", i), vt);
        }
        b.popContext();
    }

    private static List<String> events(StarSystem sys) {
        List<String> out = new ArrayList<String>();
        if (sys == null) {
            return out;
        }
        SystemView sv = rotp.model.empires.Empire.thePlayer().sv.view(sys.id);
        if (!sv.scouted()) {
            return out;
        }
        int last = sv.lastReportTurn();
        List<StarSystemEvent> evs = new ArrayList<StarSystemEvent>(sys.events());
        Collections.reverse(evs);
        for (StarSystemEvent ev : evs) {
            if (last >= ev.turn()) {
                out.add(Loc.get("ui", "diplo.pair", "label", ev.year(), "value", ev.description()));
            }
        }
        return out;
    }

    // The pane scrolls by pixels (offsetY up to maxOffsetY): put line n in view.
    private static void scrollHistory(Component pane, int n, int count) {
        Integer max = Reflect.get(pane, "maxOffsetY");
        if (pane == null || max == null || max <= 0 || count <= 1) {
            return;
        }
        Reflect.set(pane, "offsetY", Math.round((float) max * n / (count - 1)));
        pane.repaint();
    }
}
