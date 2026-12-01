package rotpa.module.diplo;

import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.empires.ShipView;
import rotp.model.empires.SpyNetwork;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.model.tech.TechTree;
import rotp.ui.BasePanel;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The Races screen's Military tab (RacesMilitaryUI): the fleet by hull size
 * (another empire's from the last spy report, with its age), the defence
 * technologies, the player's default maximum missile bases (stepped with the
 * game's arrows: Shift and Ctrl as the game's clicks), and every ship design
 * known, with what the game shows of each (unscanned parts say so). A design
 * row opens the game's rename dialog, as a click on its name does.
 */
public final class RacesMilitaryTab {
    private final RacesScreen screen;

    RacesMilitaryTab(RacesScreen screen) {
        this.screen = screen;
    }

    private BasePanel panel() {
        return screen.militaryPanel();
    }

    void build(GraphBuilder b) {
        Empire emp = screen.selected();
        Empire pl = Game.player();
        Decl.section(b, "mil-fleet", () -> screen.selected().replaceTokens(Game.t("RACES_MILITARY_TITLE"), "alien"));
        Decl.line(b, "mil-subtitle", () -> Game.t("RACES_MILITARY_SUBTITLE"));
        Decl.lines(b, "mil-sizes", () -> sizes(screen.selected()));
        if (!emp.isPlayer()) {
            Decl.line(b, "mil-report", () -> {
                SpyNetwork.FleetView fv = Game.player().viewForEmpire(screen.selected().id).spies().fleetView();
                int age = fv.reportAge();
                return fv.noReport() ? Game.t("RACES_MILITARY_REPORT_NONE")
                        : age == 0 ? Game.t("RACES_MILITARY_REPORT_CURRENT")
                        : Game.t("RACES_MILITARY_REPORT_OLD", age);
            });
        }
        Decl.end(b);

        Decl.section(b, "mil-defense", () -> Game.t("RACES_MILITARY_DEFENSE"));
        Decl.lines(b, "mil-def", () -> defense(screen.selected()));
        if (emp.isPlayer()) {
            NodeVtable bases = Ctl.stepper(() -> Game.t("RACES_MILITARY_DEF_MISSILE_MAX"),
                    () -> String.valueOf(pl.defaultMaxBases()),
                    (sign, large) -> Ctl.click(panel(),
                            () -> Reflect.get(panel(), sign > 0 ? "maxBasesIncr" : "maxBasesDecr"), 1,
                            large ? InputEvent.SHIFT_DOWN_MASK : 0));
            Ctl.atFields(bases, this::panel, "maxBasesDecr", "maxBasesIncr", "maxBasesBox");
            rotpa.module.game.Sliders.withEnds(bases); // Home/End: 0 / the most
            Decl.item(b, "mil-bases", Ctl.hinted(bases, () -> Hints.of()
                    .add("races.hint.shift_arrows", Loc.get("ui", "races.hint.step5")).lines()));
        }
        Decl.end(b);

        // The listing's column titles (drawShipDesignTitle) head the designs.
        Decl.section(b, "mil-designs", () -> String.join(", ", Game.t("RACES_MILITARY_TACTICAL"),
                Game.t("RACES_MILITARY_WEAPONS"), Game.t("RACES_MILITARY_SPECIALS")));
        List<ShipView> ships = ships(emp);
        if (ships.isEmpty()) {
            Decl.line(b, "mil-none", () -> Game.t("RACES_MILITARY_NO_SHIPS"));
        }
        for (final ShipView view : ships) {
            final ShipDesign d = view.design();
            NodeVtable vt = Ctl.button(() -> designHead(view), null, () -> rename(d));
            vt.details = () -> designLines(view);
            vt.announcements = new ArrayList<rotpa.core.graph.NodeAnnouncement>(vt.announcements);
            vt.announcements.add(rotpa.core.graph.NodeAnnouncement.kinded(
                    () -> String.join(", ", designLines(view)), rotpa.core.graph.AnnouncementKinds.VALUE));
            final int index = ships.indexOf(view);
            final int count = ships.size();
            vt.onFocus = () -> Scroll.fields(this::panel, "shipY", "shipYMax").to(index, count);
            Ctl.atFields(vt, this::panel, "shipListBox");
            b.addItem(ControlId.referenced(view, CompositeKey.of("mil", "design", System.identityHashCode(d))), vt);
        }
        Decl.end(b);
    }

    // RacesMilitaryUI.ships(): the player's design history, or the spy report's.
    private List<ShipView> ships(Empire emp) {
        List<ShipView> list = Reflect.call(panel(), "ships");
        return list == null ? new ArrayList<ShipView>() : new ArrayList<ShipView>(list);
    }

    private void rename(ShipDesign d) {
        if (Invoke.call(panel(), "openRenameDialog", new Class<?>[] {ShipDesign.class}, d)) {
            return;
        }
        Speech.say(Loc.get("ui", "state.unavailable"));
    }

    public static List<String> sizes(Empire emp) {
        List<String> out = new ArrayList<String>();
        String[] keys = {"RACES_MILITARY_SMALL", "RACES_MILITARY_MEDIUM", "RACES_MILITARY_LARGE",
                "RACES_MILITARY_HUGE"};
        int[] sizes = {ShipDesign.SMALL, ShipDesign.MEDIUM, ShipDesign.LARGE, ShipDesign.HUGE};
        if (emp.isPlayer()) {
            for (int i = 0; i < 4; i++) {
                out.add(Ctl.join(Game.t(keys[i]), String.valueOf(Game.player().shipCount(sizes[i]))));
            }
            return out;
        }
        SpyNetwork.FleetView fv = Game.player().viewForEmpire(emp.id).spies().fleetView();
        int[] counts = {fv.small(), fv.medium(), fv.large(), fv.huge()};
        for (int i = 0; i < 4; i++) {
            out.add(fv.noReport() ? Game.t(keys[i]) : Ctl.join(Game.t(keys[i]), String.valueOf(counts[i])));
        }
        return out;
    }

    public static List<String> defense(Empire emp) {
        TechTree tech;
        if (emp.isPlayer()) {
            tech = Game.player().tech();
        } else {
            EmpireView v = Game.player().viewForEmpire(emp.id);
            tech = v.spies().tech();
        }
        List<String> out = new ArrayList<String>();
        int lvl = tech.topPlanetaryShieldTech() == null ? 0 : tech.topPlanetaryShieldTech().damage;
        out.add(Ctl.join(Game.t("RACES_MILITARY_DEF_PLANET_SHIELD"),
                lvl > 0 ? String.valueOf(lvl) : Game.t("RACES_MILITARY_NO_SHIELD")));
        lvl = tech.topDeflectorShieldTech() == null ? 0 : tech.topDeflectorShieldTech().damage;
        out.add(Ctl.join(Game.t("RACES_MILITARY_DEF_DEFL_SHIELD"),
                lvl > 0 ? String.valueOf(lvl) : Game.t("RACES_MILITARY_NO_SHIELD")));
        out.add(Ctl.join(Game.t("RACES_MILITARY_DEF_ARMOR"),
                tech.topArmorTech() == null ? "" : tech.topArmorTech().shortName()));
        out.add(Ctl.join(Game.t("RACES_MILITARY_DEF_MISSILE"),
                tech.topBaseMissileTech() == null ? "" : tech.topBaseMissileTech().name()));
        out.add(Ctl.join(Game.t("RACES_MILITARY_TROOP_BONUS"), "+" + (int) tech.troopCombatAdj(false)));
        return out;
    }

    // RacesMilitaryUI.drawShipNameAndIcon: the name (when the game can tell
    // designs apart) and the status.
    private static String designHead(ShipView view) {
        ShipDesign d = view.design();
        String name = ShipView.canDistinguishFromOtherDesigns() ? view.reportingName() : "";
        String status;
        if (view.empire().isPlayer()) {
            status = Game.t(d.scrapped() ? "RACES_MILITARY_INACTIVE" : "RACES_MILITARY_ACTIVE");
        } else {
            int age = GameSession.instance().galaxy().currentYear() - view.lastViewDate();
            status = age < 1 ? Game.t("RACES_MILITARY_ACTIVE")
                    : Game.t("RACES_MILITARY_LAST_SEEN") + " " + Game.t("RACES_MILITARY_SCAN_AGE", age);
        }
        String head = name.isEmpty() ? status : Ctl.join(name, status);
        if (view.empire().isPlayer() && d.active() && d.isDefaultDesign()) {
            head = Ctl.join(head, Loc.get("ui", "design.default")); // the green icon RacesMilitaryUI draws
        }
        return head;
    }

    // The design's tactical columns, weapons and specials.
    private static List<String> designLines(ShipView view) {
        ShipDesign d = view.design();
        String unk = Game.t("RACES_MILITARY_UNSCANNED");
        List<String> out = new ArrayList<String>();
        out.add(Ctl.join(Game.t("RACES_MILITARY_HULL"), ShipView.sizeKnown() ? d.sizeDesc() : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_ARMOR"), view.armorKnown() ? String.valueOf((int) d.hits()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_SHIELD"),
                view.shieldKnown() ? String.valueOf((int) d.shieldLevel()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_TRAVEL_SPEED"),
                ShipView.warpSpeedKnown() ? String.valueOf(d.warpSpeed()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_ATTACK_LEVEL"), view.computerKnown()
                ? String.valueOf((int) d.attackLevel() + d.empire().shipAttackBonus()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_MISSILE_DEFENSE"), view.maneuverKnown()
                ? String.valueOf(d.missileDefense() + d.empire().shipDefenseBonus()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_BEAM_DEFENSE"), view.maneuverKnown()
                ? String.valueOf(d.beamDefense() + d.empire().shipDefenseBonus()) : unk));
        out.add(Ctl.join(Game.t("RACES_MILITARY_COMBAT_SPEED"),
                view.maneuverKnown() ? String.valueOf(d.combatSpeed()) : unk));
        boolean scanned = false;
        int total = 0;
        for (int i = 0; i < ShipDesign.maxWeapons(); i++) {
            scanned = scanned || view.weaponKnown(i);
            total += d.wpnCount(i);
        }
        if (!scanned) {
            out.add(Ctl.join(Game.t("RACES_MILITARY_WEAPONS"), Game.t("RACES_MILITARY_UNSCANNED_LONG")));
        } else if (total == 0) {
            out.add(Ctl.join(Game.t("RACES_MILITARY_WEAPONS"), Game.t("RACES_MILITARY_NO_WEAPONS")));
        } else {
            for (int i = 0; i < ShipDesign.maxWeapons(); i++) {
                if (view.weaponKnown(i) && view.hasWeapon(i)) {
                    out.add(Game.t("RACES_MILITARY_WEAPON_CNT", d.wpnCount(i), d.weapon(i).name()));
                }
            }
        }
        for (int i = 0; i < d.maxSpecials(); i++) {
            if (view.specialKnown(i)) {
                if (view.hasSpecial(i)) {
                    out.add(d.special(i).name());
                } else if (i == 0) {
                    out.add(Ctl.join(Game.t("RACES_MILITARY_SPECIALS"), Game.t("RACES_MILITARY_NO_SPECIALS")));
                }
            } else if (i == 0) {
                out.add(Ctl.join(Game.t("RACES_MILITARY_SPECIALS"), Game.t("RACES_MILITARY_UNSCANNED_LONG")));
            }
        }
        return out;
    }
}
