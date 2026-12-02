package rotpa.module.map;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.colony.Colony;
import rotp.model.colony.ColonyDefense;
import rotp.model.colony.ColonyShipyard;
import rotp.model.empires.Empire;
import rotp.model.empires.SystemInfo;
import rotp.model.galaxy.IMappedObject;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.RotPUI;
import rotp.ui.main.FleetPanel;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.main.MainUI;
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
 * The selection examined (Tab on the map): its side panel as a graph, one
 * stop per pane, and its action list, then the map alerts. Every control
 * reads the model when spoken and acts through the same model calls the
 * game's panel makes (map-inventory section 2), with the side effects the
 * panel repeats (planetary research totals after a spending change, the
 * governor after a build change). Orders and edits are refused while a turn
 * is being processed, and only actions valid right now are listed.
 */
final class Examine {
    private Examine() {
    }

    /** The side panel of the selection (its card and action list). */
    static void panel(GraphBuilder b, GalaxyMap map) {
        MainUI main = GameMap.mainUI();
        rotp.model.Sprite clicked = main == null ? null : main.clickedSprite();
        IMappedObject o = GalaxyMap.selectionObject();
        if (clicked instanceof rotp.ui.sprites.SystemTransportSprite) {
            Orders.transportCard(b, map, (rotp.ui.sprites.SystemTransportSprite) clicked);
        } else if (clicked instanceof rotp.ui.sprites.ShipRelocationSprite) {
            Orders.rallyCard(b, map, (rotp.ui.sprites.ShipRelocationSprite) clicked);
        } else if (o instanceof StarSystem) {
            system(b, map, (StarSystem) o);
        } else if (o instanceof SpaceMonster) {
            monster(b, (SpaceMonster) o);
        } else if (o instanceof ShipFleet) {
            fleet(b, map, (ShipFleet) o);
        } else if (o instanceof Transport) {
            transport(b, (Transport) o);
        }
    }

    /**
     * Which card the side panel shows: the card kind, its selection and the
     * state that changes the card's layout (war view; a fleet in orbit,
     * deployed or under way). A change while examining lands on the new
     * card's first item (owner ruling 2026-11-29).
     */
    static String cardKey() {
        MainUI main = GameMap.mainUI();
        rotp.model.Sprite clicked = main == null ? null : main.clickedSprite();
        IMappedObject o = GalaxyMap.selectionObject();
        String sel = o == null ? "none" : o.getClass().getSimpleName() + "@" + System.identityHashCode(o);
        if (clicked instanceof rotp.ui.sprites.SystemTransportSprite
                || clicked instanceof rotp.ui.sprites.ShipRelocationSprite) {
            return "order:" + clicked.getClass().getSimpleName() + ":" + sel;
        }
        if (o instanceof StarSystem) {
            Empire pl = GameMap.player();
            StarSystem sys = (StarSystem) o;
            boolean war = GalaxyMapPanel.isWarView() && pl.sv.isScouted(sys.id) && pl.sv.isColonized(sys.id);
            return sel + (war ? ":war" : "");
        }
        if (o instanceof ShipFleet) {
            ShipFleet fl = (ShipFleet) o;
            return sel + (fl.launched() ? ":flight" : fl.isDeployed() ? ":deployed" : ":orbit");
        }
        return sel;
    }

    /** The selection is an order card (a colony's transports or rally point being set). */
    static boolean orderSprite() {
        MainUI main = GameMap.mainUI();
        rotp.model.Sprite s = main == null ? null : main.clickedSprite();
        return s instanceof rotp.ui.sprites.SystemTransportSprite || s instanceof rotp.ui.sprites.ShipRelocationSprite;
    }

    /** Escape on an order card: the game's cancel, back to the colony. */
    static boolean cancelOrder() {
        return Orders.cancelOrder();
    }

    // ---- building blocks ----

    private static ControlId id(Object... parts) {
        return ControlId.structural(CompositeKey.of(parts));
    }

    private static NodeVtable text(GraphBuilder b, ControlId id, Supplier<String> line) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(new NodeAnnouncement(line, true, AnnouncementKinds.LABEL));
        b.addItem(id, vt);
        return vt;
    }

    private static void action(GraphBuilder b, Object key, String label, final Runnable run) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> label, AnnouncementKinds.LABEL));
        vt.onActivate = () -> {
            if (GameSession.performingTurn()) {
                Speech.say(Loc.get("ui", "turn.busy"));
                return;
            }
            run.run();
        };
        if (key instanceof String && ((String) key).startsWith("flag.")) {
            vt.hotspot = flagSpot();
        }
        b.addItem(id("action", key), vt);
    }

    // The flag the side panel draws (own colony: its founded pane; others: their detail pane).
    private static rotpa.module.game.Hotspot flagSpot() {
        return SidePanes.spot(() -> {
            java.awt.Component c = SidePanes.find("EmpireColonyFoundedPane");
            return c != null ? c : SidePanes.find("DetailBasePane", x -> true);
        }, "flagBox");
    }

    static boolean turnRunning() {
        return GameSession.performingTurn();
    }

    private static void refuseInTurn() {
        Speech.say(Loc.get("ui", "turn.busy"));
    }

    // ---- systems ----

    private static void system(GraphBuilder b, GalaxyMap map, final StarSystem sys) {
        final Empire pl = GameMap.player();
        final int id = sys.id;
        boolean own = pl.sv.empId(id) == pl.id && sys.colony() != null && sys.colony().empire() == pl;
        // War view: a colonized system's card is the game's WarViewPanel (SpriteDisplayPanel.selectBestPanel).
        boolean war = GalaxyMapPanel.isWarView() && pl.sv.isScouted(id) && pl.sv.isColonized(id);
        b.beginStop("info");
        b.pushContext(CompositeKey.of("system", id), () -> Glance.systemName(sys));
        text(b, id("sys", "line"), () -> Glance.panelLine(sys, false, !war)).hotspot = SidePanes.spot(
                () -> SidePanes.find("SystemGraphicPane"), "starCircle", "planetCircle");
        if (war) {
            warView(b, sys);
        } else if (own) {
            colonyInfo(b, sys);
        } else {
            otherSystemInfo(b, sys);
        }
        b.popContext();
        if (own && !war) {
            spending(b, sys);
            shipyard(b, sys);
        }
        b.beginStop("actions");
        b.pushContext(Loc.get("ui", "panel.actions"));
        if (!turnRunning()) {
            if (own) {
                Orders.colonyOrders(b, map, sys);
            }
            systemActions(b, sys, own);
        }
        b.popContext();
    }

    // ---- war view (WarViewPanel) ----

    // The incoming-fleets pane (its title and one row per arrival year and side, as
    // IncomingFleetsPane.buildLists and paintComponent make them: the player's in
    // green, others' in red), then its Exit War View button.
    private static void warView(GraphBuilder b, final StarSystem sys) {
        // The pane (its title; the rows below; its clicks only scroll, and the game resets the scroll as it paints).
        text(b, id("war", "title"), () -> GameText.t("WAR_VIEW_TITLE")).hotspot =
                SidePanes.whole(() -> SidePanes.find("IncomingFleetsPane"));
        List<String> rows = warRows(sys);
        for (int i = 0; i < rows.size(); i++) {
            final int k = i;
            text(b, id("war", "row", i), () -> {
                List<String> now = warRows(sys);
                return k < now.size() ? now.get(k) : "";
            }).hotspot = SidePanes.whole(() -> SidePanes.find("IncomingFleetsPane"));
        }
        NodeVtable exit = rotpa.module.game.GameControls.button(() -> GameText.t("WAR_VIEW_EXIT"), null, null);
        exit.onActivate = () -> {
            SidePanes.click(() -> SidePanes.find("ExitWarViewButton"), "exitBox", 1, 0);
            Speech.say(Loc.get("ui", "action.war_view.now_off"));
        };
        exit.hotspot = SidePanes.spot(() -> SidePanes.find("ExitWarViewButton"), "exitBox");
        b.addItem(id("war", "exit"), exit);
    }

    static List<String> warRows(StarSystem sys) {
        Empire pl = GameMap.player();
        java.util.TreeMap<Integer, Map<Boolean, Map<String, Integer>>> years =
                new java.util.TreeMap<Integer, Map<Boolean, Map<String, Integer>>>();
        java.util.function.BiConsumer<Integer, rotp.model.galaxy.Ship> add = (turn, sh) -> {
            boolean mine = sh.empire() == pl;
            Map<String, Integer> m = years.computeIfAbsent(turn, t -> new java.util.HashMap<Boolean, Map<String, Integer>>())
                    .computeIfAbsent(mine, t -> new java.util.HashMap<String, Integer>() /* the pane's own HashMap order */);
            if (sh instanceof Transport) {
                m.merge(GameText.t("WAR_VIEW_TRANSPORT"), ((Transport) sh).size(), Integer::sum);
            } else {
                ShipFleet fl = (ShipFleet) sh;
                for (int d = 0; d < rotp.model.ships.ShipDesignLab.MAX_DESIGNS; d++) {
                    if (fl.num(d) > 0 && !fl.design(d).allowsCloaking()) {
                        m.merge(fl.design(d).name(), fl.num(d), Integer::sum);
                    }
                }
            }
        };
        years.put(0, new java.util.HashMap<Boolean, Map<String, Integer>>());
        for (ShipFleet fl : pl.visibleOrbitingFleet(sys)) {
            add.accept(0, fl);
        }
        for (rotp.model.galaxy.Ship sh : pl.incomingKnownETAFleets(sys.id)) {
            add.accept(sh.travelTurnsRemainingAdjusted(), sh);
        }
        for (StarSystem s : pl.allColonizedSystems()) {
            if (s != null && s.transportAmt() > 0 && s.transportDestId == sys.id) {
                int turn = (int) Math.ceil(s.colony().transport().travelTimeAdjusted(sys));
                years.computeIfAbsent(turn, t -> new java.util.HashMap<Boolean, Map<String, Integer>>())
                        .computeIfAbsent(true, t -> new java.util.HashMap<String, Integer>() /* the pane's own HashMap order */)
                        .merge(GameText.t("WAR_VIEW_TRANSPORT"), s.transportAmt(), Integer::sum);
            }
        }
        List<String> out = new ArrayList<String>();
        for (Map.Entry<Integer, Map<Boolean, Map<String, Integer>>> y : years.entrySet()) {
            for (boolean mine : new boolean[] {true, false}) {
                Map<String, Integer> m = y.getValue().get(mine);
                if (m == null || m.isEmpty()) {
                    continue;
                }
                List<String> ships = new ArrayList<String>();
                for (Map.Entry<String, Integer> e : m.entrySet()) {
                    ships.add(e.getValue() + " " + e.getKey());
                }
                out.add(Loc.get("ui", mine ? "war.row.own" : "war.row.other", "years", y.getKey(),
                        "ships", String.join(", ", ships)));
            }
        }
        return out;
    }

    /** The colony's side panel without its actions (a prompt that leaves the panel editable). */
    static void colonyPanel(GraphBuilder b, GalaxyMap map, final StarSystem sys) {
        b.beginStop("info");
        b.pushContext(CompositeKey.of("system", sys.id), () -> Glance.systemName(sys));
        text(b, id("sys", "line"), () -> Glance.panelLine(sys, false)).hotspot = SidePanes.spot(
                () -> SidePanes.find("SystemGraphicPane"), "starCircle", "planetCircle");
        colonyInfo(b, sys);
        b.popContext();
        spending(b, sys);
        shipyard(b, sys);
    }

    // A cell of the alien colony grid (AlienSystemPanel.DetailPane.paintComponent:
    // rows end at topH-s37+ and topH-s12 with topH = s90; columns split at w/2).
    private static rotpa.module.game.Hotspot alienCell(final int col, final int row) {
        return SidePanes.area(() -> SidePanes.find("DetailBasePane", x -> true), c -> {
            int top = SidePanes.scaled(c, 40) + row * SidePanes.scaled(c, 25);
            int h = SidePanes.scaled(c, 25);
            int w = c.getWidth() / 2;
            return new java.awt.Rectangle(col * w, top, w, h);
        });
    }

    private static void otherSystemInfo(GraphBuilder b, final StarSystem sys) {
        final Empire pl = GameMap.player();
        final SystemInfo sv = pl.sv;
        final int id = sys.id;
        if (sv.isColonized(id)) {
            // AlienSystemPanel: the spied figures, or the game's "unknown data".
            // AlienSystemPanel.DetailPane draws them as a 2x2 grid under its title band.
            text(b, id("sys", "pop"), () -> value("MAIN_COLONY_POPULATION",
                    sv.isSpied(id) ? String.valueOf(sv.population(id)) : GameText.t("RACES_UNKNOWN_DATA")))
                    .hotspot = alienCell(0, 0);
            text(b, id("sys", "fact"), () -> value("MAIN_COLONY_FACTORIES",
                    sv.isSpied(id) ? String.valueOf(sv.factories(id)) : GameText.t("RACES_UNKNOWN_DATA")))
                    .hotspot = alienCell(1, 0);
            text(b, id("sys", "shield"), () -> value("MAIN_COLONY_SHIELD",
                    sv.isSpied(id) ? String.valueOf(sv.shieldLevel(id)) : GameText.t("RACES_UNKNOWN_DATA")))
                    .hotspot = alienCell(0, 1);
            text(b, id("sys", "bases"), () -> value("MAIN_COLONY_BASES",
                    sv.isSpied(id) ? String.valueOf(sv.bases(id)) : GameText.t("RACES_UNKNOWN_DATA")))
                    .hotspot = alienCell(1, 1);
            if (sv.isSpied(id) && sv.spyReportAge(id) > 0) {
                text(b, id("sys", "age"), () -> Loc.plural("ui", "panel.report_age", sv.spyReportAge(id)));
            }
        }
        if (!sv.isScouted(id) && sys.inNebula()) {
            text(b, id("sys", "nebula"), () -> GameText.t("MAIN_NEBULA_DESC"));
        }
        // The grey description the panel draws at its foot: the planet's (an explored or
        // spied-on planet: ExploredSystemPanel, AlienSystemPanel), else the star's
        // (UnexploredSystemPanel, UnexploredAlienSystemPanel).
        text(b, id("sys", "desc"), () -> {
            String key;
            if (sv.isColonized(id)) {
                key = sv.isScouted(id) ? sv.planetType(id).description(pl) : sys.starType().description();
            } else if (sv.isScouted(id)) {
                key = sys.planet().type().description(pl);
            } else {
                key = sys.starType().description();
            }
            return rotpa.module.game.GameControls.clean(GameText.t(key));
        }).hotspot = SidePanes.band(() -> SidePanes.find("DetailBasePane", x -> true), 0.8, 1.0);
        // SystemRangePane: the distance from the nearest colony and the range it is in.
        text(b, id("sys", "range"), () -> rangeLine(sys)).hotspot =
                SidePanes.whole(() -> SidePanes.find("SystemRangePane"));
    }

    static String rangeLine(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        // SystemRangePane: the label (an ally's colony, else the distance), then the range word, both drawn.
        boolean allied = sys.empire() != null && pl.alliedWith(sys.empire().id);
        float dist = (float) Math.ceil(pl.sv.distance(id) * 10) / 10;
        String range;
        if (pl.sv.inShipRange(id)) {
            range = GameText.t("MAIN_IN_RANGE_DESC");
        } else if (pl.sv.inScoutRange(id)) {
            range = GameText.t("MAIN_SCOUT_RANGE_DESC");
        } else {
            range = GameText.t("MAIN_OUT_OF_RANGE_DESC");
        }
        String label = allied ? GameText.t("MAIN_ALLIED_COLONY")
                : GameText.t("MAIN_SYSTEM_RANGE", new java.text.DecimalFormat("0.0").format(dist));
        return Loc.get("ui", "panel.range", "distance", label, "range", range);
    }

    private static String value(String labelKey, String value) {
        return Loc.get("ui", "panel.value", "label", GameText.t(labelKey), "value", value);
    }

    // The info pane shows "/max" only while the value is short of it.
    private static String valueOf(String labelKey, Object value, Object max) {
        if (String.valueOf(value).equals(String.valueOf(max))) {
            return value(labelKey, String.valueOf(value));
        }
        return Loc.get("ui", "panel.value_of", "label", GameText.t(labelKey), "value", value, "max", max);
    }

    // An info pane (Population, Factories, Shield, Bases, Production) as a
    // group named by its title: its value, then its "Urgent" check box, the
    // title's click (EmpireDataPane.urgeToggle) that urges the governor on
    // that value (the game turns an urged title magenta). Owner, 2026-11-30.
    private static void urgeable(GraphBuilder b, ControlId cid, String pane, String titleKey, Supplier<String> line,
            final java.util.function.Predicate<Colony> urged, final StarSystem sys) {
        b.pushContext(CompositeKey.of("pane", pane), () -> GameText.colonyPaneTitle(GameText.t(titleKey)));
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        // The group says the title; the line is its value ("50, maximum 100").
        vt.announcements = Arrays.asList(new NodeAnnouncement(line, true, AnnouncementKinds.LABEL));
        vt.hotspot = SidePanes.whole(() -> SidePanes.find(pane));
        // The pane's title, as the mouse on it: the on-demand advisor shows the pane's help.
        vt.onFocus = () -> SidePanes.hover(() -> SidePanes.find(pane), "titleBox");
        b.addItem(cid, vt);
        urgent(b, cid, pane, urged, sys);
        b.popContext();
    }

    // An info pane's value as the game draws it ("50/100", EmpireDataPane):
    // the value alone when it is at the most, else with the most in words,
    // from the pane's help ("Current and maximum planet population"; for the
    // bases, "the maximum desired").
    private static String amount(int value, int max, String key) {
        return value == max ? String.valueOf(value) : Loc.get("ui", key, "value", value, "max", max);
    }

    // EmpireFactoriesPane: the most allowed now, "+" while the planet can still grow.
    private static String factories(Colony c) {
        int now = (int) c.industry().factories();
        int max = c.industry().maxBuildableFactories();
        if (now == max) {
            return String.valueOf(now);
        }
        String most = c.planet().currentSize() < c.planet().maxSize() ? GameText.t("MAIN_COLONY_VALUE+",
                String.valueOf(max)) : String.valueOf(max);
        return Loc.get("ui", "panel.amount.max", "value", now, "max", most);
    }

    // The pane's "Urgent" check box: its title's click. Listed while the colony
    // is governed: only then does the game show the urge (the title's colour),
    // and only the governor acts on it.
    private static void urgent(GraphBuilder b, ControlId of, final String pane,
            final java.util.function.Predicate<Colony> urged, final StarSystem sys) {
        if (sys.colony() == null || !sys.colony().isGovernor()) {
            return;
        }
        NodeVtable vt = rotpa.module.game.GameControls.check(() -> Loc.get("ui", "panel.urgent"), () -> {
            Colony c = sys.colony();
            return c != null && urged.test(c);
        });
        vt.onActivate = () -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            SidePanes.click(() -> SidePanes.find(pane), "titleBox", 1, 0);
        };
        vt.hotspot = SidePanes.spot(() -> SidePanes.find(pane), "titleBox");
        vt.onFocus = () -> SidePanes.hover(() -> SidePanes.find(pane), "titleBox");
        b.addItem(ControlId.structural(CompositeKey.of(of, "urgent")), vt);
    }

    private static void colonyInfo(GraphBuilder b, final StarSystem sys) {
        urgeable(b, id("col", "pop"), "EmpirePopPane", "MAIN_COLONY_POPULATION", () -> {
            Colony c = sys.colony();
            return c == null ? "" : amount(c.displayPopulation(), (int) c.maxSize(), "panel.amount.max");
        }, Colony::govUrgePop, sys);
        urgeable(b, id("col", "fact"), "EmpireFactoriesPane", "MAIN_COLONY_FACTORIES", () -> {
            Colony c = sys.colony();
            return c == null ? "" : factories(c);
        }, Colony::govUrgeFactories, sys);
        urgeable(b, id("col", "shield"), "EmpireShieldPane", "MAIN_COLONY_SHIELD", () -> {
            Colony c = sys.colony();
            if (c == null) {
                return "";
            }
            if (sys.inNebula()) {
                return GameText.t("MAIN_COLONY_NO_SHIELD");
            }
            return amount(c.defense().shieldLevel(), (int) c.defense().maxShieldLevel(), "panel.amount.max");
        }, Colony::govUrgeShield, sys);
        // Bases: the number the colony builds up to; the game's B / Shift+B and the pane's arrows set it.
        b.pushContext(CompositeKey.of("pane", "EmpireBasesPane"), () -> GameText.t("MAIN_COLONY_BASES"));
        NodeVtable bases = new NodeVtable();
        bases.controlType = ControlTypes.SLIDER;
        Supplier<String> basesText = () -> {
            Colony c = sys.colony();
            return c == null ? "" : amount(c.defense().activeBases(),
                    Math.max(c.defense().activeBases(), c.defense().maxBases()), "panel.amount.desired");
        };
        List<String> basesHints = rotpa.module.game.Hints.of()
                .add("hint.backslash", Loc.get("ui", "hint.act.bases_now")).lines();
        bases.announcements = Arrays.asList(
                new NodeAnnouncement(() -> GameText.t("MAIN_COLONY_BASES"), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(basesText, true, AnnouncementKinds.VALUE),
                NodeAnnouncement.kinded(() -> String.join(". ", basesHints), rotpa.module.game.Hints.KIND));
        bases.details = () -> basesHints;
        bases.stateText = basesText;
        // Backslash: the value's right click (maximum = bases now).
        bases.onClick = (button, modifiers) -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            if (button == 3) {
                SidePanes.click(() -> SidePanes.find("EmpireBasesPane"), "basesBox", 3, modifiers);
            }
        };
        bases.hotspot = SidePanes.spot(() -> SidePanes.find("EmpireBasesPane"), "titleBox", "basesBox", "upArrow",
                "downArrow");
        bases.onAdjust = (sign, large) -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            int next = Math.max(0, Math.min(ColonyDefense.MAX_BASES, c.defense().maxBases() + sign * (large ? 5 : 1)));
            c.defense().maxBases(next);
            c.governIfNeeded();
            repaint();
        };
        bases.onFocus = () -> SidePanes.hover(() -> SidePanes.find("EmpireBasesPane"), "titleBox");
        b.addItem(id("col", "bases"), rotpa.module.game.Sliders.withEnds(bases)); // Home/End: 0 / the most
        urgent(b, id("col", "bases"), "EmpireBasesPane", Colony::govUrgeBases, sys);
        b.popContext();
        urgeable(b, id("col", "prod"), "EmpireProductionPane", "MAIN_COLONY_PRODUCTION", () -> {
            Colony c = sys.colony();
            // EmpireColonyInfoPane: net income (gross production).
            return c == null ? "" : Loc.get("ui", "panel.net_gross", "net", (int) (c.totalIncome() + 0.01f),
                    "gross", (int) (c.production() + 0.01f));
        }, Colony::govUrgeBuildUp, sys);
    }

    // ---- spending (EmpireColonySpendingPane) ----

    private static void spending(GraphBuilder b, final StarSystem sys) {
        b.beginStop("spending");
        b.pushContext(Loc.get("ui", "panel.spending"));
        // The governor button (the game draws "Governed" / "Ungoverned"): a
        // toggle named by the game's own word for it, "Governor".
        NodeVtable gov = rotpa.module.game.GameControls.check(() -> GameText.t("GOVERNOR_IS_ON_AND_OFF_BUTTON"),
                () -> sys.colony() != null && sys.colony().isGovernor());
        gov.onActivate = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            float prev = c.totalPlanetaryResearch();
            c.setGovernor(!c.isGovernor());
            if (c.isGovernor()) {
                c.govern();
            }
            researchChanged(c, prev);
        };
        final Supplier<java.awt.Component> pane = () -> SidePanes.find("EmpireColonySpendingPane");
        gov.hotspot = SidePanes.spot(pane, "governorBox");
        b.addItem(id("spend", "governor"), gov);
        Colony col = sys.colony();
        if (col != null && col.isGovernor()) {
            coin(b, sys, pane);
        }
        // The governor's options (Mandate): the game's own button, which opens its governor window.
        NodeVtable mandate = rotpa.module.game.GameControls.button(() -> GameText.t("GOVERNOR_OPTIONS"), null,
                () -> rotpa.module.game.Hints.of().add("hint.shift_enter", Loc.get("ui", "hint.act.gov_sub"))
                        .add("hint.backslash", Loc.get("ui", "hint.act.gov_special")).lines());
        mandate.onClick = (button, modifiers) -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            SidePanes.clickRow(pane, "optionsBox", button, modifiers);
        };
        mandate.hotspot = SidePanes.spot(pane, "optionsBox");
        b.addItem(id("spend", "mandate"), mandate);
        for (int cat = 0; cat < 5; cat++) {
            slider(b, sys, cat);
            resultBox(b, sys, cat);
        }
        b.popContext();
    }

    // The governor's subsidy coin (EmpireColonySpendingPane.coinBox → Colony.govFundColony(MouseEvent)).
    private static void coin(GraphBuilder b, final StarSystem sys, Supplier<java.awt.Component> pane) {
        NodeVtable vt = rotpa.module.game.GameControls.button(() -> Loc.get("ui", "panel.subsidy"), null,
                () -> rotpa.module.game.Hints.of().add("hint.enter", Loc.get("ui", "hint.act.next"))
                        .add("hint.backslash", Loc.get("ui", "hint.act.reserve"))
                        .add("hint.delete", Loc.get("ui", "hint.act.default")).lines());
        Supplier<String> state = () -> subsidy(sys.colony());
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        parts.add(1, new NodeAnnouncement(state, true, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.stateText = state;
        vt.onClick = (button, modifiers) -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            SidePanes.clickRow(pane, "coinBox", button, modifiers);
        };
        vt.hotspot = SidePanes.spot(pane, "coinBox");
        b.addItem(id("spend", "coin"), vt);
    }

    // The coin's meaning, in the game's own legend (ALLOCATE_SUBSIDIES_*, the coin advisor's text).
    static String subsidy(Colony c) {
        if (c == null) {
            return "";
        }
        String key;
        switch (c.getFundingMandate()) {
            case -10:
                key = "ALLOCATE_SUBSIDIES_NONE";
                break;
            case 10:
                key = "ALLOCATE_SUBSIDIES_GROWING";
                break;
            case 20:
                key = "ALLOCATE_SUBSIDIES_ORDER";
                break;
            case 30:
                key = "ALLOCATE_SUBSIDIES_URGENCY";
                break;
            case 40:
                key = "ALLOCATE_SUBSIDIES_SHIPYARD";
                break;
            case 50:
                key = "ALLOCATE_SUBSIDIES_UNLIMITED";
                break;
            default:
                key = "ALLOCATE_SUBSIDIES_DEFAULT";
                break;
        }
        List<String> parts = new ArrayList<String>();
        parts.add(legend(key));
        if (c.getFundFromReserve()) {
            parts.add(legend("ALLOCATE_SUBSIDIES_DRAW"));
        }
        if (c.govFundColony()) {
            parts.add(legend("ALLOCATE_SUBSIDIES_GRANTED"));
        }
        return String.join(". ", parts);
    }

    // The legend line after its coin description ("<b>Green circle</b><br>Active as long as...").
    private static String legend(String key) {
        String s = GameText.t(key);
        int br = s.toLowerCase().indexOf("<br>");
        String text = rotpa.module.game.GameControls.clean(br >= 0 ? s.substring(br + 4) : s);
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    // The slider's result box: the game's smart allocation, by mouse button and modifiers.
    private static void resultBox(GraphBuilder b, final StarSystem sys, final int cat) {
        final Supplier<java.awt.Component> pane = () -> SidePanes.slider(cat);
        NodeVtable vt = rotpa.module.game.GameControls.button(() -> Loc.get("ui", "panel.result",
                "slider", GameText.t(Colony.categoryName(cat)),
                "result", sys.colony() == null ? "" : sys.colony().category(cat).upcomingResult()[0]), null,
                () -> rotpa.module.game.Hints.of()
                        .add("hint.enter", Loc.get("ui", "hint.act.smart_max"))
                        .add("hint.backslash", Loc.get("ui", "hint.act.max_available"))
                        .add("hint.delete", Loc.get("ui", "hint.act.alternate"))
                        .add("hint.shift_enter", Loc.get("ui", "hint.act.only_needed"))
                        .add("hint.ctrl_enter", Loc.get("ui", "hint.act.clear_others"))
                        .add("hint.ctrl_shift_enter", Loc.get("ui", "hint.act.smart_max_no_refit")).lines());
        vt.stateText = () -> {
            Colony c = sys.colony();
            return c == null ? "" : Loc.get("ui", "panel.slider_value", "pct",
                    Loc.get("ui", "panel.percent", "pct", Math.round(c.pct(cat) * 100)),
                    "result", c.category(cat).upcomingResult()[0]);
        };
        vt.onClick = (button, modifiers) -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            Colony c = sys.colony();
            if (c != null && c.locked(cat)) {
                Speech.say(Loc.get("ui", "panel.slider_locked"));
                return;
            }
            SidePanes.click(pane, "resultBox", button, modifiers);
        };
        vt.hotspot = SidePanes.spot(pane, "resultBox");
        b.addItem(id("spend", "result", cat), vt);
    }

    // Enter on a slider toggles its lock; its state line then says which.
    private static final boolean[] LOCK_SAID = new boolean[5];

    private static void slider(GraphBuilder b, final StarSystem sys, final int cat) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        Supplier<String> label = () -> GameText.t(Colony.categoryName(cat));
        Supplier<String> value = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return "";
            }
            String result = c.category(cat).upcomingResult()[0];
            String sub = subLine(c, cat);
            if (sub != null) {
                result = result == null || result.isEmpty() ? sub : Loc.get("ui", "panel.slider_value", "pct", result,
                        "result", sub);
            }
            String pct = Loc.get("ui", "panel.percent", "pct", Math.round(c.pct(cat) * 100));
            return result == null || result.isEmpty() ? pct : Loc.get("ui", "panel.slider_value", "pct", pct,
                    "result", result);
        };
        Supplier<String> state = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return null;
            }
            List<String> s = new ArrayList<String>();
            if (c.locked(cat)) {
                s.add(Loc.get("ui", "state.locked"));
            }
            if (c.hasOrder(cat)) {
                s.add(Loc.get("ui", "state.spending_order"));
            }
            return s.isEmpty() ? null : String.join(", ", s);
        };
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        // Not live: Enter and Backslash say the lock and order they set (said once, not again by the watch).
        parts.add(new NodeAnnouncement(state, false, AnnouncementKinds.STATE));
        final List<String> sliderHints = rotpa.module.game.Hints.of()
                .add("hint.enter", Loc.get("ui", "hint.act.lock"))
                .add("hint.backslash", Loc.get("ui", "hint.act.spending_order")).lines();
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", sliderHints), rotpa.module.game.Hints.KIND));
        vt.announcements = parts;
        vt.stateText = () -> {
            Colony c = sys.colony();
            if (LOCK_SAID[cat] && c != null) {
                LOCK_SAID[cat] = false; // after Enter: the lock it just set
                return Loc.get("ui", c.locked(cat) ? "panel.lock_on" : "panel.lock_off", "slider", label.get());
            }
            String s = state.get();
            return s == null ? value.get() : Loc.get("ui", "panel.slider_value", "pct", value.get(), "result", s);
        };
        vt.details = () -> {
            Colony c = sys.colony();
            List<String> lines = new ArrayList<String>();
            // Not upcomingResult()[1]: that is the On-demand Advisor's text,
            // shown (and spoken by AdvisorWatch) only while the advisor is on.
            lines.addAll(sliderHints);
            return lines;
        };
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            if (!c.canAdjust(cat)) {
                Speech.say(Loc.get("ui", c.locked(cat) ? "panel.slider_locked" : "state.unavailable"));
                return;
            }
            float prev = c.totalPlanetaryResearch();
            boolean moved = false;
            for (int i = 0; i < (large ? 5 : 1); i++) {
                moved |= c.increment(cat, sign);
            }
            if (moved) {
                researchChanged(c, prev);
            }
        };
        vt.onActivate = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            c.toggleLock(cat);
            LOCK_SAID[cat] = true;
            repaint();
        };
        // Backslash: the label's right click, the governor's spending order for this category.
        vt.onSecondary = () -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            SidePanes.click(() -> SidePanes.slider(cat), "labelBox", 3, 0);
            Colony c = sys.colony();
            if (c != null) {
                Speech.say(Loc.get("ui", c.hasOrder(cat) ? "panel.order_on" : "panel.order_off",
                        "slider", label.get()));
            }
        };
        vt.hotspot = SidePanes.spot(() -> SidePanes.slider(cat), "labelBox", "sliderBox", "leftArrow", "rightArrow");
        b.addItem(id("spend", cat), vt);
    }

    // The line the pane paints inside the industry and ecology bars
    // (EmpireColonySpendingPane.paintComponent): factories needed or over,
    // refit; population growth.
    static String subLine(Colony c, int cat) {
        if (cat == Colony.INDUSTRY) {
            float[] fb = c.industry().factoryBalance();
            float balance = fb[0];
            if (balance == 0) {
                return null;
            }
            java.text.DecimalFormat df1 = new java.text.DecimalFormat("0.0");
            String s = balance > 0 ? GameText.t("MAIN_COLONY_SPENDING_UNUSED_FACT", df1.format(balance))
                    : GameText.t("MAIN_COLONY_SPENDING_NEEDED_FACT", df1.format(-balance));
            if (fb[1] == 1f) {
                s = GameText.t("MAIN_COLONY_SPENDING_REFIT") + ", " + s;
            }
            return s;
        }
        if (cat == Colony.ECOLOGY) {
            return GameText.t("MAIN_COLONY_SPENDING_ECO_GROWTH",
                    String.format("%+3.1f", c.ecology().upcomingPopGrowthFloat()).trim());
        }
        return null;
    }

    // The pane's own follow-up to a spending change (EmpireColonySpendingPane.decrement).
    private static void researchChanged(Colony c, float prevResearch) {
        float adj = c.totalPlanetaryResearch() - prevResearch;
        RotPUI.instance().techUI().adjustPlanetaryResearch(adj);
        repaint();
    }

    private static void repaint() {
        MainUI main = GameMap.mainUI();
        if (main != null) {
            main.repaint();
        }
    }

    // ---- ship building (EmpireShipPane) ----

    // A design's name; the default design with the green icon the panel draws on it (EmpireSystemPanel).
    private static String designName(rotp.model.ships.Design d) {
        return d.isDefaultDesign() ? Loc.get("ui", "design.with_default", "name", d.name()) : d.name();
    }

    private static void shipyard(GraphBuilder b, final StarSystem sys) {
        b.beginStop("ships");
        b.pushContext(GameText.t("MAIN_COLONY_SHIPYARD_CONSTRUCTION"));
        Supplier<String> designText = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return "";
            }
            ColonyShipyard y = c.shipyard();
            String line = y.design().scrapped() ? GameText.t("MAIN_COLONY_SHIP_SCRAPPED") : designName(y.design());
            // The count the pane draws over the ship image (EmpireShipPane.drawShipIcon):
            // only when ships are expected; nothing is drawn for none.
            int n = y.design().scrapped() ? 0 : y.upcomingShipCount();
            return n > 0 ? Loc.get("ui", "panel.slider_value", "pct", line, "result",
                    Loc.plural("ui", "empire.ships_expected", n)) : line;
        };
        // The pane's arrows (EmpireShipPane: the shipyard's next design), as a dropdown of the designs they reach.
        rotpa.module.game.DesignChoice.build(b, id("ships", "design"), designText,
                SidePanes.spot(() -> SidePanes.find("EmpireShipPane"), "shipDesignBox", "shipNameBox", "prevDesign",
                        "nextDesign"), null,
                new rotpa.module.game.DesignChoice.Source() {
                    @Override
                    public rotp.model.ships.Design current() {
                        Colony c = sys.colony();
                        return c == null ? null : c.shipyard().design();
                    }

                    @Override
                    public rotp.model.ships.Design next(rotp.model.ships.Design d) {
                        Colony c = sys.colony();
                        if (c == null) {
                            return null;
                        }
                        Boolean gate = rotpa.module.game.Reflect.get(c.shipyard(), "hasStargate");
                        return c.empire().shipLab().nextDesignFrom(d, gate != null && gate);
                    }

                    @Override
                    public boolean step() {
                        Colony c = sys.colony();
                        if (c == null) {
                            return false;
                        }
                        if (turnRunning()) {
                            refuseInTurn();
                            return false;
                        }
                        ColonyShipyard y = c.shipyard();
                        if (!y.canCycleDesign()) {
                            Speech.say(Loc.get("ui", "state.unavailable"));
                            return false;
                        }
                        y.goToNextDesign();
                        if (y.buildLimit() > 0) {
                            c.governIfNeeded();
                        }
                        repaint();
                        return true;
                    }

                    @Override
                    public String name(rotp.model.ships.Design d) {
                        return designName(d);
                    }
                });
        NodeVtable limit = rotpa.module.game.GameControls.slider(() -> GameText.t("MAIN_COLONY_SHIPYARD_LIMIT"),
                () -> sys.colony() == null ? "" : sys.colony().shipyard().buildLimitStr());
        // Enter resets it (the limit box's click); Shift steps five, as the game's Shift+click on its arrows.
        final Supplier<List<String>> limitHints = () -> rotpa.module.game.Hints.of()
                .add("hint.enter", Loc.get("ui", "empire.limit.reset"))
                .add("hint.shift_arrows", Loc.get("ui", "empire.limit.five")).lines();
        limit.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", limitHints.get()),
                rotpa.module.game.Hints.KIND));
        limit.details = limitHints;
        limit.onAdjust = (sign, large) -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            int n = large ? 5 : 1;
            boolean changed = sign > 0 ? c.shipyard().incrementBuildLimit(n) : c.shipyard().decrementBuildLimit(n);
            if (changed) {
                c.governIfNeeded();
            }
            repaint();
        };
        limit.onActivate = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            if (c.shipyard().resetBuildLimit()) {
                c.governIfNeeded();
            }
            repaint();
        };
        limit.hotspot = SidePanes.spot(() -> SidePanes.find("EmpireShipPane"), "limitBox", "upArrow", "downArrow");
        b.addItem(id("ships", "limit"), rotpa.module.game.Sliders.withEnds(limit));
        b.addItem(id("ships", "take"), rotpa.module.game.Sliders.withEnds(take(sys)));
        b.popContext();
    }

    // While Alt is held over it, the limit box shows and sets the governor's share of the build
    // ("Take: 100%", EmpireShipPane.drawShipCompletion): Alt+wheel 5 (Shift 20), Alt+click resets.
    // This slider stands for that Alt mode, as on the Colonies screen.
    private static NodeVtable take(final StarSystem sys) {
        NodeVtable vt = rotpa.module.game.GameControls.slider(() -> Loc.get("ui", "empire.take.label"),
                () -> sys.colony() == null ? "" : GameText.t("MAIN_COLONY_SHIPYARD_GOV_PCT_VAL",
                        String.valueOf(100 - sys.colony().govShipBuildSparePct())));
        final Supplier<List<String>> hints = () -> rotpa.module.game.Hints.of()
                .add("hint.enter", Loc.get("ui", "hint.act.default"))
                .add("hint.shift_arrows", Loc.get("ui", "hint.act.step", "step", 20)).lines();
        vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()),
                rotpa.module.game.Hints.KIND));
        vt.details = hints;
        // EmpireShipPane.incrementGovBuildPct, stopped at the share's ends where the game comes round.
        vt.onAdjust = (sign, large) -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            int take = 100 - c.govShipBuildSparePct();
            int to = MapText.takeTarget(take, sign, large);
            if (to != take) {
                c.govShipBuildSparePct(100 - to);
                c.governIfNeeded();
                repaint();
            }
        };
        // EmpireShipPane.resetGovBuildPct: Alt+click on the limit box.
        vt.onActivate = () -> {
            Colony c = sys.colony();
            if (c == null) {
                return;
            }
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            c.resetShipBuildSparePct();
            c.governIfNeeded(true);
            repaint();
        };
        vt.hotspot = SidePanes.spot(() -> SidePanes.find("EmpireShipPane"), "limitBox");
        return vt;
    }

    // ---- actions ----

    private static void systemActions(GraphBuilder b, final StarSystem sys, boolean own) {
        final Empire pl = GameMap.player();
        final SystemInfo sv = pl.sv;
        final int id = sys.id;
        boolean visible = sv.isScouted(id) || sv.isColonized(id) || !sv.knownName(id).isEmpty();
        if (visible) {
            // The flags, as dropdowns (game/FlagChoice): choosing steps the
            // game's flag click (next colour) with the flag's modifiers held;
            // Delete clears them all, Shift+Delete re-applies Auto-Flag.
            rotpa.module.game.FlagChoice.build(b, id("action", "flag"), () -> id, flagSpot(), null,
                    mods -> {
                        if (GameSession.performingTurn()) {
                            Speech.say(Loc.get("ui", "turn.busy"));
                            return false;
                        }
                        rotpa.module.game.Modifiers.around(mods, () -> sv.toggleFlagColor(id, false));
                        repaint();
                        return true;
                    },
                    mods -> {
                        if (GameSession.performingTurn()) {
                            Speech.say(Loc.get("ui", "turn.busy"));
                            return;
                        }
                        rotpa.module.game.Modifiers.around(mods, () -> sv.resetFlagColor(id));
                        repaint();
                    }, null, null);
            action(b, "flag.auto", Loc.get("ui", "action.flag.auto"), () -> {
                sv.forceAutoFlagColor(id, false);
                flagSaid(sys);
            });
            action(b, "flag.auto_all", Loc.get("ui", "action.flag.auto_all"), () -> {
                sv.forceAutoFlagColor(id, true);
                repaint();
                Speech.say(Loc.get("ui", "action.done", "action", Loc.get("ui", "action.flag.auto_all")));
            });
        }
        if (own) {
            if (sv.hasRallyPoint(id)) {
                action(b, "rally.stop", Loc.get("ui", "action.rally.stop"), () -> {
                    sv.stopRally(id);
                    repaint();
                    Speech.say(Loc.get("ui", "action.done", "action", Loc.get("ui", "action.rally.stop")));
                });
            }
            action(b, "colony_view", Loc.get("ui", "action.colony_view"),
                    () -> RotPUI.instance().selectColonyViewPanel(id));
            // The colony name's click (EmpireColonyFoundedPane): the Races screen on the player's empire.
            NodeVtable races = rotpa.module.game.GameControls.button(() -> Loc.get("ui", "action.empire_view"),
                    null, null);
            races.onActivate = () -> SidePanes.click(() -> SidePanes.find("EmpireColonyFoundedPane"), "nameBox", 1, 0);
            races.hotspot = SidePanes.spot(() -> SidePanes.find("EmpireColonyFoundedPane"), "nameBox");
            if (!GalaxyMapPanel.isWarView()) { // war view's card has no colony name to click
                b.addItem(id("action", "empire_view"), races);
            }
        } else if (sv.isColonized(id) && !GalaxyMapPanel.isWarView()) {
            // Another empire's colony: its name's click (DetailBasePane.nameBox) opens
            // the Races screen's diplomacy tab on that empire.
            NodeVtable races = rotpa.module.game.GameControls.button(() -> Loc.get("ui", "action.empire_view"),
                    null, null);
            races.onActivate = () -> SidePanes.click(() -> SidePanes.find("DetailBasePane", x -> true),
                    "nameBox", 1, 0);
            races.hotspot = SidePanes.spot(() -> SidePanes.find("DetailBasePane", x -> true), "nameBox");
            b.addItem(id("action", "empire_view"), races);
        }
        if (sv.isColonized(id)) {
            final boolean on = GalaxyMapPanel.isWarView();
            action(b, "war_view", Loc.get("ui", on ? "action.war_view.off" : "action.war_view.on"), () -> {
                GalaxyMapPanel.warView(!on);
                repaint();
                Speech.say(Loc.get("ui", on ? "action.war_view.now_off" : "action.war_view.now_on"));
            });
        }
    }

    private static void flagSaid(StarSystem sys) {
        repaint();
        String flags = rotpa.module.game.FlagChoice.reading(sys.id);
        Speech.say(flags == null ? Loc.get("ui", "empire.flag.none") : flags);
    }

    // ---- fleets (FleetPanel, read only in this phase) ----

    private static void fleet(GraphBuilder b, GalaxyMap map, final ShipFleet fl) {
        final Empire pl = GameMap.player();
        boolean own = fl.empId() == pl.id;
        boolean counts = own && !turnRunning() && Orders.countsShown(fl);
        b.beginStop("info");
        b.pushContext(CompositeKey.of("fleet", fl), () -> Glance.fleetTitle(fl));
        // FleetGraphicPane: the title and its status lines, read top-down as drawn.
        text(b, id("fleet", "line"), () -> Glance.fleetPanelLine(fl)).hotspot =
                SidePanes.whole(() -> SidePanes.find("FleetGraphicPane"));
        if (hiddenFleets() > 0) {
            // The red line the graphic pane adds while other fleets overlap this one.
            text(b, id("fleet", "swarm"), () -> GameText.t("MAIN_FLEET_SWARM")).hotspot =
                    SidePanes.whole(() -> SidePanes.find("FleetGraphicPane"));
        }
        // FleetDetailPane: its title (deployment when it can be sent, display otherwise).
        // Both drawn in the pane's top band, above its ships (FleetDetailPane.paintComponent).
        text(b, id("fleet", "pane"), () -> GameText.t(fl.canBeSentBy(pl) ? "MAIN_FLEET_DEPLOYMENT"
                : "MAIN_FLEET_DISPLAY")).hotspot = SidePanes.band(() -> SidePanes.find("FleetDetailPane"), 0, 0.1);
        // The pane's destination line, as it draws it (none for a fleet in orbit without a destination).
        if (!fleetDetail(fl)[0].isEmpty()) {
            text(b, id("fleet", "eta"), () -> fleetDetail(fl)[0]).hotspot =
                    SidePanes.band(() -> SidePanes.find("FleetDetailPane"), 0.05, 0.2);
        }
        // The ships, each design's count as drawn; for an own fleet whose counts
        // can be changed they are the ship-count controls instead.
        if (!counts) {
            Map<ShipDesign, Integer> designs = own ? null : fl.visibleShipDesigns(pl.id);
            if (own) {
                for (int i = 0; i < rotp.model.ships.ShipDesignLab.MAX_DESIGNS; i++) {
                    final int d = i;
                    if (fl.num(d) <= 0) {
                        continue;
                    }
                    text(b, id("fleet", "design", d), () -> Loc.get("ui", "panel.design_count", "count", fl.num(d),
                            "design", fl.design(d).name()));
                }
            } else if (designs != null) {
                int k = 0;
                for (Map.Entry<ShipDesign, Integer> en : designs.entrySet()) {
                    final String name = en.getKey().name();
                    final int count = en.getValue();
                    text(b, id("fleet", "design", k++), () -> Loc.get("ui", "panel.design_count", "count", count,
                            "design", name));
                }
            }
        }
        // The nebula warning the pane draws in red under the ships.
        if (!fleetDetail(fl)[1].isEmpty()) {
            text(b, id("fleet", "nebula"), () -> fleetDetail(fl)[1]);
        }
        if (!own || turnRunning()) {
            fleetButtons(b, fl);
        }
        b.popContext();
        if (own && !turnRunning()) {
            Orders.fleetCounts(b, fl);
            b.beginStop("actions");
            b.pushContext(Loc.get("ui", "panel.actions"));
            Orders.fleetMove(b, map, fl);
            fleetActions(b, fl);
            fleetButtons(b, fl);
            b.popContext();
        }
    }


    // The fleet panel's ETA line (FleetPanel.drawInfo).
    // The fleet panel's own state: the destination it shows (being chosen or chosen).
    static StarSystem displayedDestination() {
        MainUI main = GameMap.mainUI();
        FleetPanel panel = main == null ? null : main.displayPanel().fleetPane();
        return panel == null ? null : Reflect.call(panel, "displayedDestination");
    }

    // FleetPanel.countHiddenFleets: other fleets drawn under this one ("L" loops through them).
    private static int hiddenFleets() {
        MainUI main = GameMap.mainUI();
        FleetPanel panel = main == null ? null : main.displayPanel().fleetPane();
        Integer n = panel == null ? null : Reflect.call(panel, "countHiddenFleets");
        return n == null ? 0 : n;
    }

    /**
     * FleetDetailPane.drawInfo's text lines for the fleet: [0] the destination
     * line, [1] the nebula line (drawn under the ships), [2] "y" when its
     * rally and retreat check boxes are drawn; empty strings where it draws none.
     */
    static String[] fleetDetail(ShipFleet fl) {
        Empire pl = GameMap.player();
        StarSystem dest = displayedDestination();
        String text = "";
        String nebula = "";
        boolean checks = false;
        if (fl.canBeSentBy(pl)) {
            if (!fl.canSendTo(dest == null ? StarSystem.NULL_ID : dest.id)) {
                if (dest == null) {
                    StarSystem curr = fl.destination();
                    if (curr != null) {
                        checks = fl.empire().isPlayer();
                        text = eta(pl.sv.knownName(curr.id), fl.travelTurnsAdjusted(curr));
                    }
                } else {
                    String name = pl.sv.knownName(dest.id);
                    text = name.isEmpty() ? GameText.t("MAIN_FLEET_INVALID_DESTINATION2")
                            : GameText.t("MAIN_FLEET_INVALID_DESTINATION", name);
                }
            } else if (fl.isDeployed() || fl.inTransit()) {
                checks = fl.empire().isPlayer();
                StarSystem d = dest == null ? fl.destination() : dest;
                int turns = fl.travelTurnsAdjusted(d);
                text = eta(pl.sv.knownName(d.id), turns);
                if (turns > 1 && fl.passesThroughNebula(d)) {
                    nebula = GameText.t("MAIN_FLEET_THROUGH_NEBULA", fl.speedInNebulaeStr());
                }
            } else {
                int turns;
                if (fl.canReach(dest)) {
                    turns = fl.travelTurnsAdjusted(dest);
                    text = eta(pl.sv.knownName(dest.id), turns);
                } else {
                    turns = pl.rangeTo(dest);
                    text = GameText.t("MAIN_FLEET_OUT_OF_RANGE_DESC", String.valueOf(turns));
                }
                if (turns > 1 && fl.passesThroughNebula(dest)) {
                    nebula = GameText.t("MAIN_FLEET_THROUGH_NEBULA", fl.speedInNebulaeStr());
                }
            }
        } else if (fl.inTransit() || fl.isDeployed()) {
            checks = fl.empire().isPlayer();
            if (pl.knowETA(fl)) {
                if (fl.hasDestination()) {
                    text = eta(pl.sv.knownName(fl.destSysId()), fl.travelTurnsRemainingAdjusted());
                }
            } else {
                text = GameText.t("MAIN_FLEET_ETA_UNKNOWN");
            }
        }
        return new String[] {text, nebula, checks ? "y" : ""};
    }

    private static String eta(String destName, int turns) {
        return destName.isEmpty() ? GameText.t("MAIN_FLEET_ETA_UNNAMED", String.valueOf(turns))
                : GameText.t("MAIN_FLEET_ETA_NAMED", destName, String.valueOf(turns));
    }

    // FleetButtonPane's grey button: Cancel (deselects the fleet), or in its
    // place "Out of Range" / "Invalid Retreat" while such a destination is shown.
    // Deploy and Undeploy are the fleet's actions (Move, Undeploy).
    private static void fleetButtons(GraphBuilder b, final ShipFleet fl) {
        // Only while the pane draws it (it draws nothing when the game has no adjusted
        // fleet for the selection, as for some fleets of other empires in flight).
        // (FleetButtonPane.paintButtonPane returns before drawing when FleetPanel.adjustedFleet
        // is null; its boxes keep their last bounds then, so they cannot tell.)
        MainUI main = GameMap.mainUI();
        FleetPanel panel = main == null ? null : main.displayPanel().fleetPane();
        if (panel == null || Reflect.call(panel, "adjustedFleet") == null) {
            return;
        }
        StarSystem dest = displayedDestination();
        String key = "MAIN_FLEET_CANCEL";
        if (fl.empire().isPlayer() && dest != null) {
            if (!fl.canReach(dest)) {
                key = "MAIN_FLEET_OUT_OF_RANGE";
            } else if (!fl.canSendTo(dest.id) && fl.retreating()) {
                key = "MAIN_FLEET_INVALID_RETREAT";
            }
        }
        final String label = key;
        NodeVtable vt = rotpa.module.game.GameControls.button(() -> GameText.t(label), null, null);
        vt.onActivate = () -> SidePanes.click(() -> SidePanes.find("FleetButtonPane"), "cancelBox", 1, 0);
        vt.hotspot = SidePanes.spot(() -> SidePanes.find("FleetButtonPane"), "cancelBox");
        b.addItem(id("action", "fleet.cancel"), vt);
    }

    private static void fleetActions(GraphBuilder b, final ShipFleet fl) {
        // The detail pane's two check boxes, drawn together (FleetDetailPane.drawInfo).
        if (!fleetDetail(fl)[2].isEmpty()) {
            toggle(b, "rally", () -> GameText.t("MAIN_FLEET_SET_RALLY"), fl::isRallied, fl::toggleRally);
            toggle(b, "retreat", () -> GameText.t("MAIN_FLEET_AUTO_RETREAT"), fl::retreatOnArrival,
                    fl::toggleRetreatOnArrival);
        }
        if (fl.canUndeploy()) {
            action(b, "undeploy", GameText.t("MAIN_FLEET_UNDEPLOY_FLEET"), () -> {
                FleetPanel panel = GameMap.mainUI().displayPanel().fleetPane();
                panel.undeployFleet();
                Speech.say(Loc.get("ui", "action.done", "action", GameText.t("MAIN_FLEET_UNDEPLOY_FLEET")));
            });
        }
    }

    private static void toggle(GraphBuilder b, Object key, final Supplier<String> label,
            final java.util.function.BooleanSupplier on, final Runnable flip) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TOGGLE;
        Supplier<String> state = () -> Loc.get("ui", on.getAsBoolean() ? "state.checked" : "state.unchecked");
        vt.announcements = Arrays.asList(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(state, true, AnnouncementKinds.VALUE));
        vt.stateText = state;
        vt.onActivate = () -> {
            if (turnRunning()) {
                refuseInTurn();
                return;
            }
            flip.run();
            repaint();
        };
        b.addItem(id("action", key), vt);
    }

    private static void monster(GraphBuilder b, final SpaceMonster m) {
        b.beginStop("info");
        b.pushContext(CompositeKey.of("monster", m), m::name);
        text(b, id("monster", "line"), () -> Glance.monster(m));
        b.popContext();
    }

    private static void transport(GraphBuilder b, final Transport tr) {
        Empire pl = GameMap.player();
        b.beginStop("info");
        b.pushContext(CompositeKey.of("transport", tr), () -> Glance.transportTitle(tr));
        // TransportPanel's picture pane (title; In transit, from, to as drawn) and
        // detail pane (the count; the troops' equipment when bound for another's colony).
        text(b, id("tr", "line"), () -> {
            List<String> parts = new ArrayList<String>();
            parts.add(Glance.transportTitle(tr));
            parts.add(GameText.t("MAIN_FLEET_IN_TRANSIT"));
            if (pl.knowETA(tr) && tr.destination() != null) {
                parts.add(GameText.t("MAIN_FLEET_ORIGIN", pl.sv.knownName(tr.from().id)));
                parts.add(Glance.destination(tr.destSysId()));
            }
            return String.join(", ", parts);
        });
        text(b, id("tr", "count"), () -> GameText.t("MAIN_TRANSPORTS_COUNT", String.valueOf(tr.launchSize())));
        Colony destCol = tr.destination() == null ? null : tr.destination().colony();
        if (tr.empId() == pl.id && destCol != null && !destCol.empire().isPlayer()) {
            text(b, id("tr", "equipment"), () -> String.join(", ",
                    GameText.t("INVASION_TROOP_ARMOR_DESC", tr.armorDesc(), tr.battleSuitDesc()).trim(),
                    tr.shieldDesc(), tr.weaponDesc()));
        }
        if (tr.empId() != pl.id) {
            // The button pane: Cancel for a transport whose destination is not known.
            Orders.transportButton(b, tr);
        }
        b.popContext();
        if (tr.empId() == pl.id) {
            b.beginStop("actions");
            b.pushContext(Loc.get("ui", "panel.actions"));
            Orders.transportInFlight(b, tr);
            b.popContext();
        }
    }
}
