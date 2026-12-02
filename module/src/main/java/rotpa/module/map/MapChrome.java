package rotpa.module.map;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.Sprite;
import rotp.model.game.GameSession;
import rotp.model.game.IGameOptions;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.main.MainUI;
import rotp.ui.map.IMapHandler;
import rotp.ui.sprites.AFewMoreTurnsSprite;
import rotp.ui.sprites.CleanWidgetSprite;
import rotp.ui.sprites.HelpSprite;
import rotp.ui.sprites.MapControlSprite;
import rotp.ui.sprites.RulesWidgetSprite;
import rotp.ui.sprites.SettingsWidgetSprite;
import rotp.ui.sprites.TechStatusSprite;
import rotp.ui.sprites.TreasurySprite;
import rotp.ui.sprites.YearDisplaySprite;
import rotp.ui.sprites.ZoomInWidgetSprite;
import rotp.ui.sprites.ZoomOutWidgetSprite;
import rotp.ui.util.IParam;
import rotp.util.AdviceBox;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.text.HtmlLines;
import rotpa.module.Glances;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Mouse;
import rotpa.module.game.ParamNodes;
import rotpa.module.game.Reflect;

/**
 * The galaxy maps' own controls, outside any side panel: the control
 * sprites on the map's left edge (rules, settings, zoom, the display
 * toggles, colony cleanliness, a few more turns, spy reports, the six
 * research fields and the treasury; GalaxyMapPanel.baseControls), the
 * handler's own sprites (the main map's year display and help "?", the
 * history's zoom), and on the main map its button bar (Game ... Tech, Next
 * Turn; MainButtonPanel). Each is clicked where the game draws it, through
 * the map's own hover and release (GalaxyMapPanel.mouseReleased ->
 * clickingOnSprite), so it does exactly what the mouse does. Built into a
 * map's Tab state: the main map's examine graph, the Fleets and Systems
 * screens' panels.
 */
public final class MapChrome {
    private MapChrome() {
    }

    /**
     * The map's control sprites the handler draws now, as one stop (the
     * toolbar along the map's left edge), in four regions the player jumps
     * between with Alt+Up/Down: the map display, settings and help, status
     * notices, research and treasury (owner, 2026-11-30). Within a region, in
     * the order they stand on screen.
     */
    public static void controls(GraphBuilder b, final GalaxyMapPanel map, Object prefix) {
        if (map == null || !map.isShowing()) {
            return;
        }
        IMapHandler handler = map.parent();
        List<Sprite> sprites = new ArrayList<Sprite>();
        List<Sprite> base = Reflect.getStatic(GalaxyMapPanel.class, "baseControls");
        if (base != null) {
            sprites.addAll(base);
        }
        sprites.addAll(handler.controlSprites());
        // The on-demand advisor's round OK button (IAdvisor.EXIT_BOX), put
        // among the map's next-turn controls while the advisor shows.
        Object advisorOk = rotp.ui.game.IAdvisor.EXIT_BOX;
        if (advisorOk instanceof Sprite && rotp.ui.game.IAdvisor.ADVISOR.isShowing()
                && handler.nextTurnSprites().contains(advisorOk)) {
            sprites.add((Sprite) advisorOk);
        }
        // In the order they stand on screen: top to bottom, then left to right.
        sprites.sort((a, c) -> {
            Rectangle ra = box(a);
            Rectangle rc = box(c);
            if (ra == null || rc == null) {
                return ra == null ? (rc == null ? 0 : 1) : -1;
            }
            return ra.y != rc.y ? Integer.compare(ra.y, rc.y) : Integer.compare(ra.x, rc.x);
        });
        boolean begun = false;
        for (String region : REGIONS) {
            boolean opened = false;
            for (final Sprite s : sprites) {
                if (!region.equals(region(s)) || !handler.shouldDrawSprite(s) || !shown(map, s)) {
                    continue;
                }
                NodeVtable vt = node(map, s);
                if (vt == null) {
                    continue;
                }
                if (!begun) {
                    b.beginStop(CompositeKey.of(prefix, "map-controls"));
                    b.pushContext(Loc.get("ui", "map.controls"));
                    begun = true;
                }
                if (!opened) {
                    b.pushContext(CompositeKey.of(prefix, "map-controls", region),
                            () -> Loc.get("ui", "map.controls." + region));
                    opened = true;
                }
                // Keyed by the sprite itself (the game keeps one per control), so an
                // icon appearing or going leaves the others' focus memory intact.
                b.addItem(ControlId.structural(CompositeKey.of(prefix, "map-control",
                        s.getClass().getSimpleName(), System.identityHashCode(s))), vt);
            }
            if (opened) {
                b.popContext();
            }
        }
        if (begun) {
            b.popContext();
        }
    }

    // The toolbar's regions, in reading order (ui.json "map.controls.<region>").
    private static final String[] REGIONS = {"display", "settings", "status", "research"};

    private static String region(Sprite s) {
        if (s instanceof RulesWidgetSprite || s instanceof SettingsWidgetSprite || s instanceof HelpSprite) {
            return "settings";
        }
        if (s instanceof TechStatusSprite || s instanceof TreasurySprite) {
            return "research";
        }
        if (s instanceof YearDisplaySprite) {
            return "bar"; // in the button bar's stop, beside Next Turn (owner ruling 2026-12-01)
        }
        if (s instanceof CleanWidgetSprite || s instanceof AFewMoreTurnsSprite
                || s instanceof rotp.ui.sprites.SpyReportSprite
                || s == rotp.ui.game.IAdvisor.EXIT_BOX) {
            return "status";
        }
        return "display"; // zoom and the display toggles (range, grid, flight paths, ships, names)
    }

    // Sprites the game draws but only in some states.
    private static boolean shown(GalaxyMapPanel map, Sprite s) {
        if (s instanceof rotp.ui.sprites.SpyReportSprite) {
            return map.parent().showSpyReportIcon(); // SpyReportSprite.draw
        }
        if (s instanceof TechStatusSprite || s instanceof TreasurySprite) {
            return map.parent().showTreasuryResearchBar(); // their draw: not on the Fleets and Systems maps
        }
        if (s instanceof RulesWidgetSprite) {
            return GameSession.instance().options().isGameOptionsAllowed()
                    && GameSession.instance().hotSeatState() == null; // RulesWidgetSprite.draw
        }
        if (s instanceof AFewMoreTurnsSprite) {
            return GameSession.instance().aFewMoreTurns();
        }
        if (s instanceof YearDisplaySprite) {
            MainUI main = GameMap.mainUI();
            return main != null && main.showYear() && GameSession.currentAlert() == null;
        }
        if (s instanceof rotp.ui.sprites.AlertDismissSprite) {
            return false; // the alert box, read with the alerts (Alerts)
        }
        return true;
    }

    private static Rectangle box(Sprite s) {
        AdviceBox box = s.getBox();
        return box == null || box.width <= 0 ? null : new Rectangle(box);
    }

    private static NodeVtable node(final GalaxyMapPanel map, final Sprite s) {
        final AdviceBox adv = s.getBox();
        final IParam<?> param = adv == null ? null : adv.getParam();
        Supplier<String> label = label(s, param);
        if (label == null) {
            ModLog.info("map control sprite " + s.getClass().getName() + " has no name; not offered");
            return null;
        }
        NodeVtable vt = GameControls.button(label, null, null);
        if (param != null) {
            vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
            vt.announcements.add(new NodeAnnouncement(() -> value(param), true, AnnouncementKinds.VALUE));
        }
        final List<String> hints = hints(map, s, param);
        if (!hints.isEmpty()) {
            vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
            vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", hints), Hints.KIND));
        }
        // The usage hints only: the control's help (its AdviceBox help key, the
        // setting's guide) is drawn on the map only by the On-demand Advisor,
        // which AdvisorWatch speaks while it is on; the map draws no Guide popup.
        vt.details = () -> new ArrayList<String>(hints);
        vt.hotspot = new Hotspot(map, () -> box(s));
        vt.onFocus = () -> {
            Rectangle r = box(s);
            if (r != null) {
                Mouse.hover(map, Mouse.center(r));
            }
        };
        vt.onClick = (button, mods) -> click(map, s, label, param, button, mods);
        vt.onActivate = () -> click(map, s, label, param, 1, 0);
        return vt;
    }

    private static void click(GalaxyMapPanel map, Sprite s, Supplier<String> label, IParam<?> param, int button,
            int mods) {
        Rectangle r = box(s);
        if (r == null) {
            ModLog.error("map control " + s.getClass().getSimpleName() + " is not drawn; cannot click it", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        if (GameSession.performingTurn()) {
            Speech.say(Loc.get("ui", "turn.busy"));
            return;
        }
        if (s == rotp.ui.game.IAdvisor.EXIT_BOX) {
            // Drawn on the advisor's layer, which the map's own hit test does not
            // reach reliably: its click handler directly, as the map would call it.
            s.click(map, 1, button == 3, true, button == 2, null);
            return;
        }
        Point p = Mouse.center(r);
        String before = param == null ? null : value(param);
        GameControls.withModifiers(mods, () -> Mouse.click(map, p, button, mods));
        if (before != null && before.equals(value(param))) {
            // Unchanged (Delete on the default, Backslash on a map whose right
            // button drag-selects): the live watch speaks only changes, so say
            // the value that still holds rather than nothing.
            Speech.say(before);
        }
        // What changed, where the control itself shows it (the screens it opens speak for themselves).
        // (A display setting's new value is read by the live watch: its value part.)
        if (param == null && (s instanceof ZoomInWidgetSprite || s instanceof ZoomOutWidgetSprite
                || s instanceof YearDisplaySprite || s instanceof CleanWidgetSprite)) {
            Speech.say(label.get());
        }
    }

    // A display setting's value as its sprite writes it on hover (the
    // list's "_EXT" text: "Every moving things"), else the setting's value.
    private static String value(IParam<?> param) {
        if (param instanceof rotp.ui.util.ParamList) {
            String ext = ((rotp.ui.util.ParamList) param).getLangLabel("_EXT");
            if (ext != null && !ext.isEmpty() && !ext.endsWith("_EXT")) {
                return ext;
            }
        }
        return ParamNodes.value(param, true);
    }

    // The control's name: what the sprite shows (its hover text), else the
    // first line of its help text.
    private static Supplier<String> label(final Sprite s, final IParam<?> param) {
        if (param != null) {
            return () -> ParamNodes.label(param, true);
        }
        if (s instanceof RulesWidgetSprite) {
            return () -> GameText.t("SETTINGS_MOD_RULES_OPTIONS_BUTTON");
        }
        if (s instanceof SettingsWidgetSprite) {
            return () -> GameText.t("SETTINGS_MOD_SETTINGS_OPTIONS_BUTTON");
        }
        if (s instanceof TechStatusSprite) {
            return () -> {
                Integer cat = Reflect.get(s, "category");
                return Glances.researchField(GameSession.instance().galaxy().player().tech().category(cat == null ? 0 : cat));
            };
        }
        if (s instanceof TreasurySprite) {
            return Glances::treasury;
        }
        if (s instanceof YearDisplaySprite) {
            // As YearDisplaySprite.draw writes it: the year or turn, with the
            // hot seat's load time and the next council when the game adds them.
            return () -> {
                MainUI main = GameMap.mainUI();
                return main == null ? null : main.longYearOrTurn(GameSession.instance().isHotSeat()).trim();
            };
        }
        if (s instanceof CleanWidgetSprite) {
            return () -> {
                Reflect.call(s, "checkForEcoClean");
                Boolean clean = Reflect.get(s, "clean");
                Integer dirty = Reflect.get(s, "dirtyCount");
                if (clean == null || clean) {
                    return GameText.t("MOD_MAIN_COLONIES_ARE_CLEAN");
                }
                return dirty != null && dirty == 1 ? GameText.t("MOD_MAIN_COLONIES_ARE_DIRTY_ALL_1")
                        : GameText.t("MOD_MAIN_COLONIES_ARE_DIRTY_ALL", String.valueOf(dirty));
            };
        }
        if (s instanceof HelpSprite) {
            // Named by what its click does (HelpSprite.click): with the game's
            // "help shows the advisor" setting on, it toggles the advisor.
            return () -> Loc.get("ui", rotp.ui.game.AdvisorPanel.helpShowAdvisor.get() ? "map.help_sprite.advisor"
                    : "map.help_sprite");
        }
        if (s == rotp.ui.game.IAdvisor.EXIT_BOX) {
            return () -> GameText.t("ON_DEMAND_ADVISOR_BUTTON_OK");
        }
        final AdviceBox adv = s.getBox();
        final String key = adv == null ? null : adv.getAdviceHelpKey();
        if (key == null || key.isEmpty()) {
            return null;
        }
        return () -> {
            List<String> lines = HtmlLines.lines(GameText.t(key));
            return lines.isEmpty() ? key : lines.get(0);
        };
    }

    // What the sprite's other buttons do (its click handler; the help texts say so).
    private static List<String> hints(GalaxyMapPanel map, Sprite s, IParam<?> param) {
        Hints h = Hints.of();
        // A map that drag-selects with the right button (the Fleets screen's:
        // IMapHandler.allowsDragSelect) takes every right press as the start of
        // a box, and its release ends there (GalaxyMapPanel.mouseReleased): a
        // right click never reaches a sprite on it, so Backslash offers nothing there.
        boolean rightClicks = !map.parent().allowsDragSelect();
        if (param != null) {
            // The setting's own mouse toggle (ParamList.toggle): right click back, middle click its default.
            if (rightClicks) {
                h.add("hint.backslash", Loc.get("ui", "hint.act.previous"));
            }
            h.add("hint.delete", Loc.get("ui", "hint.act.default"));
        } else if (rightClicks && s instanceof HelpSprite) {
            h.add("hint.backslash", Loc.get("ui", "map.help_sprite.hotkeys"));
        } else if (rightClicks && s instanceof CleanWidgetSprite) {
            h.add("hint.backslash", Loc.get("ui", "map.clean.locked"));
        }
        return h.lines();
    }

    /**
     * What stays live under a map overlay that takes the map's own clicks
     * (the spy report, the warnings: IMapOverlay.consumesClicks): the main
     * button bar and the side panel of the selection, Swing panels above the
     * map. Not while the turn runs (their handlers ignore clicks then).
     */
    public static void under(GraphBuilder b) {
        MainUI main = GameMap.mainUI();
        GalaxyMap map = GalaxyMap.current();
        if (main == null || map == null || GameSession.performingTurn()) {
            return;
        }
        // In the galactic map's order (owner, 2026-11-30): the navigation bar,
        // then the side panel, where the game still shows it (the spy report hides it).
        buttons(b, main);
        java.awt.Component side = Reflect.get(main, "displayPanel");
        if (side != null && side.isShowing()) {
            Examine.panel(b, map);
        }
    }

    /**
     * What stays live beside an overlay that leaves the map its clicks (the
     * map advice): in the galactic map's order, the navigation bar, the
     * map's control sprites, the side panel and the alerts. The map's own
     * objects are the map cursor's, after the overlay.
     */
    public static void beside(GraphBuilder b) {
        MainUI main = GameMap.mainUI();
        GalaxyMap map = GalaxyMap.current();
        if (main == null || map == null || GameSession.performingTurn()) {
            return;
        }
        buttons(b, main);
        controls(b, main.map(), "main");
        java.awt.Component side = Reflect.get(main, "displayPanel");
        if (side != null && side.isShowing()) {
            Examine.panel(b, map);
        }
        map.alerts.build(b);
    }

    /** The main map's button bar (MainButtonPanel), as one stop. */
    public static void buttons(GraphBuilder b, final MainUI main) {
        final java.awt.Component panel = main == null ? null : Reflect.get(main, "buttonPanel");
        if (panel == null || !panel.isShowing()) {
            return;
        }
        final String[] keys = Reflect.get(panel, "buttons");
        final AdviceBox[] boxes = Reflect.get(panel, "buttonBox");
        if (keys == null || boxes == null) {
            ModLog.error("the main button bar has no buttons to offer", null);
            return;
        }
        b.beginStop("main-buttons");
        b.pushContext(Loc.get("ui", "map.buttons"));
        for (int i = 0; i < Math.min(keys.length, boxes.length); i++) {
            final String key = keys[i];
            final AdviceBox box = boxes[i];
            b.addItem(ControlId.structural(CompositeKey.of("main-button", i)),
                    barButton(panel, () -> GameText.t(key), box, key + "_HELP"));
        }
        // The turn or year the map draws just above Next Turn (YearDisplaySprite;
        // its click switches between year and turn), here beside it.
        GalaxyMapPanel map = main.map();
        if (map != null && map.isShowing()) {
            for (Sprite s : main.controlSprites()) {
                if (s instanceof YearDisplaySprite && main.shouldDrawSprite(s) && shown(map, s)) {
                    NodeVtable vt = node(map, s);
                    if (vt != null) {
                        b.addItem(ControlId.structural("main-button:year"), vt);
                    }
                }
            }
        }
        // The mod's Event log button, drawn nowhere, just before Next Turn (owner, 2026-12-02).
        if (EventListScreen.live != null) {
            NodeVtable log = GameControls.button(EventListScreen::buttonLabel, null, null);
            log.onActivate = () -> EventListScreen.live.toggle();
            b.addItem(ControlId.structural("main-button:event-log"), log);
        }
        final AdviceBox next = Reflect.get(panel, "nextTurnBox");
        if (next != null) {
            b.addItem(ControlId.structural("main-button:next"),
                    barButton(panel, MapChrome::nextTurnLabel, next, "MAIN_NAVIGATION_NEXT_TURN_HELP"));
        }
        b.popContext();
    }

    private static NodeVtable barButton(final java.awt.Component panel, Supplier<String> label, final AdviceBox box,
            final String helpKey) {
        NodeVtable vt = GameControls.button(label, () -> !GameSession.performingTurn(), null);
        // "unavailable" is said on landing during a turn, but not as the turn
        // starts: Next Turn's press greys the bar, and "Turn processing" says so.
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        for (NodeAnnouncement a : vt.announcements) {
            parts.add(AnnouncementKinds.ENABLED.equals(a.kind) ? new NodeAnnouncement(a.text, false, a.kind) : a);
        }
        vt.announcements = parts;
        // No details: the button's help (helpKey) is drawn only by the On-demand Advisor
        // (AdviceBox MINOR_HELP), which AdvisorWatch speaks while it is on.
        vt.hotspot = new Hotspot(panel, () -> box.width <= 0 ? null : new Rectangle(box));
        vt.onFocus = () -> {
            if (box.width > 0) {
                Mouse.hover(panel, Mouse.center(box));
            }
        };
        vt.onActivate = () -> {
            if (GameSession.performingTurn()) {
                Speech.say(Loc.get("ui", "turn.busy"));
                return;
            }
            if (box.width <= 0) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            Mouse.click(panel, Mouse.center(box), 1, 0);
        };
        return vt;
    }

    // The Next Turn button's label as MainButtonPanel.drawNextTurn paints it.
    private static String nextTurnLabel() {
        IGameOptions opts = GameSession.instance().options();
        if (GameSession.instance().hotSeatState() != null) {
            return GameText.t("HOTSEAT_FINISH");
        }
        if (opts.ironmanLocked()) {
            return GameText.t("MAIN_NAVIGATION_LOCKED", String.valueOf(opts.selectedIronmanLoadDelay()));
        }
        if (opts.autoRunAILocked()) {
            return GameText.t("MAIN_NAVIGATION_AUTO_RUN_AI", String.valueOf(opts.selectedIronmanLoadDelay()));
        }
        if (GameSession.autoRunning() && GameSession.performingTurn()) {
            return GameText.t("MAIN_NAVIGATION_AUTO_RUN_PAUSE");
        }
        String key;
        if (rotp.model.game.IDebugOptions.debugAutoRun()) {
            key = "MAIN_NAVIGATION_AUTO_RUN";
        } else if (opts.displayYear()) {
            key = "MAIN_NAVIGATION_NEXT_YEAR";
        } else {
            key = "MAIN_NAVIGATION_NEXT_TURN";
        }
        return opts.selectedIronmanLoad() ? GameText.t(key + "_LOCKED", String.valueOf(opts.selectedIronmanLoadDelay()))
                : GameText.t(key);
    }
}
