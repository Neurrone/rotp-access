package rotpa.module.design;

import java.util.ArrayList;
import java.util.List;

import rotp.model.game.GameSession;
import rotp.model.ships.ShipComponent;
import rotp.model.ships.ShipDesign;
import rotp.model.ships.ShipWeapon;
import rotp.ui.RotPUI;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;

/**
 * The design screen's numbers, recomputed from the same model calls its
 * paint code makes (DesignUI.drawSummaryInfo, drawEngineInfo and the
 * component rows), each with the label the screen draws beside it.
 */
final class DesignText {
    private DesignText() {
    }

    private static String pair(String labelKey, String value) {
        return Loc.get("ui", "design.pair", "label", GameText.t(labelKey), "value", value);
    }

    private static String fmt(float v, int n) {
        return RotPUI.instance().fmt(v, n);
    }

    // DesignUI.valueFmt
    private static String valueFmt(float v) {
        return v >= 1000 ? fmt(v, 0) : fmt(v, 1);
    }

    static String range(ShipDesign des) {
        return GameSession.instance().galaxy().player().tech().topFuelRangeTech().unlimited
                ? GameText.t("SHIP_DESIGN_RANGE_UNLIMITED") : GameText.t("SHIP_DESIGN_RANGE_VALUE", des.rangeStr());
    }

    static String speed(ShipDesign des) {
        return GameText.t("SHIP_DESIGN_SPEED_VALUE", String.valueOf((int) des.warpSpeed()));
    }

    static String cost(ShipDesign des) {
        des.recalculateCost(); // as the paint does before reading it
        return GameText.t("SHIP_DESIGN_COST_VALUE", String.valueOf(des.cost()));
    }

    static String available(ShipDesign des) {
        return String.valueOf((int) Math.floor(des.availableSpace()));
    }

    static String hits(ShipDesign des) {
        return GameSession.instance().options().prefShipSizeImpacts() ? fmt(des.hits(), 1)
                : String.valueOf((int) des.hits());
    }

    static String missileDefense(ShipDesign des) {
        return String.valueOf(des.missileDefense() + des.empire().shipDefenseBonus());
    }

    static String beamDefense(ShipDesign des) {
        return String.valueOf(des.beamDefense() + des.empire().shipDefenseBonus());
    }

    static String attack(ShipDesign des) {
        return String.valueOf((int) (des.attackLevel() + des.empire().shipAttackBonus()));
    }

    /** The running totals re-spoken after each change: space left, cost, speeds, attack and defences. */
    static String totals(ShipDesign des) {
        List<String> parts = new ArrayList<String>();
        parts.add(pair("SHIP_DESIGN_AVAIL_SPACE_LABEL", available(des)));
        parts.add(pair("SHIP_DESIGN_COST_LABEL", cost(des)));
        parts.add(pair("SHIP_DESIGN_SPEED_LABEL", speed(des)));
        parts.add(pair("SHIP_DESIGN_COMBAT_SPEED_LABEL", String.valueOf(des.combatSpeed())));
        parts.add(pair("SHIP_DESIGN_ATTACK_LEVEL_LABEL", attack(des)));
        parts.add(pair("SHIP_DESIGN_BEAM_DEF_LABEL", beamDefense(des)));
        parts.add(pair("SHIP_DESIGN_MISSILE_DEF_LABEL", missileDefense(des)));
        return String.join(", ", parts);
    }

    /** The summary box (left column, then combat stats), one line each. */
    static List<String> stats(ShipDesign des) {
        List<String> lines = new ArrayList<String>();
        lines.add(pair("SHIP_DESIGN_RANGE_LABEL", range(des)));
        lines.add(pair("SHIP_DESIGN_SPEED_LABEL", speed(des)));
        lines.add(pair("SHIP_DESIGN_COST_LABEL", cost(des)));
        lines.add(pair("SHIP_DESIGN_TOTAL_SPACE_LABEL", String.valueOf((int) des.spaceUsed())));
        lines.add(pair("SHIP_DESIGN_AVAIL_SPACE_LABEL", available(des)));
        lines.add(pair("SHIP_DESIGN_HIT_POINTS_LABEL", hits(des)));
        lines.add(pair("SHIP_DESIGN_MISSILE_DEF_LABEL", missileDefense(des)));
        lines.add(pair("SHIP_DESIGN_BEAM_DEF_LABEL", beamDefense(des)));
        lines.add(pair("SHIP_DESIGN_ATTACK_LEVEL_LABEL", attack(des)));
        lines.add(pair("SHIP_DESIGN_COMBAT_SPEED_LABEL", String.valueOf(des.combatSpeed())));
        return lines;
    }

    /** The engines panel (DesignUI.drawEngineInfo). */
    static List<String> engines(ShipDesign des) {
        List<String> lines = new ArrayList<String>();
        float required = des.enginesRequired();
        float size = des.engine().size(des);
        float power = des.engine().powerOutput();
        float cost = des.engine().cost(des);
        lines.add(pair("SHIP_DESIGN_ENGINE_TYPE", des.engine().name()));
        lines.add(pair("SHIP_DESIGN_ENGINE_SPEED", speed(des)));
        lines.add(pair("SHIP_DESIGN_ENGINE_COST1", fmt(cost, 1)));
        lines.add(pair("SHIP_DESIGN_ENGINE_SIZE1", fmt(size, 1)));
        lines.add(pair("SHIP_DESIGN_ENGINE_POWER1", fmt(power, 1)));
        lines.add(pair("SHIP_DESIGN_POWER_REQUIREMENTS", fmt(required * power, 1)));
        lines.add(pair("SHIP_DESIGN_ENGINES_REQUIRED", fmt(required, 1)));
        lines.add(pair("SHIP_DESIGN_ENGINES_SIZE", String.valueOf((int) (required * size))));
        lines.add(pair("SHIP_DESIGN_ENGINES_COST", String.valueOf((int) (required * cost))));
        return lines;
    }

    /** A component's name as its row draws it ("None" for an empty one). */
    static String name(ShipComponent c) {
        String n = c == null ? "" : c.name();
        return n == null || n.isEmpty() ? GameText.t("SHIP_DESIGN_COMPONENT_NONE") : n;
    }

    /**
     * A computer, armor, shield, ECM or maneuver row's columns: space, power,
     * cost and description (drawLeftComponentInfo / drawRightComponentInfo).
     * The armor row's cost is its plain cost, the others' their powered cost.
     */
    static List<String> row(ShipDesign des, ShipComponent c, String spaceLabelKey, boolean plainCost) {
        List<String> lines = new ArrayList<String>();
        lines.add(pair(spaceLabelKey, valueFmt(c.poweredSize(des))));
        lines.add(pair("SHIP_DESIGN_POWER_LABEL", valueFmt(c.power(des))));
        lines.add(pair("SHIP_DESIGN_COST_LABEL", valueFmt(plainCost ? c.cost(des) : c.poweredCost(des))));
        String desc = c.desc(des);
        if (desc != null && !desc.isEmpty()) {
            lines.add(pair("SHIP_DESIGN_DESCRIPTION_LABEL", desc));
        }
        return lines;
    }

    /**
     * A computer, armor, shield, ECM or maneuver row after its name, as one
     * line in the row's order: description, space, power, cost. An empty part
     * gives its description only (its columns are all zero).
     */
    static String rowLine(ShipDesign des, ShipComponent c, String spaceLabelKey, boolean plainCost) {
        List<String> out = new ArrayList<String>();
        String desc = c.desc(des);
        if (desc != null && !desc.isEmpty()) {
            out.add(desc);
        }
        if (!c.isNone()) {
            out.addAll(row(des, c, spaceLabelKey, plainCost).subList(0, 3));
        }
        return String.join(", ", out);
    }

    /** A weapon bank after its type, as one line: count, damage, range, space, power, cost, description. */
    static String weaponLine(ShipDesign des, int bank) {
        if (des.weapon(bank).isNone()) {
            return "";
        }
        List<String> out = new ArrayList<String>(weapon(des, bank).subList(0, 6));
        String desc = des.weapon(bank).desc(des);
        if (desc != null && !desc.isEmpty()) {
            out.add(desc);
        }
        return String.join(", ", out);
    }

    /** A special device after its type, as one line: space, power, cost, description. */
    static String specialLine(ShipDesign des, int slot) {
        ShipComponent c = des.special(slot);
        if (c.isNone()) {
            return "";
        }
        List<String> out = new ArrayList<String>(special(des, slot).subList(0, 3));
        String desc = c.desc(des);
        if (desc != null && !desc.isEmpty()) {
            out.add(desc);
        }
        return String.join(", ", out);
    }

    /** A weapon bank's columns (drawWeaponInfo). */
    static List<String> weapon(ShipDesign des, int bank) {
        ShipWeapon wpn = des.weapon(bank);
        int count = des.wpnCount(bank);
        List<String> lines = new ArrayList<String>();
        int lo = wpn.minDamage();
        int hi = wpn.maxDamage();
        lines.add(pair("SHIP_DESIGN_COUNT_LABEL", String.valueOf(count)));
        lines.add(pair("SHIP_DESIGN_DAMAGE_LABEL", lo == hi ? String.valueOf(lo) : lo + "-" + hi));
        lines.add(pair("SHIP_DESIGN_RANGE_LABEL", String.valueOf(wpn.range())));
        lines.add(pair("SHIP_DESIGN_WEAPON_SPACE", fmt(count * wpn.poweredSize(des), 1)));
        lines.add(pair("SHIP_DESIGN_POWER_LABEL", fmt(count * wpn.power(des), 1)));
        lines.add(pair("SHIP_DESIGN_COST_LABEL", fmt(count * wpn.poweredCost(des), 1)));
        String desc = wpn.desc(des);
        if (desc != null && !desc.isEmpty()) {
            lines.add(pair("SHIP_DESIGN_DESCRIPTION_LABEL", desc));
        }
        return lines;
    }

    /** A special device's columns (drawSpecialInfo). */
    static List<String> special(ShipDesign des, int slot) {
        ShipComponent c = des.special(slot);
        List<String> lines = new ArrayList<String>();
        lines.add(pair("SHIP_DESIGN_SPECIAL_SPACE", fmt(c.poweredSize(des), 1)));
        lines.add(pair("SHIP_DESIGN_POWER_LABEL", fmt(c.power(des), 1)));
        lines.add(pair("SHIP_DESIGN_COST_LABEL", fmt(c.poweredCost(des), 1)));
        String desc = c.desc(des);
        if (desc != null && !desc.isEmpty()) {
            lines.add(pair("SHIP_DESIGN_DESCRIPTION_LABEL", desc));
        }
        return lines;
    }
}
