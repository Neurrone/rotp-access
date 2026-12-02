package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Shape;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.SystemViewer;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.map.MapText;

/**
 * The colony panes the Planets screen shows for its selection (and the
 * Fleets screen's mass panels reuse): the planet picture with its name, the
 * founded pane (whose colony, flag), the info pane (population, factories,
 * shield, bases, production), the spending pane (governor, funding, mandate,
 * five sliders with their locks and results), the multi-colony spending pane,
 * the ship build queue and the funds transfer. Values are read from the game
 * as its paint code reads them (the panes' own methods where they compute
 * them); every control is operated where the game draws it, by its own mouse
 * handler, and its new state read back.
 */
final class ColonyPanes {
    private ColonyPanes() {
    }

    /** The systems a viewer shows: its list for a multiple selection, else its one system. */
    static List<StarSystem> shown(SystemViewer v) {
        List<StarSystem> list = v == null ? null : v.systemsToDisplay();
        if (list != null) {
            return new ArrayList<StarSystem>(list);
        }
        List<StarSystem> one = new ArrayList<StarSystem>();
        StarSystem s = v == null ? null : v.systemViewToDisplay();
        if (s != null) {
            one.add(s);
        }
        return one;
    }

    static List<Colony> colonies(SystemViewer v) {
        List<Colony> out = new ArrayList<Colony>();
        for (StarSystem s : shown(v)) {
            if (s.colony() != null) {
                out.add(s.colony());
            }
        }
        return out;
    }

    // ---- the planet picture (EmpireInfoGraphicPane) ----

    static void graphic(GraphBuilder b, Object prefix, SystemViewer v, Component pane) {
        b.addItem(W.id(prefix, "graphic"), W.line(() -> {
            List<StarSystem> s = shown(v);
            if (v != null && v.systemsToDisplay() != null && s.size() != 1) {
                return W.t("PLANETS_MULTI_SYSTEMS", s.size());
            }
            return s.isEmpty() ? "" : String.join(", ", planetLines(s.get(0)));
        }, pane));
    }

    /**
     * What the planet picture draws for one colony (PlanetsUI's
     * EmpireInfoGraphicPane, then SystemPanel.drawPlanetInfo): the name, the
     * stargate icon, the transports under way, the alien factories, then the
     * planet's treaty status (another empire's colony), type, environment,
     * resources, research event and size. The Systems screen's picture
     * (SystemInfoPanel's graphic pane) draws no stargate and, for an
     * unscouted system, only the name.
     */
    static List<String> planetLines(StarSystem sys) {
        return planetLines(sys, true);
    }

    static List<String> planetLines(StarSystem sys, boolean stargateIcon) {
        return planetLines(sys, stargateIcon, false);
    }

    /** massTransport: the Fleets screen's transport panel, whose picture adds the population to the size. */
    static List<String> planetLines(StarSystem sys, boolean stargateIcon, boolean massTransport) {
        Empire pl = Empire.thePlayer();
        int id = sys.id;
        List<String> out = new ArrayList<String>();
        out.add(pl.sv.knownName(id));
        if (!pl.sv.isScouted(id)) {
            return out;
        }
        if (stargateIcon && sys.hasStargate(pl)) {
            out.add(Loc.get("ui", "map.stargate"));
        }
        if (sys.canShowIncomingTransports() && sys.colony() != null) {
            Colony c = sys.colony();
            if (sys.empire() != pl) {
                out.add(W.t("MAIN_TRANSPORT_INCOMING_TROOP", c.playerPopApproachingSystem()));
            } else {
                int sent = (int) c.inTransport();
                int friend = c.playerPopApproachingSystem();
                int enemy = c.enemyPopApproachingPlayerSystem();
                if (friend > 0) {
                    String s = W.t("MAIN_TRANSPORT_INCOMING_POP", friend);
                    out.add(sent > 0 ? s + W.t("MAIN_TRANSPORT_OUTGOING_POP", -sent) : s);
                } else if (sent > 0) {
                    out.add(W.t("MAIN_TRANSPORT_INCOMING_POP", -sent));
                }
                if (enemy > 0) {
                    out.add(W.t("MAIN_TRANSPORT_INCOMING_TROOP", enemy));
                }
            }
        }
        if (sys.empire() == pl) {
            for (int e = 0; e < sys.galaxy().numEmpires(); e++) {
                int n = sys.planet().alienFactories(e);
                if (n > 0) {
                    out.add(sys.galaxy().empire(e).replaceTokens(W.t("MAIN_COLONY_ALIEN_FACTORIES", n), "alien"));
                }
            }
        }
        // SystemPanel.drawSystemTreatyStatus: another empire's colony, allied or at war.
        int owner = pl.sv.empId(id);
        if (pl.sv.isColonized(id) && owner != pl.id) {
            if (pl.alliedWith(owner)) {
                out.add(W.t("MAIN_FLEET_ALLY"));
            } else if (pl.atWarWith(owner)) {
                out.add(W.t("MAIN_FLEET_ENEMY"));
            }
        }
        rotp.model.planet.Planet planet = sys.planet();
        if (!planet.type().isAsteroids()) {
            out.add(W.t(planet.type().key()));
        }
        if (pl.isEnvironmentHostile(sys)) {
            out.add(W.t("PLANET_HOSTILE"));
        } else if (pl.isEnvironmentFertile(sys)) {
            out.add(W.t("PLANET_FERTILE"));
        } else if (pl.isEnvironmentGaia(sys)) {
            out.add(W.t("PLANET_GAIA"));
        }
        String res = planet.isResourceUltraPoor() ? W.t("PLANET_ULTRA_POOR")
                : planet.isResourcePoor() ? W.t("PLANET_POOR")
                : planet.isResourceUltraRich() ? W.t("PLANET_ULTRA_RICH")
                : planet.isResourceRich() ? W.t("PLANET_RICH") : "";
        if (planet.isArtifact()) {
            String art = W.t(planet.isOrionArtifact() ? "PLANET_VESTIGES" : "PLANET_ARTIFACTS");
            res = res.isEmpty() ? art : art + " + " + res;
        }
        if (!res.isEmpty()) {
            out.add(res);
        }
        if (sys.hasEvent()) {
            out.add(W.t(sys.eventKey()));
        }
        if (massTransport && planet.maxSize() > 0 && sys.empire() != null && sys.empire() != pl) {
            // SystemPanel.drawGroundTroopBonus, in the transport panel only.
            rotp.model.empires.EmpireView ev = pl.viewForEmpire(sys.empire());
            if (ev != null) {
                out.add(W.t("MAIN_PLANET_TROOP_BONUS_COMP", (int) pl.tech().troopCombatAdj(false),
                        (int) ev.spies().tech().troopCombatAdj(true)));
            }
        }
        String size = MapText.planetSize(sys);
        if (massTransport && size != null && !(pl.sv.isColonized(id) && pl.sv.colony(id) != null
                && pl.sv.colony(id).inRebellion())) {
            // drawSystemSize in the transport panel: "Size 90 (20)", the size and the population.
            boolean ignoreWaste = planet.isColonized() && planet.empire().ignoresPlanetEnvironment();
            int value = planet.empire() != pl ? pl.sv.currentSize(id)
                    : ignoreWaste ? (int) planet.currentSize() : (int) planet.sizeAfterWaste();
            size = W.t("MAIN_PLANET_SIZE_POP", value, pl.sv.population(id));
        }
        if (size != null) {
            out.add(size);
        }
        return out;
    }

    // ---- EmpireColonyFoundedPane: the colony's title (a click opens the Races screen) and its flag ----

    static void founded(GraphBuilder b, Object prefix, SystemViewer v, Component pane) {
        if (pane == null) {
            return;
        }
        NodeVtable name = GameControls.button(() -> {
            List<StarSystem> s = shown(v);
            if (v.systemsToDisplay() != null) {
                return W.t("PLANETS_AGGREGATE_VALUES");
            }
            return s.isEmpty() ? "" : Empire.thePlayer().sv.descriptiveName(s.get(0).id);
        }, null, null);
        W.painted(name, pane, () -> W.field(pane, "nameBox"), null);
        b.addItem(W.id(prefix, "founded"), name);
        flag(b, W.id(prefix, "flag"), v, pane, "flagBox");
    }

    /**
     * The flag painted at field on pane, as a dropdown (game/FlagChoice):
     * choosing steps the game's left click there; Delete is its middle click
     * (no flag). With several colonies shown it acts on them all, as the
     * game's click does, and reads "Multiple" where they differ.
     */
    static void flag(GraphBuilder b, rotpa.core.graph.ControlId id, SystemViewer v, Component pane, String field) {
        // Every colony shown: the game's click sets the first one's next colour on them all.
        java.util.function.Supplier<int[]> sys = () -> {
            List<StarSystem> s = shown(v);
            int[] ids = new int[s.size()];
            for (int i = 0; i < ids.length; i++) {
                ids[i] = s.get(i).id;
            }
            return ids;
        };
        rotpa.module.game.FlagChoice.buildMany(b, id, sys, W.at(new NodeVtable(), pane, () -> W.field(pane, field)).hotspot,
                () -> W.hover(pane, W.field(pane, field)),
                mods -> {
                    boolean ok = !W.busy() && W.click(pane, W.field(pane, field), 1, mods);
                    pane.repaint();
                    return ok;
                },
                mods -> {
                    if (!W.busy() && W.click(pane, W.field(pane, field), 2, mods)) {
                        pane.repaint();
                    }
                }, null, null);
    }

    // ---- EmpireColonyInfoPane: its data panes, read through their own methods ----

    static void info(GraphBuilder b, Object prefix, SystemViewer v, Container pane) {
        if (pane == null) {
            return;
        }
        String[] kinds = {"EmpirePopPane", "EmpireFactoriesPane", "EmpireShieldPane", "EmpireBasesPane",
                "EmpireProductionPane"};
        for (String kind : kinds) {
            Component data = W.find(pane, kind);
            if (data == null) {
                continue;
            }
            // A group named by the pane's title: its value, then (governed) its "Urgent"
            // check box, the title's click (owner, 2026-11-30).
            b.pushContext(W.id(prefix, "pane", kind), () -> {
                String t = Reflect.call(data, "titleString");
                return t == null ? "" : rotpa.module.game.GameText.colonyPaneTitle(t);
            });
            b.addItem(W.id(prefix, "info", kind), dataNode(v, data, kind.equals("EmpireBasesPane")));
            if (governed(colonies(v))) {
                b.addItem(W.id(prefix, "urgent", kind), urgentNode(v, data));
            }
            b.popContext();
        }
    }

    private static boolean governed(List<Colony> cols) {
        for (Colony c : cols) {
            if (c.isGovernor()) {
                return true;
            }
        }
        return false;
    }

    // EmpireDataPane.urgeToggle by its title's click: checked when every colony
    // shown is urged, partly checked when some are (the game's mixed colour).
    private static NodeVtable urgentNode(SystemViewer v, Component data) {
        NodeVtable vt = GameControls.check(() -> Loc.get("ui", "panel.urgent"),
                () -> Boolean.TRUE.equals(Reflect.call(data, "urged", LIST, colonies(v))));
        vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
        vt.announcements.set(1, new NodeAnnouncement(() -> {
            Boolean u = Reflect.call(data, "urged", LIST, colonies(v));
            return Loc.get("ui", u == null ? "state.partly_checked" : u ? "state.checked" : "state.unchecked");
        }, true, AnnouncementKinds.VALUE));
        Supplier<Shape> title = () -> W.field(data, "titleBox");
        vt.onFocus = () -> W.hover(data, title.get());
        vt.onActivate = () -> {
            if (!W.busy()) {
                W.click(data, title.get(), 1, 0);
            }
        };
        W.at(vt, data, title);
        return vt;
    }

    private static final Class<?>[] LIST = {List.class};

    // EmpireDataPane.paintComponent: the title, then the data label or value and result.
    // The value the pane draws ("50/100", "44  (56)") in the words of the
    // pane's help: the most it can be ("maximum"; for the bases, "maximum
    // desired", the target the arrows set), net and gross production.
    private static String amount(Component data, String value, String result) {
        String kind = data.getClass().getSimpleName();
        if (result.startsWith("/")) {
            String key = kind.equals("EmpireBasesPane") ? "panel.amount.desired" : "panel.amount.max";
            return Loc.get("ui", key, "value", value, "max", result.substring(1));
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\S+)\\s+\\((\\S+)\\)").matcher(value);
        if (kind.equals("EmpireProductionPane") && m.matches()
                && W.t("MAIN_COLONY_PRODUCTION").equals(Reflect.call(data, "titleString"))) {
            return Loc.get("ui", "panel.net_gross", "net", m.group(1), "gross", m.group(2));
        }
        return value + result;
    }

    static String dataText(Component data, SystemViewer v) {
        List<Colony> cols = colonies(v);
        if (cols.isEmpty()) {
            return "";
        }
        String title = Reflect.call(data, "titleString");
        String label = Reflect.call(data, "dataLabelString", LIST, cols);
        String value;
        if (label != null) {
            value = label;
        } else {
            String v1 = Reflect.call(data, "valueString", LIST, cols);
            String v2 = Reflect.call(data, "resultString", LIST, cols);
            value = amount(data, v1 == null ? "" : v1.trim(), v2 == null ? "" : v2.trim());
        }
        String line = Loc.get("ui", "diplo.pair", "label", title == null ? "" : title, "value", value);
        if (data.getClass().getSimpleName().equals("EmpireProductionPane")) {
            // The value's green (EmpireProductionPane.data2Color): the governor's ROI trigger reached.
            int yes = 0;
            for (Colony c : cols) {
                if (c.showTriggeredROI()) {
                    yes++;
                }
            }
            if (yes > 0) {
                line = W.join(line, Loc.get("ui", yes == cols.size() ? "empire.roi" : "empire.roi.some"));
            }
        }
        return line;
    }


    private static NodeVtable dataNode(SystemViewer v, Component data, boolean bases) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = bases ? ControlTypes.SLIDER : ControlTypes.TEXT;
        // In its group named by the title: the value alone.
        Supplier<String> text = () -> {
            String line = dataText(data, v);
            String title = Reflect.call(data, "titleString");
            String prefix = title == null ? null : Loc.get("ui", "diplo.pair", "label", title, "value", "");
            return prefix != null && line.startsWith(prefix) ? line.substring(prefix.length()) : line;
        };
        if (bases) {
            // A slider says its name first, as the map's bases slider does.
            vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                    new NodeAnnouncement(() -> {
                        String t = Reflect.call(data, "titleString");
                        return t == null ? "" : t;
                    }, false, AnnouncementKinds.LABEL),
                    new NodeAnnouncement(text, true, AnnouncementKinds.VALUE)));
        } else {
            vt.announcements = new ArrayList<NodeAnnouncement>(
                    Arrays.asList(new NodeAnnouncement(text, true, AnnouncementKinds.LABEL)));
        }
        Runnable after = () -> Speech.say(text.get());
        Supplier<Shape> title = () -> W.field(data, "titleBox");
        vt.onFocus = () -> W.hover(data, title.get());
        if (bases) {
            // The bases pane: a right click on the count resets it (incrBases(0)).
            vt.onClick = (button, mods) -> {
                if (W.busy() || button != 3) {
                    return;
                }
                if (W.click(data, W.field(data, "basesBox"), button, mods)) {
                    after.run();
                }
            };
        }
        W.at(vt, data, () -> W.whole(data));
        if (bases) {
            vt.onAdjust = (sign, large) -> {
                if (W.busy()) {
                    return;
                }
                int mods = large ? InputEvent.SHIFT_DOWN_MASK : 0;
                // The new value is read by the readout's live part.
                GameControls.wheel(data, W.whole(data), -sign, mods, "bases");
            };
            rotpa.module.game.Sliders.withEnds(vt); // Home/End: 0 / the most
        }
        Hints h = Hints.of();
        if (bases) {
            h.add("hint.backslash", Loc.get("ui", "hint.act.bases_now"))
                    .add("hint.shift_arrows", Loc.get("ui", "empire.limit.five"));
        }
        List<String> hints = h.lines();
        W.hints(vt, () -> hints);
        return vt;
    }

    // ---- EmpireColonySpendingPane: the governor row, then the five sliders ----

    static void spending(GraphBuilder b, Object prefix, SystemViewer v, Container pane) {
        if (pane == null) {
            return;
        }
        List<Component> rows = W.findAll(pane, "EmpireSliderPane", new ArrayList<Component>());
        for (Component row : rows) {
            Integer cat = Reflect.get(row, "category");
            if (cat == null) {
                continue;
            }
            if (cat < 0) {
                governorRow(b, prefix, v, pane, row);
            } else {
                b.addItem(W.id(prefix, "slider", cat), slider(v, row, cat));
                b.addItem(W.id(prefix, "result", cat), result(v, row, cat));
            }
        }
    }

    private static void governorRow(GraphBuilder b, Object prefix, SystemViewer v, Container pane, Component row) {
        b.addItem(W.id(prefix, "governor"), governor(v, row, () -> W.field(pane, "governorBox")));
        // The subsidy coin is drawn only for a governed colony (drawCoinButton).
        List<Colony> cols = colonies(v);
        if (!cols.isEmpty() && cols.get(0).isGovernor()) {
            b.addItem(W.id(prefix, "coin"), coin(v, row, () -> W.field(pane, "coinBox")));
        }
        b.addItem(W.id(prefix, "options"), painted(() -> W.t("GOVERNOR_OPTIONS"), row,
                () -> W.field(pane, "optionsBox"), Hints.of()
                        .add("hint.shift_enter", Loc.get("ui", "empire.options.governor"))
                        .add("hint.backslash", Loc.get("ui", "empire.options.special")).lines()));
    }

    /**
     * The governor's subsidy coin (Colony.govFundColony(MouseEvent)): its
     * colour's meaning in the game's legend words; Enter the next mandate,
     * Backslash may draw from the reserve, Delete the default.
     */
    static NodeVtable coin(SystemViewer v, Component owner, Supplier<? extends Shape> shape) {
        Supplier<String> state = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return "";
            }
            String first = MapText.subsidy(cols.get(0));
            for (Colony c : cols) {
                if (!MapText.subsidy(c).equals(first)) {
                    return Loc.get("ui", "empire.order.mixed");
                }
            }
            return first;
        };
        NodeVtable vt = GameControls.button(() -> Loc.get("ui", "panel.subsidy"), null, null);
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>(vt.announcements);
        parts.add(1, new NodeAnnouncement(state, true, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.stateText = state;
        // The new meaning is read back as the state change.
        W.painted(vt, owner, shape, owner::repaint);
        return W.hints(vt, () -> Hints.of().add("hint.enter", Loc.get("ui", "hint.act.next"))
                .add("hint.backslash", Loc.get("ui", "hint.act.reserve"))
                .add("hint.delete", Loc.get("ui", "hint.act.default")).lines());
    }

    /** The governed colonies among those shown (the coin's selection). */
    static List<Colony> governed(SystemViewer v) {
        List<Colony> out = new ArrayList<Colony>();
        for (Colony c : colonies(v)) {
            if (c.isGovernor()) {
                out.add(c);
            }
        }
        return out;
    }

    /** A painted button whose label is read back after its click. */
    /**
     * The governor button (the game draws "Governed" / "Ungoverned", or
     * "Governor" when the shown colonies differ), as a toggle named by the
     * game's word "Governor": checked, unchecked, or partly checked when the
     * shown colonies differ. Enter is the game's click.
     */
    static NodeVtable governor(SystemViewer v, Component owner, Supplier<? extends Shape> shape) {
        Supplier<String> state = () -> {
            boolean yes = false;
            boolean no = false;
            for (Colony c : colonies(v)) {
                if (c.isGovernor()) {
                    yes = true;
                } else {
                    no = true;
                }
            }
            return Loc.get("ui", yes && no ? "state.partly_checked" : yes ? "state.checked" : "state.unchecked");
        };
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TOGGLE;
        vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                new NodeAnnouncement(() -> W.t("GOVERNOR_IS_ON_AND_OFF_BUTTON"), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(state, true, AnnouncementKinds.VALUE)));
        vt.stateText = state;
        vt.searchText = () -> W.t("GOVERNOR_IS_ON_AND_OFF_BUTTON");
        return W.painted(vt, owner, shape, owner::repaint);
    }

    static NodeVtable painted(Supplier<String> label, Component owner, Supplier<? extends Shape> shape,
            List<String> hints) {
        NodeVtable vt = GameControls.button(label, null, null);
        W.painted(vt, owner, shape, () -> {
            owner.repaint();
            Speech.say(label.get());
        });
        if (hints != null && !hints.isEmpty()) {
            W.hints(vt, () -> hints);
        }
        return vt;
    }

    // One spending slider: its value and result as the bar paints them; Left/Right the wheel,
    // Enter the label's click (lock), Backslash its right click (order).
    private static NodeVtable slider(SystemViewer v, Component row, int cat) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        Supplier<String> label = () -> W.t(Colony.categoryName(cat));
        Supplier<String> value = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return "";
            }
            Colony c = cols.get(0);
            String pct = Loc.get("ui", "panel.percent", "pct", Math.round(c.pct(cat) * 100));
            String sub = MapText.spendingSubLine(c, cat);
            return sub == null ? pct : W.join(pct, sub);
        };
        Supplier<String> state = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return null;
            }
            Colony c = cols.get(0);
            List<String> s = new ArrayList<String>();
            if (c.locked(cat)) {
                s.add(Loc.get("ui", "state.locked"));
            }
            if (c.isUrged(cat)) {
                s.add(Loc.get("ui", "empire.urged"));
            } else if (c.hasOrder(cat)) {
                s.add(Loc.get("ui", "empire.ordered"));
            }
            return s.isEmpty() ? null : String.join(", ", s);
        };
        vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                new NodeAnnouncement(label, false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(value, true, AnnouncementKinds.VALUE),
                new NodeAnnouncement(state, true, AnnouncementKinds.STATE)));
        // The label click just made: its button (0 none) and whether the category was locked before it.
        final int[] clicked = new int[2];
        vt.stateText = () -> {
            String st = state.get();
            int button = clicked[0];
            boolean wasLocked = clicked[1] != 0;
            clicked[0] = 0;
            List<Colony> cols = colonies(v);
            if (button != 0 && !cols.isEmpty()) {
                // After Enter / Backslash: the lock or order it set, said either way (an order
                // given or cancelled can also lift the lock: said too).
                Colony c = cols.get(0);
                String said = value.get();
                if (!c.locked(cat) && (button == 1 || wasLocked)) {
                    said = W.join(said, Loc.get("ui", "empire.unlocked"));
                }
                said = W.join(said, st);
                if (button == 3 && !c.hasOrder(cat) && !c.isUrged(cat)) {
                    said = W.join(said, Loc.get("ui", "empire.no_order"));
                }
                return said;
            }
            return W.join(value.get(), st);
        };
        Supplier<Shape> labelBox = () -> W.field(row, "labelBox");
        Supplier<Shape> sliderBox = () -> W.field(row, "sliderBox");
        vt.onFocus = () -> W.hover(row, sliderBox.get());
        vt.onClick = (button, mods) -> {
            if (W.busy()) {
                return;
            }
            List<Colony> before = colonies(v);
            boolean wasLocked = !before.isEmpty() && before.get(0).locked(cat);
            if (W.click(row, labelBox.get(), button, mods)) {
                clicked[0] = button;
                clicked[1] = wasLocked ? 1 : 0;
                W.hover(row, sliderBox.get());
            }
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            if (W.busy()) {
                return;
            }
            List<Colony> cols = colonies(v);
            if (!cols.isEmpty() && !cols.get(0).canAdjust(cat)) {
                Speech.say(Loc.get("ui", cols.get(0).locked(cat) ? "panel.slider_locked" : "state.unavailable"));
                return;
            }
            for (int i = 0; i < (large ? 5 : 1); i++) {
                if (!GameControls.wheel(row, sliderBox.get(), -sign, 0, "spending slider")) {
                    return;
                }
            }
        };
        W.at(vt, row, () -> W.whole(row));
        W.hints(vt, () -> Hints.of().add("hint.enter", Loc.get("ui", "empire.lock"))
                .add("hint.backslash", Loc.get("ui", "empire.order")).lines());
        return vt;
    }

    // The result box beside a slider: clicks allocate what the category needs (smooth max; Shift smart max;
    // Ctrl refresh all), as its help says.
    private static NodeVtable result(SystemViewer v, Component row, int cat) {
        Supplier<String> text = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return "";
            }
            String r = cols.get(0).category(cat).upcomingResult()[0];
            return Loc.get("ui", "diplo.pair", "label", W.t(Colony.categoryName(cat)), "value",
                    r == null || r.isEmpty() ? GameText.blank() : r);
        };
        NodeVtable vt = GameControls.button(text, null, null);
        Supplier<Shape> box = () -> W.field(row, "resultBox");
        W.painted(vt, row, box, () -> Speech.say(text.get()));
        // The clicks of EmpireColonySpendingPane.commonResultBox, as the map's colony panel words them.
        return W.hints(vt, () -> Hints.of()
                .add("hint.enter", Loc.get("ui", "hint.act.smart_max"))
                .add("hint.backslash", Loc.get("ui", "hint.act.max_available"))
                .add("hint.delete", Loc.get("ui", "hint.act.alternate"))
                .add("hint.shift_enter", Loc.get("ui", "hint.act.only_needed"))
                .add("hint.ctrl_enter", Loc.get("ui", "hint.act.clear_others"))
                .add("hint.ctrl_shift_enter", Loc.get("ui", "hint.act.smart_max_no_refit")).lines());
    }

    // ---- MultiColonySpendingPane ----

    static void multiSpending(GraphBuilder b, Object prefix, SystemViewer v, Component pane) {
        if (pane == null) {
            return;
        }
        b.addItem(W.id(prefix, "m.governor"), governor(v, pane, () -> W.field(pane, "governorBox")));
        // Drawn while any shown colony is governed (MultiColonySpendingPane.drawCoinButton).
        if (!governed(v).isEmpty()) {
            b.addItem(W.id(prefix, "m.coin"), coin(v, pane, () -> W.field(pane, "coinBox")));
        }
        b.addItem(W.id(prefix, "m.options"), painted(() -> W.t("GOVERNOR_OPTIONS"), pane,
                () -> W.field(pane, "optionsBox"), Hints.of()
                        .add("hint.shift_enter", Loc.get("ui", "empire.options.governor"))
                        .add("hint.backslash", Loc.get("ui", "empire.options.special")).lines()));
        b.startRow(W.id(prefix, "m.cats"));
        for (int i = 0; i < 5; i++) {
            final int cat = i;
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TAB;
            vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                    new NodeAnnouncement(() -> W.t(Colony.categoryName(cat)), false, AnnouncementKinds.LABEL),
                    // Not live: Backslash says the new order itself (said once, not again by the watch).
                    new NodeAnnouncement(() -> orderText(v, cat), false, AnnouncementKinds.STATE)));
            vt.selected = () -> selectedCat(pane) == cat;
            Supplier<Shape> box = () -> W.field(pane, "catBox[" + cat + "]");
            Runnable select = () -> {
                if (selectedCat(pane) != cat) {
                    W.click(pane, box.get(), 1, 0);
                }
            };
            vt.onFocus = select;
            vt.onActivate = select;
            vt.onSecondary = () -> {
                if (!W.busy() && W.click(pane, box.get(), 3, 0)) {
                    String s = orderText(v, cat);
                    Speech.say(W.join(W.t(Colony.categoryName(cat)), s == null ? Loc.get("ui", "empire.no_order") : s));
                }
            };
            W.at(vt, pane, box);
            W.hints(vt, () -> Hints.of().add("hint.backslash", Loc.get("ui", "empire.order")).lines());
            b.addItem(W.id(prefix, "m.cat", cat), vt);
        }
        b.endRow();
        String[] boxes = {"spending0Box", "spending25Box", "spending50Box", "spending75Box", "spendingMaxBox"};
        String[] labels = {"PLANETS_SPENDING_0", "PLANETS_SPENDING_25", "PLANETS_SPENDING_50", "PLANETS_SPENDING_75",
                "PLANETS_SPENDING_MAX"};
        for (int i = 0; i < boxes.length; i++) {
            final int n = i;
            Supplier<String> label = () -> W.t(labels[n], W.t(Colony.categoryName(selectedCat(pane))));
            NodeVtable vt = GameControls.button(label, null, null);
            W.painted(vt, pane, () -> W.field(pane, boxes[n]), () -> Speech.say(spendingSummary(v, selectedCat(pane))));
            b.addItem(W.id(prefix, "m.level", i), vt);
        }
        selectionKeys(b, prefix, v, pane);
        b.addItem(W.id(prefix, "m.desc"), W.line(() -> {
            String d = W.t("FLEETS_ADJUST_SPENDING_DESC2");
            if (!Empire.thePlayer().ignoresPlanetEnvironment()) {
                d = d + " " + W.t("FLEETS_ADJUST_SPENDING_DESC3");
            }
            return d;
        }, pane, () -> null));
    }

    // The Planets screen's "Current Selection" keys (S, D, W, E, R for the five
    // categories, with Alt: Smart Max, Ctrl: Lock, Shift: Unlock; PlanetsUI.keyPressed),
    // which the pane draws no button for: controls for the selected category,
    // run by the game's own key handler. Named in the game's words (HK_SEL_E).
    private static final int[] CAT_KEYS = {KeyEvent.VK_S, KeyEvent.VK_D, KeyEvent.VK_W, KeyEvent.VK_E, KeyEvent.VK_R};

    private static void selectionKeys(GraphBuilder b, Object prefix, SystemViewer v, Component pane) {
        final rotp.ui.planets.PlanetsUI planets = (rotp.ui.planets.PlanetsUI) javax.swing.SwingUtilities
                .getAncestorOfClass(rotp.ui.planets.PlanetsUI.class, pane);
        if (planets == null) {
            return; // only the Planets screen has these keys
        }
        // "Spending to 100% / Smart Max / Lock / Unlock"
        final String[] words = W.t("HK_SEL_E").split("\\s*/\\s*");
        final String[] fallback = {null, "empire.multi.smart_max", "empire.multi.lock", "empire.multi.unlock"};
        final int[] mods = {0, InputEvent.ALT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, InputEvent.SHIFT_DOWN_MASK};
        for (int i = 1; i <= 3; i++) {
            final int n = i;
            Supplier<String> label = () -> {
                String w = words.length == 4 ? words[n].trim() : Loc.get("ui", fallback[n]);
                return Loc.get("ui", "diplo.pair", "label", w, "value", W.t(Colony.categoryName(selectedCat(pane))));
            };
            NodeVtable vt = GameControls.button(label, null, null);
            vt.onActivate = () -> {
                if (W.busy()) {
                    return;
                }
                int cat = selectedCat(pane);
                GameControls.key(planets, CAT_KEYS[cat], mods[n]);
                Speech.say(n == 1 ? spendingSummary(v, cat) : lockSummary(v, cat));
            };
            b.addItem(W.id(prefix, "m.key", i), vt);
        }
    }

    // Whether the shown colonies have the category locked: all, none or some.
    private static String lockSummary(SystemViewer v, int cat) {
        int locked = 0;
        int all = 0;
        for (Colony c : colonies(v)) {
            all++;
            if (c.locked(cat)) {
                locked++;
            }
        }
        String state = locked == all ? Loc.get("ui", "state.locked")
                : locked == 0 ? Loc.get("ui", "empire.unlocked")
                : Loc.get("ui", "empire.multi.locked_some", "n", locked, "count", all);
        return Loc.get("ui", "diplo.pair", "label", W.t(Colony.categoryName(cat)), "value", state);
    }

    static int selectedCat(Component pane) {
        Integer c = Reflect.get(pane, "selectedCat");
        return c == null ? 0 : c;
    }

    // The category button's colour (MultiColonySpendingPane.drawSpendingButton): pending orders.
    private static String orderText(SystemViewer v, int cat) {
        List<Colony> cols = colonies(v);
        boolean ordered = false;
        boolean notOrdered = false;
        boolean urged = false;
        boolean notUrged = false;
        for (Colony c : cols) {
            if (c.hasOrder(cat)) {
                ordered = true;
            } else {
                notOrdered = true;
            }
            if (c.isUrged(cat)) {
                urged = true;
            } else {
                notUrged = true;
            }
        }
        if ((ordered && notOrdered) || (urged && notUrged) || (urged && ordered)) {
            return Loc.get("ui", "empire.order.mixed");
        }
        if (urged) {
            return Loc.get("ui", "empire.urged");
        }
        if (ordered) {
            return Loc.get("ui", "empire.ordered");
        }
        return null;
    }

    /** After a spending change on several colonies: the category's spending, colony by colony. */
    static String spendingSummary(SystemViewer v, int cat) {
        List<String> parts = new ArrayList<String>();
        for (StarSystem s : shown(v)) {
            Colony c = s.colony();
            if (c != null) {
                parts.add(Loc.get("ui", "diplo.pair", "label", MapText.systemName(s), "value",
                        Loc.get("ui", "panel.percent", "pct", Math.round(c.pct(cat) * 100))));
            }
        }
        return Loc.get("ui", "diplo.pair", "label", W.t(Colony.categoryName(cat)), "value", String.join(", ", parts));
    }

    // ---- ColonyShipPane: the build queue ----

    // The design every listed colony builds, or null when they differ.
    private static rotp.model.ships.Design commonDesign(List<Colony> cols) {
        if (cols.isEmpty()) {
            return null;
        }
        rotp.model.ships.Design d = cols.get(0).shipyard().design();
        for (Colony c : cols) {
            if (c.shipyard().design() != d) {
                return null;
            }
        }
        return d;
    }

    // A design's name; the default design with the green icon PlanetsUI draws on it.
    private static String designName(rotp.model.ships.Design d) {
        return d.isDefaultDesign() ? Loc.get("ui", "design.with_default", "name", d.name()) : d.name();
    }

    static void ships(GraphBuilder b, Object prefix, SystemViewer v, Component pane) {
        if (pane == null) {
            return;
        }
        Supplier<String> design = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return "";
            }
            rotp.model.ships.Design d = commonDesign(cols);
            String line = d == null || d.scrapped() ? W.t("FLEETS_MULTIPLE_DESIGNS") : designName(d);
            if (cols.size() == 1) {
                int n = cols.get(0).shipyard().upcomingShipCount();
                if (n > 0) {
                    line = W.join(line, Loc.plural("ui", "empire.ships_expected", n));
                }
            }
            return line;
        };
        // The game's arrows (PlanetsUI's nextShipDesign), as a dropdown of the designs they reach.
        rotpa.module.game.DesignChoice.build(b, W.id(prefix, "ship.design"), design,
                GameControls.spot(pane, () -> W.field(pane, "shipNameBox"), () -> W.field(pane, "shipDesignBox"),
                        () -> W.field(pane, "prevDesign"), () -> W.field(pane, "nextDesign")),
                () -> GameControls.hover(pane, W.field(pane, "shipNameBox")),
                new rotpa.module.game.DesignChoice.Source() {
                    @Override
                    public rotp.model.ships.Design current() {
                        return commonDesign(colonies(v));
                    }

                    @Override
                    public rotp.model.ships.Design next(rotp.model.ships.Design d) {
                        Boolean gate = rotpa.module.game.Reflect.call(pane, "anyHaveStargate");
                        return Empire.thePlayer().shipLab().nextDesignFrom(d, gate != null && gate);
                    }

                    @Override
                    public boolean step() {
                        return !W.busy() && W.click(pane, W.field(pane, "nextDesign"), 1, 0);
                    }

                    @Override
                    public String name(rotp.model.ships.Design d) {
                        return designName(d);
                    }
                }, () -> rotpa.module.game.CycleChoice.onMany(design.get(), colonies(v).size(),
                        "choice.on_colonies")); // the pane switches every listed colony

        Supplier<String> limit = () -> {
            List<Colony> cols = colonies(v);
            if (cols.isEmpty()) {
                return "";
            }
            int lim = Integer.MAX_VALUE;
            for (Colony c : cols) {
                lim = Math.min(lim, c.shipyard().buildLimit());
            }
            return lim == 0 ? W.t("MAIN_COLONY_SHIPYARD_LIMIT_NONE") : String.valueOf(lim);
        };
        NodeVtable lvt = GameControls.slider(() -> W.t("MAIN_COLONY_SHIPYARD_LIMIT"), limit);
        W.painted(lvt, pane, () -> W.field(pane, "limitBox"), null);
        lvt.onAdjust = (sign, large) -> {
            if (!W.busy()) {
                W.click(pane, W.field(pane, sign > 0 ? "upArrow" : "downArrow"), 1,
                        large ? InputEvent.SHIFT_DOWN_MASK : 0);
            }
        };
        lvt.hotspot = GameControls.spot(pane, () -> W.field(pane, "limitBox"), () -> W.field(pane, "upArrow"),
                () -> W.field(pane, "downArrow"));
        W.hints(lvt, () -> Hints.of().add("hint.enter", Loc.get("ui", "empire.limit.reset"))
                .add("hint.shift_arrows", Loc.get("ui", "empire.limit.five")).lines());
        b.addItem(W.id(prefix, "ship.limit"), rotpa.module.game.Sliders.withEnds(lvt));
        if (pane.getClass().getSimpleName().equals("ColonyShipPane")) {
            b.addItem(W.id(prefix, "ship.take"), rotpa.module.game.Sliders.withEnds(take(v, pane)));
        }
    }

    // While Alt is held, the Planets screen's limit box shows and sets the governor's share of the
    // build ("Take: 100%", ColonyShipPane.drawShipCompletion): Alt+wheel 5 (Shift 20), Alt+click resets.
    // This slider stands for that Alt mode, as the design screen's governor counts do.
    private static NodeVtable take(SystemViewer v, Component pane) {
        Supplier<String> text = () -> {
            List<Colony> cols = colonies(v);
            return cols.isEmpty() ? "" : W.t("MAIN_COLONY_SHIPYARD_GOV_PCT_VAL", takePct(cols));
        };
        NodeVtable vt = GameControls.slider(() -> Loc.get("ui", "empire.take.label"), text);
        Supplier<Shape> box = () -> W.field(pane, "limitBox");
        vt.onFocus = () -> W.hover(pane, box.get());
        vt.onActivate = () -> {
            if (!W.busy()) {
                W.click(pane, box.get(), 1, InputEvent.ALT_DOWN_MASK); // the new value is read back as its state
            }
        };
        vt.onAdjust = (sign, large) -> {
            List<Colony> cols = colonies(v);
            if (W.busy() || cols.isEmpty()) {
                return;
            }
            int take = takePct(cols);
            int to = MapText.takeTarget(take, sign, large);
            if (to == take) {
                return; // at its end: the value is read again
            }
            if (Math.abs(to - take) == MapText.takeStep(large)) {
                GameControls.wheel(pane, box.get(), -sign,
                        InputEvent.ALT_DOWN_MASK | (large ? InputEvent.SHIFT_DOWN_MASK : 0), "build share");
            } else {
                // The game's step would come round to the other end (incrementGovBuildPct wraps
                // 100% to 10% and back): set the end it stops at instead, as that method sets a value.
                for (Colony c : cols) {
                    c.govShipBuildSparePct(100 - to);
                    c.governIfNeeded();
                }
                Component top = javax.swing.SwingUtilities.getRoot(pane);
                (top != null ? top : pane).repaint();
            }
        };
        W.at(vt, pane, box);
        return W.hints(vt, () -> Hints.of().add("hint.enter", Loc.get("ui", "hint.act.default"))
                .add("hint.shift_arrows", Loc.get("ui", "hint.act.step", "step", 20)).lines());
    }

    /** The governor's share of the build ("Take"), as the pane draws it: 100 less the least spare share. */
    public static int takePct(List<Colony> cols) {
        int spare = cols.get(0).govShipBuildSparePct();
        for (Colony c : cols) {
            spare = Math.min(spare, c.govShipBuildSparePct());
        }
        return 100 - spare;
    }

    // ---- ColonyTransferFunds ----

    static void transfer(GraphBuilder b, Object prefix, Component pane) {
        if (pane == null) {
            return;
        }
        // Title and detail drawn as text in the pane (where, found by the title).
        NodeVtable transferText = W.line(() -> W.join(W.t("PLANETS_COLONY_TRANSFER_TITLE"),
                W.t("PLANETS_COLONY_TRANSFER_DETAIL")));
        transferText.hotspot = rotpa.module.game.DrawnText.spot(() -> W.t("PLANETS_COLONY_TRANSFER_TITLE"));
        b.addItem(W.id(prefix, "transfer.text"), transferText);
        NodeVtable vt = GameControls.button(() -> W.t("PLANETS_COLONY_TRANSFER_BUTTON"), null, null);
        W.painted(vt, pane, () -> W.field(pane, "transferBox"), null);
        b.addItem(W.id(prefix, "transfer"), vt);
    }

    static final class GameText {
        private GameText() {
        }

        static String blank() {
            return Loc.get("ui", "empire.none");
        }
    }
}
