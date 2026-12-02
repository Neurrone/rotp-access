package rotpa.module.map;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.RotPUI;
import rotp.ui.history.HistoryUI;
import rotp.ui.main.GalaxyMapPanel;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Narrate;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.HelpHotkeys;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.settings.Events;

/**
 * The History screen (HistoryUI, a glass pane over the frame, from the Races
 * status page or the game-over screen): the turn replay. The map is a cursor
 * over the replayed turn ({@link HistoryMap}); then the turn bar (Left/Right
 * a turn, Shift a tenth of the game, both through the game's own handlers),
 * the Back, Play (Pause, Reset), Forward and Exit buttons and the map's zoom
 * buttons, each clicked where the game draws it; then the empire list the
 * replay draws on the map's right, in its order (most systems first), with
 * each empire's systems at that turn or "Extinct". The replay draws no
 * fleets (its map handler's drawShips is false), so none are read.
 *
 * <p>Each turn the replay moves to is spoken: while it plays, just the turn;
 * stepped, the turn and the systems that changed owner since the turn before
 * (the star labels that change colour). The digits (pace) and B, F, P, R stay
 * the game's (owner ruling); the cursor keys take over its arrows and
 * main-row +/- (pan and zoom) as on the galaxy map.</p>
 */
public final class HistoryScreen extends AccessScreen {
    static final ControlId MAP = ControlId.structural(CompositeKey.of("history", "map"));
    private static final ControlId SLIDER = ControlId.structural(CompositeKey.of("history", "turn"));

    private final HistoryMap map;
    private final GraphNavigator nav;
    private int lastTurn = -1;
    private Boolean lastPaused;

    public HistoryScreen(HistoryMap map, GraphNavigator nav) {
        this.map = map;
        this.nav = nav;
    }

    @Override
    public String key() {
        return "history";
    }

    @Override
    public int layer() {
        return 20; // a glass pane over whatever screen opened it
    }

    @Override
    public boolean isActive() {
        HistoryUI h = HistoryMap.ui();
        if (h == null) {
            map.closed();
            lastTurn = -1;
            lastPaused = null;
            return false;
        }
        map.opened(h);
        return true;
    }

    /** The map cursor has the keys: this screen on top with focus on its map. */
    boolean cursorActive() {
        return HistoryMap.ui() != null && nav.screen() == this && MAP.equals(nav.focusedId());
    }

    @Override
    public boolean holdsNavKeys() {
        return true; // the game pans the map with the arrows a list edge would hand it
    }

    @Override
    public String screenName() {
        HistoryUI h = HistoryMap.ui();
        if (h == null) {
            return null;
        }
        namedAt = System.nanoTime();
        return Loc.get("ui", "map.then", "first", title(h), "then", turnText(h));
    }

    // When the screen's name was last said: a map landing right after it
    // leaves out the stop's own name, as on the galactic map.
    private long namedAt;

    private boolean justNamed() {
        return System.nanoTime() - namedAt < 200_000_000L;
    }

    private static String title(HistoryUI h) {
        return GameText.t(Boolean.TRUE.equals(Reflect.get(h, "showAll")) ? "HISTORY_TITLE_ALL" : "HISTORY_TITLE");
    }

    static String turnText(HistoryUI h) {
        return GameText.t("HISTORY_TURN_DESC", String.valueOf(HistoryMap.turn(h)),
                String.valueOf(HistoryMap.maxTurn(h)));
    }

    @Override
    public Object initialFocusStop() {
        return "map";
    }

    // ---- per frame: the replay moving on ----

    /** Per tick while the screen is up: speaks the turn the replay moved to. */
    public void tick() {
        HistoryUI h = HistoryMap.ui();
        if (h == null) {
            return;
        }
        int turn = HistoryMap.turn(h);
        boolean paused = Boolean.TRUE.equals(Reflect.get(h, "paused"));
        if (lastTurn < 0) {
            lastTurn = turn;
            lastPaused = paused;
            return;
        }
        if (turn != lastTurn) {
            // On the turn bar its own value already says the turn: only the changes are added.
            boolean onBar = nav.screen() == this && SLIDER.equals(nav.focusedId());
            String line = onBar ? null : turnText(h);
            if (paused && Math.abs(turn - lastTurn) == 1) {
                String changes = changes(h, Math.min(turn, lastTurn), Math.max(turn, lastTurn));
                if (changes != null) {
                    line = line == null ? changes : Loc.get("ui", "map.then", "first", line, "then", changes);
                }
            }
            lastTurn = turn;
            if (line != null) {
                if (!paused) {
                    rotpa.module.Speech.say(line); // playing: each turn supersedes the last, kept out of the log
                } else {
                    // The replay's position: spoken, never logged (owner, 2026-12-03).
                    Narrate.announce(Events.NOTICE, line, !onBar);
                }
            }
        }
        if (lastPaused != null && lastPaused != paused) {
            lastPaused = paused;
            Narrate.announce(Events.NOTICE, playLabel(h), false);
        }
        lastPaused = paused;
    }

    // Systems whose owner differs between the two turns, as the later one shows them.
    private static String changes(HistoryUI h, int before, int after) {
        int shown = HistoryMap.turn(h);
        List<String> out = new ArrayList<String>();
        int n = rotp.model.game.GameSession.instance().galaxy().numStarSystems();
        Empire pl = GameMap.player();
        int count = 0;
        for (int i = 0; i < n; i++) {
            StarSystem s = GameMap.galaxy().system(i);
            if (s == null || pl.hiddenSystem(s)) {
                continue;
            }
            int a = h.sysData(i, before);
            int b = h.sysData(i, after);
            if (a == b) {
                continue;
            }
            count++;
            if (out.size() < 8) {
                int now = h.sysData(i, shown);
                Empire e = now == Empire.NULL_ID ? null : GameMap.galaxy().empire(now);
                String name = Glance.systemName(s);
                out.add(e == null ? Loc.get("ui", "history.change_unowned", "name", name)
                        : Loc.get("ui", "history.system_owned", "name", name, "owner", e.raceName()));
            }
        }
        if (count == 0) {
            return null;
        }
        String list = String.join(", ", out);
        if (count > out.size()) {
            list = Loc.get("ui", "map.summary.more", "names", list, "count", count - out.size());
        }
        return Loc.plural("ui", "history.changes", count, "list", list);
    }

    // ---- the graph ----

    @Override
    public void build(GraphBuilder b) {
        final HistoryUI h = HistoryMap.ui();
        if (h == null) {
            return;
        }
        final Component buttons = Reflect.get(h, "buttonsPanel");
        final GalaxyMapPanel mapPanel = HistoryMap.mapPanel(h);

        // The same places as on the galactic map's ring (owner, 2026-11-30): the
        // bar along the bottom (its buttons, then the turn bar under them), the
        // toolbar (the zoom buttons at the top left), the map, then the empire
        // list on the right. Focus starts on the map.
        b.beginStop("buttons");
        button(b, h, buttons, "back", () -> stripArrows(GameText.t("HISTORY_BACK")), "prevTurnBox",
                () -> HistoryMap.turn(h) > 0);
        button(b, h, buttons, "play", () -> playLabel(h), "playBox", null);
        button(b, h, buttons, "forward", () -> stripArrows(GameText.t("HISTORY_FORWARD")), "nextTurnBox",
                () -> HistoryMap.turn(h) < HistoryMap.maxTurn(h));
        button(b, h, buttons, "exit", () -> stripArrows(GameText.t("HISTORY_EXIT")), "exitBox", null);

        b.beginStop("turn");
        NodeVtable slider = new NodeVtable();
        slider.controlType = ControlTypes.SLIDER;
        slider.announcements = new ArrayList<NodeAnnouncement>();
        slider.announcements.add(new NodeAnnouncement(() -> Loc.get("ui", "history.turn_bar"), false,
                AnnouncementKinds.LABEL));
        slider.announcements.add(new NodeAnnouncement(() -> turnText(h), true, AnnouncementKinds.VALUE));
        rotpa.module.game.Sliders.withEnds(slider);
        slider.onAdjust = (sign, large) -> adjust(h, sign, large);
        slider.hotspot = boxSpot(buttons, "sliderBox");
        b.addItem(SLIDER, slider);

        b.beginStop("toolbar");
        b.pushContext(Loc.get("ui", "map.controls"));
        zoom(b, h, mapPanel, 1, "history.zoom_in");
        zoom(b, h, mapPanel, 0, "history.zoom_out");
        b.popContext();
        b.beginStop("map");
        NodeVtable cursor = new NodeVtable();
        cursor.controlType = ControlTypes.TEXT;
        cursor.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                NodeAnnouncement.kinded(() -> justNamed() ? null : Loc.get("ui", "map.stop"),
                        AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(() -> map.glance(h), AnnouncementKinds.VALUE)));
        cursor.details = () -> Collections.singletonList(Loc.get("ui", "history.map_hint"));
        if (mapPanel != null) {
            cursor.hotspot = GameControls.spot(mapPanel);
        }
        b.addItem(MAP, cursor);
        b.setStart(MAP);

        b.beginStop("empires");
        b.pushContext(GameText.t("HISTORY_EMPIRE"));
        List<Empire> empires = shownEmpires(h);
        for (int i = 0; i < empires.size(); i++) {
            final Empire e = empires.get(i);
            final int row = i;
            NodeVtable vt = GameControls.text(() -> {
                int n = h.sysCount(e.id, HistoryMap.turn(h));
                String count = n == 0 ? GameText.t("HISTORY_EXTINCT")
                        : Loc.get("ui", "diplo.pair", "label", GameText.t("HISTORY_SYSTEMS"), "value", n);
                return Loc.get("ui", "map.then", "first", e.raceName(), "then", count);
            });
            if (mapPanel != null) {
                vt.hotspot = new Hotspot(mapPanel, () -> empireRow(h, mapPanel, row));
            }
            b.addItem(ControlId.referenced(e, CompositeKey.of("history", "empire", e.id)), vt);
        }
        b.popContext();
    }

    // The empires the list draws, in its order (HistoryUI.sortEmpireList, paintOverMap's filter).
    private static List<Empire> shownEmpires(HistoryUI h) {
        List<Empire> sorted = Reflect.get(h, "sortedEmpires");
        List<Empire> out = new ArrayList<Empire>();
        if (sorted == null) {
            return out;
        }
        final int turn = HistoryMap.turn(h);
        boolean all = Boolean.TRUE.equals(Reflect.get(h, "showAll"));
        for (Empire e : sorted) {
            if (all || h.sysCount(e.id, turn) > 0) {
                out.add(e);
            }
        }
        return out;
    }

    // Where paintOverMap draws the list's row (the pane's width and height, its line height).
    private static Rectangle empireRow(HistoryUI h, GalaxyMapPanel map, int row) {
        Component pane = Reflect.get(h, "mapPane");
        if (pane == null) {
            return null;
        }
        int shown = shownEmpires(h).size();
        int lineH = (pane.getHeight() - RotPUI.scaledSize(90)) / Math.max(31, shown);
        int x1 = pane.getWidth() - RotPUI.scaledSize(120);
        int y = RotPUI.scaledSize(40) + lineH * (row + 1);
        return new Rectangle(x1 - RotPUI.scaledSize(50), y - lineH + 2, RotPUI.scaledSize(160), lineH);
    }

    static String playLabel(HistoryUI h) {
        if (HistoryMap.turn(h) >= HistoryMap.maxTurn(h)) {
            return stripArrows(GameText.t("HISTORY_RESET"));
        }
        return stripArrows(GameText.t(Boolean.TRUE.equals(Reflect.get(h, "paused")) ? "HISTORY_PLAY" : "HISTORY_PAUSE"));
    }

    // The game's button labels carry arrow glyphs ("Forward ▷"); the word is what is said.
    private static String stripArrows(String s) {
        return s.replaceAll("[\\u2190-\\u21FF\\u2300-\\u23FF\\u25A0-\\u25FF\\u2B00-\\u2BFF]", "").trim();
    }

    private static Hotspot boxSpot(Component owner, String field) {
        return owner == null ? null : new Hotspot(owner, () -> {
            Rectangle r = Reflect.get(owner, field);
            return r == null ? null : new Rectangle(r);
        });
    }

    private void button(GraphBuilder b, HistoryUI h, Component owner, String id,
            java.util.function.Supplier<String> label, String field, java.util.function.BooleanSupplier enabled) {
        NodeVtable vt = GameControls.button(label, enabled, null);
        vt.hotspot = boxSpot(owner, field);
        vt.onActivate = () -> {
            if (enabled != null && !enabled.getAsBoolean()) {
                rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            Rectangle r = owner == null ? null : Reflect.get(owner, field);
            GameControls.click(owner, r, 1, 0, "history " + id);
            if ("play".equals(id)) { // Back and Forward: the turn they move to is spoken by tick
                // Said here as the button's new state; tick must not say the change again.
                lastPaused = Boolean.TRUE.equals(Reflect.get(h, "paused"));
                nav.speakState(label.get());
            }
        };
        b.addItem(ControlId.structural(CompositeKey.of("history", id)), vt);
    }

    // The map's zoom widgets (HistoryUI's control sprites), clicked through the map's own click path.
    private void zoom(GraphBuilder b, HistoryUI h, GalaxyMapPanel mapPanel, int index, String labelKey) {
        List<?> controls = Reflect.get(h, "controls");
        if (controls == null || controls.size() <= index || mapPanel == null) {
            return;
        }
        final rotp.ui.sprites.MapSprite sprite = (rotp.ui.sprites.MapSprite) controls.get(index);
        NodeVtable vt = GameControls.button(() -> Loc.get("ui", labelKey), null, null);
        vt.hotspot = new Hotspot(mapPanel, () -> sprite.getBox() == null ? null : new Rectangle(sprite.getBox()));
        vt.onActivate = () -> GameControls.click(mapPanel, sprite.getBox(), 1, 0, labelKey);
        b.addItem(ControlId.structural(CompositeKey.of("history", labelKey)), vt);
    }

    // The turn bar: a turn through the game's own Back/Forward, a tenth of the game by a click on the bar.
    private void adjust(HistoryUI h, int sign, boolean large) {
        int max = HistoryMap.maxTurn(h);
        int turn = HistoryMap.turn(h);
        if (!large || max <= 0) {
            if (sign < 0) {
                h.previousTurn();
            } else {
                h.nextTurn();
            }
            return;
        }
        Component owner = Reflect.get(h, "buttonsPanel");
        Rectangle bar = owner == null ? null : Reflect.get(owner, "sliderBox");
        if (bar == null || bar.width <= 0) {
            return;
        }
        int target = Math.max(0, Math.min(max, turn + sign * Math.max(1, max / 10)));
        if (target >= max) {
            for (int t = turn; t < max; t++) {
                h.nextTurn();
            }
            return;
        }
        // HistoryButtonsPanel.mouseReleased: turn = maxTurn * (x - sliderX) / sliderW.
        int x = bar.x + (int) Math.ceil((double) target * bar.width / max);
        x = Math.min(bar.x + bar.width - 1, x);
        rotpa.module.game.Mouse.click(owner, new java.awt.Point(x, bar.y + bar.height / 2), 1, 0);
    }

    // ---- keys ----

    @Override
    public List<KeyOffer> keys() {
        // The replay's own list (HISTORY_HELP_HK) but for the pan and zoom keys the cursor takes over.
        return HelpHotkeys.offers("HISTORY_HELP_HK", "history.game", k -> {
            String key = k.trim().toLowerCase();
            return HelpHotkeys.modHelpKey(k) || key.startsWith("arrow") || key.startsWith("+")
                    || key.startsWith("mouse") || key.startsWith("shift+f1");
        });
    }
}
