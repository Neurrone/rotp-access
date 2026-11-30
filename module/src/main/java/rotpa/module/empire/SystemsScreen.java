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
        return Loc.get("ui", "empire.title_tab", "title", W.t("SYSTEMS_TITLE"), "tab",
                W.t(TAB_LABELS[tabIndex(ui)]));
    }

    // ---- the map ----

    @Override
    public int visibleRight() {
        Component side = Reflect.get(ui(), "displayPanel");
        return side == null || !side.isShowing() ? Integer.MAX_VALUE : side.getX();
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
        // The tab's cross on the star (SystemsUI.alertColor), its colour being its
        // meaning, said as a word with the game's alert text; no cross, no alert
        // (the text is otherwise only in the side panel of the selected system).
        java.awt.Color cross = ui.alertColor(sv);
        String alert = null;
        if (cross != null) {
            String text = ui.alertDescription(sv);
            String colour = crossColour(cross);
            alert = text == null || text.isEmpty() ? Loc.get("ui", "empire.systems.cross", "colour", colour)
                    : Loc.get("ui", "empire.systems.cross_alert", "colour", colour, "alert", text);
        }
        return W.join(label, alert);
    }

    // MainUI's alert colours by name.
    private static String crossColour(java.awt.Color c) {
        int rgb = c.getRGB() & 0xffffff;
        String key;
        if (rgb == (rotp.ui.main.MainUI.greenAlertC.getRGB() & 0xffffff)) {
            key = "color.green";
        } else if (rgb == (rotp.ui.main.MainUI.redAlertC.getRGB() & 0xffffff)) {
            key = "color.red";
        } else if (rgb == (rotp.ui.main.MainUI.yellowAlertC.getRGB() & 0xffffff)) {
            key = "color.yellow";
        } else if (rgb == (rotp.ui.main.MainUI.blueAlertC.getRGB() & 0xffffff)) {
            key = "color.blue";
        } else if (rgb == (rotp.ui.main.MainUI.limeAlertC.getRGB() & 0xffffff)) {
            key = "color.lime";
        } else if (rgb == (rotp.ui.main.MainUI.orangeAlertC.getRGB() & 0xffffff)) {
            key = "color.orange";
        } else if (rgb == (rotp.ui.main.MainUI.purpleAlertC.getRGB() & 0xffffff)) {
            key = "color.purple";
        } else {
            rotpa.contracts.ModLog.error("systems: an alert colour with no name " + c, null);
            return String.format("#%06x", rgb);
        }
        return Loc.get("ui", key);
    }

    // ---- the panels ----


    // Entering the screen lands on its own panel, the system shown (owner,
    // 2026-11-30); Tab and Shift+Tab go round in screen order from there.
    @Override
    public Object initialFocusStop() {
        return "systems.panel";
    }

    // The view tabs along the top: before the toolbar, as the galactic map's
    // navigation bar is (owner, 2026-11-30: the same places in every ring).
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
        b.addItem(W.id("systems", "flag"), flagNode(ui, summary));
        b.addItem(W.id("systems", "alert"), W.line(() -> {
            StarSystem sys = shown(ui);
            if (sys == null) {
                return "";
            }
            String desc = ui.alertDescription(rotp.model.empires.Empire.thePlayer().sv.view(sys.id));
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

    private NodeVtable flagNode(SystemsUI ui, BasePanel summary) {
        NodeVtable vt = GameControls.button(() -> {
            StarSystem sys = shown(ui());
            List<String> f = sys == null ? Collections.<String>emptyList() : MapText.flags(sys);
            return f.isEmpty() ? Loc.get("ui", "empire.flag.none") : String.join(", ", f);
        }, null, null);
        Runnable after = () -> {
            ui().repaint();
            Speech.say(vt.announcements.get(0).text.get());
        };
        W.painted(vt, summary, () -> W.field(summary, "flagBox"), after);
        W.wheel(vt, summary, () -> W.field(summary, "flagBox"), false, after);
        vt.controlType = ControlTypes.BUTTON;
        return W.hints(vt, () -> Hints.of().add("hint.backslash", Loc.get("ui", "empire.flag.previous"))
                .add("hint.delete", Loc.get("ui", "empire.flag.reset")).lines());
    }

    // SystemHistoryPane: the shown system's events, newest first, those up to its last report.
    private void historyLines(GraphBuilder b, SystemsUI ui, Component pane) {
        b.beginStop("systems.history");
        // The pane's title, drawn with or without events (no placeholder when there are none).
        b.addItem(W.id("systems", "history", "title"), W.line(() -> W.t("SYSTEMS_HISTORY"), pane,
                () -> W.whole(pane)));
        List<String> events = events(shown(ui));
        final int count = events.size();
        for (int i = 0; i < count; i++) {
            final int n = i;
            NodeVtable vt = W.line(() -> {
                List<String> live = events(shown(ui()));
                return n < live.size() ? live.get(n) : "";
            }, pane, () -> W.field(pane, "eventsBox"));
            vt.onFocus = () -> scrollHistory(pane, n, count);
            b.addItem(W.id("systems", "history", i), vt);
        }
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
