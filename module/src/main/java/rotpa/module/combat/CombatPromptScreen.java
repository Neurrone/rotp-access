package rotpa.module.combat;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.ai.player.ShipCaptainAdvisor;
import rotp.model.combat.CombatStack;
import rotp.model.combat.ShipCombatManager;
import rotp.model.empires.Empire;
import rotp.model.empires.ShipView;
import rotp.model.empires.SpyNetwork;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.IMapOverlay;
import rotp.ui.main.overlay.MapOverlayShipCombatPrompt;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The ship combat prompt (MapOverlayShipCombatPrompt, over the map, while
 * the turn waits for an answer): what is fighting where, as the prompt draws
 * it, then every choice. A choice runs through the overlay's own key handler
 * with the game's hotkey and the modifiers held, so Shift and Ctrl keep their
 * meaning (spare or target harmless colonies); the handler resumes the turn.
 * The answer is sent once per prompt: a second press finds the prompt gone.
 */
final class CombatPromptScreen extends AccessScreen {
    private Object answered;

    @Override
    public String key() {
        return "combat-prompt";
    }

    @Override
    public int layer() {
        return 40;
    }

    private static MapOverlayShipCombatPrompt overlay() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        if (!(p instanceof MainUI) || ui.glassPane() != null || p.glassPane() != null) {
            return null;
        }
        IMapOverlay o = ((MainUI) p).overlay();
        return o instanceof MapOverlayShipCombatPrompt ? (MapOverlayShipCombatPrompt) o : null;
    }

    private static ShipCombatManager mgr() {
        return Reflect.get(overlay(), "mgr");
    }

    @Override
    public boolean isActive() {
        MapOverlayShipCombatPrompt o = overlay();
        return o != null && o.drawSprites() && mgr() != null && mgr().results() != answered;
    }

    @Override
    public Object occasion() {
        ShipCombatManager m = mgr();
        return m == null ? null : m.results();
    }

    @Override
    public String screenName() {
        return prompt();
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    private static String title() {
        ShipCombatManager m = mgr();
        Empire ai = m.results().aiEmpire();
        if (ai == null) {
            return GameText.t("SHIP_COMBAT_TITLE_MONSTER_DESC", m.results().aiRaceName());
        }
        return ai.replaceTokens(GameText.t("SHIP_COMBAT_TITLE_DESC"), "alien");
    }

    private static String prompt() {
        ShipCombatManager m = mgr();
        Empire pl = Battle.player();
        StarSystem sys = m.system();
        return pl.sv.isScouted(sys.id) ? GameText.t("SHIP_COMBAT_TITLE_SYSTEM", pl.sv.name(sys.id))
                : GameText.t("SHIP_COMBAT_TITLE_UNSCOUTED");
    }

    @Override
    public void build(GraphBuilder b) {
        final MapOverlayShipCombatPrompt o = overlay();
        final ShipCombatManager m = mgr();
        if (o == null || m == null) {
            return;
        }
        b.beginStop("forces");
        text(b, "summary", () -> String.join(", ", summary()), this::summary);
        for (String line : planet()) {
            final String l = line;
            text(b, "planet:" + line, () -> l, null);
        }
        b.beginStop("choices");
        Empire attacker = m.results().attacker();
        boolean harmless = attacker != null && attacker.isPlayer();
        button(b, "enter", () -> GameText.t("SHIP_COMBAT_ENTER_BATTLE"), KeyEvent.VK_E, harmless, null, true,
                sprite(o, "battleButton"));
        button(b, "auto", () -> GameText.t("SHIP_COMBAT_AUTO_RESOLVE"), KeyEvent.VK_A, harmless, null, true,
                sprite(o, "resolveButton"));
        button(b, "smart", () -> GameText.t("SHIP_COMBAT_SMART_RESOLVE"), KeyEvent.VK_S, harmless,
                this::smartComments, true, sprite(o, "smartResolveButton"));
        if (m.playerCanRetreat()) {
            button(b, "retreat", () -> GameText.t("SHIP_COMBAT_RETREAT_ALL"), KeyEvent.VK_R, false, null, true,
                    sprite(o, "retreatButton"));
        }
        info(b, o);
        boolean scouted = Battle.player().sv.isScouted(m.system().id);
        // The empire flag (StartWarBattleSprite) is drawn for a scouted system: its hover says the
        // treaty, its click declares war where the rules allow it.
        if (scouted && m.results().aiEmpire() != null) {
            war(b, m, sprite(o, "warButton"));
        }
        if (scouted) {
            flag(b, m, sprite(o, "flagButton"));
        }
    }

    // Where the overlay drew one of its sprites, in the map panel's coordinates.
    private static rotpa.module.game.Hotspot sprite(MapOverlayShipCombatPrompt o, String field) {
        RotPUI ui = RotPUI.instance();
        java.awt.Component map = ui.selectedPanel() instanceof MainUI ? ((MainUI) ui.selectedPanel()).map() : null;
        return new rotpa.module.game.Hotspot(map, () -> {
            rotp.ui.sprites.MapSprite s = Reflect.get(o, field);
            return s == null ? null : new java.awt.Rectangle(s.getBox());
        });
    }

    private void war(GraphBuilder b, final ShipCombatManager m, rotpa.module.game.Hotspot spot) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        Supplier<String> treaty = () -> Battle.player().viewForEmpire(m.results().aiEmpire()).embassy().treatyStatus();
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> Loc.get("ui", "combat.prompt.war"), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(treaty, AnnouncementKinds.VALUE),
                NodeAnnouncement.kinded(() -> canStartWar(m) ? null : Loc.get("ui", "state.unavailable"),
                        AnnouncementKinds.ENABLED));
        vt.hotspot = spot;
        vt.stateText = treaty;
        vt.onActivate = () -> {
            if (!canStartWar(m)) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            press(KeyEvent.VK_W, 0, false);
        };
        b.addItem(ControlId.structural(CompositeKey.of("combat-prompt", "war")), vt);
    }

    private static boolean canStartWar(ShipCombatManager m) {
        Empire alien = m.results().aiEmpire();
        Empire pl = Battle.player();
        return alien != null && !pl.atWarWith(alien.id)
                && RotPUI.instance().options().canStartWar(pl, alien);
    }

    // The year, the title, the prompt, and the forces on both sides (counts by hull size, as drawn).
    private List<String> summary() {
        ShipCombatManager m = mgr();
        Empire pl = Battle.player();
        List<String> out = new ArrayList<String>();
        out.add(title());
        out.add(prompt());
        out.add(RotPUI.instance().displayYearOrTurn().replaceAll("\\s+", " ").trim());
        Map<String, Integer> mine = new LinkedHashMap<String, Integer>();
        Map<String, Integer> theirs = new LinkedHashMap<String, Integer>();
        for (CombatStack st : m.activeStacks()) {
            Map<String, Integer> side = st.empire() == pl ? mine : theirs;
            if (st.isShip()) {
                side.merge(st.design().sizeDesc(), st.num, Integer::sum);
            } else if (st.isColony() && st.isArmed()) {
                side.put(GameText.t("MAIN_COLONY_BASES"), st.num);
            }
        }
        out.add(Loc.get("ui", "combat.prompt.yours", "forces", forces(mine)));
        out.add(Loc.get("ui", "combat.prompt.theirs", "side", m.results().aiRaceName(), "forces", forces(theirs)));
        return out;
    }

    private static String forces(Map<String, Integer> sizes) {
        if (sizes.isEmpty()) {
            return Loc.get("ui", "combat.prompt.none");
        }
        List<String> parts = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : sizes.entrySet()) {
            parts.add(e.getValue() + " " + e.getKey());
        }
        return String.join(", ", parts);
    }

    // The planet lines the prompt draws for a scouted system (paintOverMap), top to bottom.
    private static List<String> planet() {
        ShipCombatManager m = mgr();
        Empire pl = Battle.player();
        StarSystem sys = m.system();
        List<String> out = new ArrayList<String>();
        if (!pl.sv.isScouted(sys.id)) {
            return out;
        }
        out.add(pl.sv.name(sys.id));
        out.add(sys.planet().type().isAsteroids() ? GameText.t("MAIN_SCOUT_NO_PLANET")
                : GameText.t("MAIN_SCOUT_TYPE", GameText.t(sys.planet().type().key()),
                        String.valueOf((int) sys.planet().maxSize())).replaceAll("\\s+", " "));
        if (pl.isEnvironmentHostile(sys)) {
            out.add(GameText.t("MAIN_SCOUT_HOSTILE_DESC"));
        } else if (pl.isEnvironmentFertile(sys)) {
            out.add(GameText.t("MAIN_SCOUT_FERTILE_DESC"));
        } else if (pl.isEnvironmentGaia(sys)) {
            out.add(GameText.t("MAIN_SCOUT_GAIA_DESC"));
        }
        if (pl.sv.isOrionArtifact(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_ANCIENTS_DESC"));
        } else if (pl.sv.isArtifact(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_ARTIFACTS_DESC"));
        }
        if (pl.sv.isUltraPoor(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_ULTRA_POOR_DESC"));
        } else if (pl.sv.isPoor(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_POOR_DESC"));
        } else if (pl.sv.isRich(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_RICH_DESC"));
        } else if (pl.sv.isUltraRich(sys.id)) {
            out.add(GameText.t("MAIN_SCOUT_ULTRA_RICH_DESC"));
        }
        return out;
    }

    // What the Smart-Resolve button's hover box says when the fleet would retreat at once.
    private List<String> smartComments() {
        ShipCaptainAdvisor advisor = Reflect.get(overlay(), "advisor");
        List<String> out = new ArrayList<String>();
        if (advisor == null || !advisor.playerShouldRetreat()) {
            return out;
        }
        Empire pl = Battle.player();
        out.add(pl.text("SHIP_COMBAT_SMART_RETREAT"));
        if (advisor.notAnEnemyColony()) {
            out.add(pl.text("SHIP_COMBAT_NOT_ENEMY_COLONY"));
        }
        if (advisor.isCivilFleet()) {
            out.add(pl.text("SHIP_COMBAT_DEFENSELESS_FLEET"));
        } else if (advisor.facingOverwhelmingForce()) {
            out.add(pl.text("SHIP_COMBAT_FLEET_WILL_LOOSE"));
        } else if (advisor.fleetWantToFight() && advisor.playerCanDeclareWar()) {
            out.add(pl.text("SHIP_COMBAT_WE_CAN_WIN"));
            out.add(pl.text("SHIP_COMBAT_HOW_TO_START_WAR"));
        }
        return out;
    }

    private static void text(GraphBuilder b, String id, Supplier<String> label, Supplier<List<String>> lines) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        vt.details = lines;
        b.addItem(ControlId.structural(CompositeKey.of("combat-prompt", id)), vt);
    }

    // A choice: the game's hotkey sent to the overlay with the modifiers held.
    private void button(GraphBuilder b, String id, Supplier<String> label, final int code, boolean harmless,
            final Supplier<List<String>> comments, final boolean answers, rotpa.module.game.Hotspot spot) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        final Supplier<List<String>> lines = () -> {
            List<String> out = new ArrayList<String>();
            if (comments != null) {
                out.addAll(comments.get());
            }
            if (harmless) {
                out.addAll(Hints.of().add("hint.shift_enter", Loc.get("ui", "combat.hint.spare_harmless"))
                        .add("hint.ctrl_enter", Loc.get("ui", "combat.hint.target_harmless")).lines());
            }
            return out;
        };
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(() -> String.join(". ", lines.get()), Hints.KIND));
        vt.details = lines;
        vt.hotspot = spot;
        vt.onClick = (button, mods) -> {
            if (button != 1) {
                return;
            }
            press(code, mods, answers);
        };
        b.addItem(ControlId.structural(CompositeKey.of("combat-prompt", id)), vt);
    }

    private void press(int code, int mods, boolean answers) {
        MapOverlayShipCombatPrompt o = overlay();
        ShipCombatManager m = mgr();
        if (o == null || m == null || m.results() == answered) {
            return; // already answered: the turn resumes once
        }
        if (answers) {
            answered = m.results();
        }
        o.handleKeyPress(new KeyEvent(RotPUI.instance(), KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
                mods & (InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK), code, KeyEvent.CHAR_UNDEFINED));
        if (code == KeyEvent.VK_W) {
            Speech.say(Battle.player().atWarWith(m.results().aiEmpire().id)
                    ? Battle.player().viewForEmpire(m.results().aiEmpire()).embassy().treatyStatus()
                    : Loc.get("ui", "state.unavailable"));
        }
    }

    // H / I: the game's fleet information panes, cycled: theirs, yours, off. Their content is read here.
    private void info(GraphBuilder b, final MapOverlayShipCombatPrompt o) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        Supplier<String> state = () -> {
            Integer show = Reflect.get(o, "showInfo");
            int s = show == null ? 0 : show;
            return Loc.get("ui", s == 1 ? "combat.prompt.info_theirs" : s == 2 ? "combat.prompt.info_yours"
                    : "combat.prompt.info_off");
        };
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> Loc.get("ui", "combat.prompt.info"), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(state, AnnouncementKinds.VALUE));
        vt.details = () -> infoLines(o);
        vt.stateText = state;
        vt.onActivate = () -> o.handleKeyPress(new KeyEvent(RotPUI.instance(), KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_H, KeyEvent.CHAR_UNDEFINED));
        b.addItem(ControlId.structural(CompositeKey.of("combat-prompt", "info")), vt);
    }

    // The designs the shown pane draws, each with what the player's view of it reveals.
    private static List<String> infoLines(MapOverlayShipCombatPrompt o) {
        List<String> out = new ArrayList<String>();
        Integer show = Reflect.get(o, "showInfo");
        ShipCombatManager m = mgr();
        Empire pl = Battle.player();
        if (show == null || show == 0 || m == null) {
            return out;
        }
        SpyNetwork spies = null;
        // The empire panel above the designs (RacesMilitaryUI.paintAlienData /
        // paintPlayerData): ships by hull size, the report's age, the defences.
        Empire shown = null;
        if (show == 1 && !m.results().isMonsterAttack()) {
            Empire alien = m.results().attacker() == pl ? m.results().defender() : m.results().attacker();
            spies = pl.viewForEmpire(alien).spies();
            shown = alien;
        } else if (show == 2) {
            shown = pl;
        }
        if (shown != null) {
            out.add(GameText.t("RACES_MILITARY_SUBTITLE"));
            out.addAll(rotpa.module.diplo.RacesMilitaryTab.sizes(shown));
            if (shown != pl) {
                SpyNetwork.FleetView fv = spies.fleetView();
                int age = fv.reportAge();
                out.add(fv.noReport() ? GameText.t("RACES_MILITARY_REPORT_NONE")
                        : age == 0 ? GameText.t("RACES_MILITARY_REPORT_CURRENT")
                        : GameText.t("RACES_MILITARY_REPORT_OLD", String.valueOf(age)));
            }
            out.addAll(rotpa.module.diplo.RacesMilitaryTab.defense(shown));
        }
        for (CombatStack st : m.activeStacks()) {
            boolean theirs = st.empire() != pl;
            if ((show == 1) != theirs || !(st.isShip() || (show == 1 && st.isMonster()))) {
                continue;
            }
            ShipView view = spies != null ? spies.shipViewFor(st.design()) : st.empire().shipViewFor(st.design());
            if (view == null) {
                continue;
            }
            out.add(designLine(view, st.num));
        }
        return out;
    }

    // One row of the pane (RacesMilitaryUI.drawShipDesign): count and name, the tactical
    // figures the view has scanned ("??" otherwise), weapons, special devices.
    private static String designLine(ShipView view, int num) {
        rotp.model.ships.ShipDesign d = view.design();
        Empire emp = d.empire();
        String unk = GameText.t("RACES_MILITARY_UNSCANNED");
        List<String> parts = new ArrayList<String>();
        parts.add(Loc.get("ui", "combat.prompt.design", "count", num, "name", view.reportingName()));
        parts.add(mil("RACES_MILITARY_HULL", ShipView.sizeKnown() ? d.sizeDesc() : unk));
        parts.add(mil("RACES_MILITARY_ARMOR", view.armorKnown() ? String.valueOf((int) d.hits()) : unk));
        parts.add(mil("RACES_MILITARY_SHIELD", view.shieldKnown() ? String.valueOf((int) d.shieldLevel()) : unk));
        parts.add(mil("RACES_MILITARY_TRAVEL_SPEED", ShipView.warpSpeedKnown() ? String.valueOf(d.warpSpeed()) : unk));
        parts.add(mil("RACES_MILITARY_ATTACK_LEVEL", view.computerKnown()
                ? String.valueOf((int) d.attackLevel() + emp.shipAttackBonus()) : unk));
        parts.add(mil("RACES_MILITARY_MISSILE_DEFENSE", view.maneuverKnown()
                ? String.valueOf(d.missileDefense() + emp.shipDefenseBonus()) : unk));
        parts.add(mil("RACES_MILITARY_BEAM_DEFENSE", view.maneuverKnown()
                ? String.valueOf(d.beamDefense() + emp.shipDefenseBonus()) : unk));
        parts.add(mil("RACES_MILITARY_COMBAT_SPEED", view.maneuverKnown() ? String.valueOf(d.combatSpeed()) : unk));
        boolean scanned = false;
        List<String> weapons = new ArrayList<String>();
        for (int i = 0; i < rotp.model.ships.ShipDesign.maxWeapons(); i++) {
            scanned = scanned || view.weaponKnown(i);
            if (view.weaponKnown(i) && view.hasWeapon(i)) {
                weapons.add(GameText.t("RACES_MILITARY_WEAPON_CNT", String.valueOf(d.wpnCount(i)),
                        d.weapon(i).name()));
            }
        }
        parts.add(!scanned ? GameText.t("RACES_MILITARY_UNSCANNED_LONG")
                : weapons.isEmpty() ? GameText.t("RACES_MILITARY_NO_WEAPONS") : String.join(", ", weapons));
        List<String> specials = new ArrayList<String>();
        for (int i = 0; i < d.maxSpecials(); i++) {
            if (view.specialKnown(i) && view.hasSpecial(i)) {
                specials.add(d.special(i).name());
            } else if (i == 0) {
                specials.add(GameText.t(view.specialKnown(0) ? "RACES_MILITARY_NO_SPECIALS"
                        : "RACES_MILITARY_UNSCANNED_LONG"));
                break;
            }
        }
        parts.add(String.join(", ", specials));
        return String.join(", ", parts);
    }

    // The system's flag colour(s) as the flag shows it, by the game's colour names.
    private static String flagText(StarSystem sys) {
        List<String> f = rotpa.module.map.MapText.flags(sys);
        return f.isEmpty() ? Loc.get("ui", "empire.flag.none") : String.join(", ", f);
    }

    private static String mil(String key, String value) {
        return Loc.get("ui", "combat.labelled", "label", GameText.t(key), "value", value);
    }

    // F / Shift+F / Home / Alt+Home: the system's flag colour, as on the prompt's flag.
    private void flag(GraphBuilder b, final ShipCombatManager m, rotpa.module.game.Hotspot spot) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        Supplier<List<String>> hints = () -> Hints.of()
                .add("hint.shift_enter", Loc.get("ui", "combat.prompt.flag_back"))
                .add("hint.ctrl_enter", Loc.get("ui", "combat.prompt.flag_auto")).lines();
        vt.announcements = Arrays.asList(
                NodeAnnouncement.kinded(() -> Loc.get("ui", "combat.prompt.flag"), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        vt.details = hints;
        vt.hotspot = spot;
        vt.onClick = (button, mods) -> {
            MapOverlayShipCombatPrompt o = overlay();
            if (o == null) {
                return;
            }
            boolean ctrl = (mods & InputEvent.CTRL_DOWN_MASK) != 0;
            int code = ctrl ? KeyEvent.VK_HOME : KeyEvent.VK_F;
            int pass = ctrl ? 0 : mods & InputEvent.SHIFT_DOWN_MASK;
            o.handleKeyPress(new KeyEvent(RotPUI.instance(), KeyEvent.KEY_PRESSED, System.currentTimeMillis(), pass,
                    code, KeyEvent.CHAR_UNDEFINED));
            Speech.say(flagText(m.system()));
        };
        vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
        vt.announcements.add(1, NodeAnnouncement.kinded(() -> flagText(m.system()), AnnouncementKinds.VALUE));
        b.addItem(ControlId.structural(CompositeKey.of("combat-prompt", "flag")), vt);
    }
}
