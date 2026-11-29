package rotpa.module.combat;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import rotp.model.combat.CombatStack;
import rotp.model.combat.CombatStackColony;
import rotp.model.combat.CombatStackMissile;
import rotp.model.combat.FlightPath;
import rotp.model.combat.ShipCombatManager;
import rotp.model.empires.Empire;
import rotp.model.empires.ShipView;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipComponent;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.combat.ShipBattleUI;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * Reads the tactical battle (ShipBattleUI over its ShipCombatManager) from
 * the live model, every call: who is where, what a cell shows, which actions
 * the active stack has. The action rules mirror the ones ShipBattleUI applies
 * while painting its action buttons (paintStackActions and the buttons'
 * hoverLabel), so the mod can list them without a paint; {@link Actions}
 * checks the two agree in dev.
 *
 * <p>Fog: a stack the game does not draw ({@code visible} false: cloaked) is
 * never read out; a value the player's scan has not revealed
 * ({@link ShipView} *Known) reads as unknown, as the game's "???".</p>
 */
final class Battle {
    private Battle() {
    }

    static final int COLS = ShipCombatManager.maxX + 1;
    static final int ROWS = ShipCombatManager.maxY + 1;

    /** The battle screen, when the game shows it. */
    static ShipBattleUI ui() {
        RotPUI r = RotPUI.instance();
        BasePanel p = r == null ? null : r.selectedPanel();
        return p instanceof ShipBattleUI ? (ShipBattleUI) p : null;
    }

    static ShipCombatManager mgr(ShipBattleUI ui) {
        return ui == null ? null : Reflect.get(ui, "mgr");
    }

    static Empire player() {
        GameSession s = GameSession.instance();
        return s == null || s.galaxy() == null ? null : s.galaxy().player();
    }

    /** Whether the screen shows the battle (INTRO), not its results (RESULT). */
    static boolean resultMode(ShipBattleUI ui) {
        Object mode = Reflect.get(ui, "mode");
        return mode != null && "RESULT".equals(((Enum<?>) mode).name());
    }

    /** The results page is drawn (RESULT, and no animation still holding it back). */
    static boolean resultsShown(ShipBattleUI ui) {
        return Reflect.is(ui, "readyToShowResult");
    }

    /**
     * The manager's finished flag, read without combatIsFinished(): that
     * call ends the combat as a side effect when its conditions hold.
     */
    static boolean finished(ShipCombatManager mgr) {
        Boolean f = Reflect.get(mgr, "finished");
        return f != null && f;
    }

    /** The active stack waits for the player's orders: the state the game paints action buttons in. */
    static boolean playerTurn(ShipBattleUI ui, ShipCombatManager mgr) {
        if (ui == null || mgr == null || resultMode(ui) || finished(mgr) || mgr.performingStackTurn
                || mgr.autoComplete || mgr.autoResolve) {
            return false;
        }
        CombatStack cur = mgr.currentStack();
        return cur != null && !cur.usingAI() && !cur.inStasis && !cur.destroyed();
    }

    static Rectangle cellBounds(ShipBattleUI ui, int x, int y) {
        Rectangle[][] grid = ui.combatGrids;
        return grid == null || grid[x] == null ? null : grid[x][y];
    }

    // ---- what is on the grid ----

    /** Every stack the game draws: the active stacks and the missiles flying at them. */
    static List<CombatStack> drawn(ShipCombatManager mgr) {
        List<CombatStack> out = new ArrayList<CombatStack>();
        for (CombatStack st : new ArrayList<CombatStack>(mgr.activeStacks())) {
            if (st.visible) {
                out.add(st);
            }
            for (CombatStackMissile m : new ArrayList<CombatStackMissile>(st.incomingMissiles())) {
                if (m.visible) {
                    out.add(m);
                }
            }
        }
        return out;
    }

    /** The cell a stack is drawn in; a missile is drawn part way to the next one, and counts where its centre is. */
    static int col(CombatStack st) {
        return st.isMissile() ? clamp(Math.round(st.x()), COLS) : st.x;
    }

    static int row(CombatStack st) {
        return st.isMissile() ? clamp(Math.round(st.y()), ROWS) : st.y;
    }

    private static int clamp(int v, int n) {
        return Math.max(0, Math.min(n - 1, v));
    }

    /** The drawn stacks in a cell: the ship, planet or monster first, then missiles. */
    static List<CombatStack> at(ShipCombatManager mgr, int x, int y) {
        List<CombatStack> out = new ArrayList<CombatStack>();
        for (CombatStack st : drawn(mgr)) {
            if (col(st) == x && row(st) == y) {
                if (st.isMissile()) {
                    out.add(st);
                } else {
                    out.add(0, st);
                }
            }
        }
        return out;
    }

    /** The non-missile stack drawn in a cell, or null. */
    static CombatStack occupant(ShipCombatManager mgr, int x, int y) {
        for (CombatStack st : at(mgr, x, y)) {
            if (!st.isMissile()) {
                return st;
            }
        }
        return null;
    }

    static boolean asteroid(ShipCombatManager mgr, int x, int y) {
        return mgr.asteroidMap != null && mgr.asteroidMap[x][y];
    }

    // ---- words for a stack ----

    /** Whose it is: "your", or the empire's race name, or nothing for a monster (its name says it). */
    static String side(CombatStack st) {
        if (st.isMonster() || st.empire() == null) {
            return null;
        }
        return st.empire() == player() ? Loc.get("ui", "combat.side.yours") : st.empire().raceName();
    }

    /** What a stack is called on screen: its design, planet, monster or missile name, with its side. */
    static String name(CombatStack st) {
        String side = side(st);
        String what;
        if (st.isColony()) {
            what = Loc.get("ui", "combat.planet", "name", ((CombatStackColony) st).name());
        } else if (st.isMissile()) {
            what = ((CombatStackMissile) st).name();
        } else if (st.isMonster()) {
            what = st.name();
        } else {
            what = st.design() == null ? st.name() : st.design().name();
        }
        return side == null ? what : Loc.get("ui", "combat.sided", "side", side, "name", what);
    }

    /** How many: ships, missile bases, missiles. Null for a monster (one creature). */
    static String count(CombatStack st) {
        if (st.isMonster()) {
            return null;
        }
        if (st.isColony()) {
            return GameText.t("SHIP_COMBAT_BASES", String.valueOf(st.num));
        }
        if (st.isMissile()) {
            return Loc.plural("ui", "combat.missiles", st.num);
        }
        return Loc.plural("ui", "combat.ships", st.num);
    }

    /** The hit points the overlay shows: the stack's current and full hits ("Hit Points 9/12"). */
    static String hits(CombatStack st) {
        int cur = (int) Math.ceil(st.hits());
        int max = (int) Math.ceil(st.maxStackHits());
        String value = cur == max ? String.valueOf(max) : Loc.get("ui", "combat.of", "a", cur, "b", max);
        return Loc.get("ui", "combat.labelled", "label", GameText.t(st.isColony()
                ? "SHIP_COMBAT_COLONY_BASE_HITS" : "SHIP_COMBAT_SCAN_HIT_POINTS"), "value", value);
    }

    /** The shield the overlay shows, or its "???" while the player's scan has not revealed it. */
    static String shield(CombatStack st) {
        String label;
        String value;
        if (st.isColony()) {
            label = GameText.t("SHIP_COMBAT_COLONY_SHIELD");
            value = String.valueOf((int) st.shieldLevel());
        } else {
            label = GameText.t("SHIP_COMBAT_SCAN_SHIELD_CLASS");
            ShipView view = view(st);
            value = view != null && view.shieldKnown() ? String.valueOf((int) st.shieldLevel()) : unknown();
        }
        return Loc.get("ui", "combat.labelled", "label", label, "value", value);
    }

    static String unknown() {
        return Loc.get("ui", "combat.unknown");
    }

    /** The player's view of a stack's design (what the combat overlay reads), or null. */
    static ShipView view(CombatStack st) {
        Empire pl = player();
        return pl == null || st.design() == null ? null : pl.shipViewFor(st.design());
    }

    /** Whether the game draws each stack's figures in its square: Combat Stats on, or Shift held. */
    static boolean stats() {
        ShipBattleUI ui = ui();
        return ui != null && ui.showTacticalInfo();
    }

    /**
     * A stack's readout: what the game draws in its square. Always its name
     * and count (CombatStackShip/Colony/Missile.drawStack); with Combat Stats
     * on, also the figures drawn over it: hit points and, for a ship, the
     * shield, attack, beam and missile defence circles (blank, "unknown", until
     * scanned); for a planet its shield, population and factories. Then
     * stasis, and for the player's acting stack (owner ruling) its moves and
     * the weapons it has left.
     */
    static String describe(ShipCombatManager mgr, CombatStack st) {
        List<String> parts = new ArrayList<String>();
        boolean acting = st == mgr.currentStack() && !finished(mgr);
        if (acting) {
            parts.add(Loc.get("ui", "combat.active")); // first, so the acting stack is known at once
        }
        parts.add(name(st));
        if (st.isMissile()) {
            parts.add(count(st));
            if (st.target != null) {
                parts.add(Loc.get("ui", "combat.missile_target", "target", name(st.target)));
            }
            return String.join(", ", parts);
        }
        boolean stats = stats();
        if (st.isColony()) {
            CombatStackColony c = (CombatStackColony) st;
            if (st.num > 0) {
                parts.add(count(st));
            }
            if (stats) {
                if (st.num > 0) {
                    parts.add(hits(st));
                }
                parts.add(shield(st));
                parts.add(labelled("SHIP_COMBAT_COLONY_POPULATION",
                        String.valueOf(c.colony == null ? 0 : (int) Math.ceil(c.colony.population()))));
                parts.add(labelled("SHIP_COMBAT_COLONY_FACTORIES",
                        String.valueOf(c.colony == null ? 0 : (int) Math.ceil(c.colony.industry().factories()))));
            }
        } else if (st.isMonster()) {
            if (stats) {
                if (st.num > 1) {
                    parts.add(Loc.plural("ui", "combat.ships", st.num));
                }
                parts.add(hits(st));
            }
        } else {
            parts.add(count(st));
            ShipView view = view(st);
            if (stats && view != null) {
                parts.add(hits(st));
                parts.add(shield(st));
                parts.add(labelled("SHIP_COMBAT_SCAN_ATTACK_LEVEL", known(view.attackLevelKnown(), up(st.attackLevel()))));
                parts.add(labelled("SHIP_COMBAT_SCAN_BEAM_DEF", known(view.beamDefenseKnown(), up(st.beamDefense()))));
                parts.add(labelled("SHIP_COMBAT_SCAN_MISSILE_DEF",
                        known(view.missileDefenseKnown(), up(st.missileDefense()))));
            } else if (stats) {
                parts.add(hits(st));
            }
        }
        if (st.inStasis) {
            parts.add(GameText.t("SHIP_COMBAT_STASIS"));
        }
        if (acting) {
            if (!st.isMissile() && st.empire() == rotp.model.game.GameSession.instance().galaxy().player()) {
                // The player's acting stack: what it has left this turn.
                parts.add(Loc.plural("ui", "combat.moves", (int) st.move));
                List<String> ready = weaponsReady(st);
                parts.add(ready.isEmpty() ? Loc.get("ui", "combat.no_weapons_ready")
                        : Loc.get("ui", "combat.weapons_ready", "weapons", String.join(", ", ready)));
            }
        }
        return String.join(", ", parts);
    }

    // The grid's circles round up (CombatStackShip.drawStack: Math.ceil).
    private static float up(float v) {
        return (float) Math.ceil(v);
    }

    /**
     * The box the game draws beside the hovered stack on the player's turn
     * (ShipBattleUI.drawShipButtonOverlay / drawColonyButtonOverlay), line by
     * line: its title, the action prompt and buttons ("1 - Turn done"; a
     * greyed one says why, as its hover does), then the scan: each label with
     * its value in the game's order, weapons, devices. Empty when the game
     * draws no box there.
     */
    static List<String> overlay(ShipBattleUI ui, ShipCombatManager mgr, int x, int y) {
        List<String> out = new ArrayList<String>();
        if (!playerTurn(ui, mgr)) {
            return out;
        }
        CombatStack target = occupant(mgr, x, y);
        CombatStack cur = mgr.currentStack();
        if (target == null) {
            return out;
        }
        List<String> buttons = buttons(cur, target);
        if (target.isColony()) {
            CombatStackColony c = (CombatStackColony) target;
            boolean friendly = target.empire().isPlayer();
            out.add(GameText.t(target.empire() == cur.empire() ? "SHIP_COMBAT_ALLY_COLONY" : "SHIP_COMBAT_ENEMY_COLONY"));
            if (!buttons.isEmpty()) {
                out.add(GameText.t(friendly ? "SHIP_COMBAT_SELECT_ACTION" : "SHIP_COMBAT_SELECT_WEAPON"));
                out.addAll(buttons);
            }
            out.add(GameText.t(friendly ? "SHIP_COMBAT_COLONY_LABEL" : "SHIP_COMBAT_COLONY_SCAN_LABEL"));
            out.add(labelled("SHIP_COMBAT_COLONY_SHIELD", ui.shortFmt((int) target.shieldLevel())));
            out.add(labelled("SHIP_COMBAT_COLONY_BASES", String.valueOf(target.num)));
            out.add(labelled("SHIP_COMBAT_COLONY_POPULATION",
                    String.valueOf(c.colony == null ? 0 : (int) Math.ceil(c.colony.population()))));
            out.add(labelled("SHIP_COMBAT_COLONY_BASE_HITS", String.valueOf((int) target.maxStackHits())));
            out.add(labelled("SHIP_COMBAT_COLONY_FACTORIES",
                    String.valueOf(c.colony == null ? 0 : (int) Math.ceil(c.colony.industry().factories()))));
            out.add(labelled("SHIP_COMBAT_COLONY_BASE_ATTACK", String.valueOf((int) target.attackLevel())));
            // One label, its values listed beside it, as drawn.
            List<String> weapons = new ArrayList<String>();
            for (int i = 0; i < target.numWeapons(); i++) {
                weapons.add(target.wpnName(i));
            }
            if (!weapons.isEmpty()) {
                out.add(labelled("SHIP_COMBAT_SCAN_WEAPONS", String.join(", ", weapons)));
            }
            List<String> devices = new ArrayList<String>();
            devices.add(target.empire().shipLab().specialBattleScanner().name());
            if (target.empire().tech().subspaceInterdiction()) {
                devices.add(target.empire().tech().topSubspaceInterdictorTech().name());
            }
            out.add(labelled("SHIP_COMBAT_SCAN_DEVICES", String.join(", ", devices)));
            return out;
        }
        boolean friendly = cur.empire() == target.empire();
        out.add(GameText.t(target == cur ? "SHIP_COMBAT_CURRENT_TARGET"
                : friendly ? "SHIP_COMBAT_ALLY_TARGET" : "SHIP_COMBAT_ENEMY_TARGET"));
        if (!buttons.isEmpty()) {
            out.add(GameText.t(friendly ? "SHIP_COMBAT_SELECT_ACTION"
                    : buttons.size() == 1 ? "SHIP_COMBAT_FIRE_WEAPON" : "SHIP_COMBAT_SELECT_WEAPON"));
            out.addAll(buttons);
        }
        ShipView view = target.design() == null ? null : player().shipViewFor(target.design());
        if (view == null) {
            return out;
        }
        out.add(GameText.t(friendly ? "SHIP_COMBAT_INFO_LABEL" : "SHIP_COMBAT_SCAN_LABEL"));
        out.add(hits(target));
        out.add(shield(target));
        out.add(labelled("SHIP_COMBAT_SCAN_MISSILE_DEF", known(view.missileDefenseKnown(), target.missileDefense())));
        out.add(labelled("SHIP_COMBAT_SCAN_ATTACK_LEVEL", known(view.attackLevelKnown(), target.attackLevel())));
        out.add(labelled("SHIP_COMBAT_SCAN_BEAM_DEF", known(view.beamDefenseKnown(), target.beamDefense())));
        out.add(labelled("SHIP_COMBAT_SCAN_SPEED", known(view.combatSpeedKnown(), target.maxMove())));
        out.add(labelled("SHIP_COMBAT_SCAN_INITIATIVE", known(view.attackLevelKnown(), target.initiative())));
        out.add(labelled("SHIP_COMBAT_SCAN_MANEUVRABILITY", known(view.maneuverKnown(), target.maneuverability())));
        // One label, its values listed beside it, as drawn.
        List<String> weapons = new ArrayList<String>();
        for (int i = 0; i < rotp.model.ships.ShipDesign.maxWeapons(); i++) {
            if (view.wpnCount(i) > 0 && view.weapon(i) != null) {
                weapons.add(GameText.t("SHIP_COMBAT_SCAN_WEAPON_CNT", String.valueOf(view.wpnCount(i)),
                        view.weapon(i).name()));
            }
        }
        if (!weapons.isEmpty()) {
            out.add(labelled("SHIP_COMBAT_SCAN_WEAPONS", String.join(", ", weapons)));
        }
        List<String> devices = new ArrayList<String>();
        for (rotp.model.ships.ShipSpecial sp : view.specials()) {
            devices.add(sp.name());
        }
        if (!devices.isEmpty()) {
            out.add(labelled("SHIP_COMBAT_SCAN_DEVICES", String.join(", ", devices)));
        }
        return out;
    }

    // The action buttons the box draws for the target (ShipBattleUI.paintStackActions), in its
    // order and numbering: "1 - Turn done"; a greyed button adds what its hover says.
    private static List<String> buttons(CombatStack cur, CombatStack target) {
        List<String> labels = new ArrayList<String>();
        List<String> blocks = new ArrayList<String>();
        if (target == cur) {
            labels.add(GameText.t("SHIP_COMBAT_ACTION_TURN_DONE"));
            blocks.add(null);
            if (target.canRetreat()) {
                labels.add(GameText.t("SHIP_COMBAT_ACTION_RETREAT"));
                blocks.add(null);
            }
        } else if (!target.inStasis && (target.isMonster() || target.empire() != cur.empire())) {
            if (cur.numWeapons() > 0 && !cur.isColony()) {
                labels.add(GameText.t(cur.canFireWeaponAtTarget(target) ? "SHIP_COMBAT_ACTION_FIRE_ALL"
                        : "SHIP_COMBAT_ACTION_TURN_DONE"));
                blocks.add(null);
            }
            for (int i = 0; i < cur.numWeapons(); i++) {
                labels.add(cur.weapon(i).isSpecial() ? cur.wpnName(i) : weaponLabel(cur, i));
                blocks.add(weaponBlock(cur, i, target));
            }
        }
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < labels.size(); i++) {
            String line = GameText.t("SHIP_COMBAT_ACTION_FMT", String.valueOf(i + 1), labels.get(i));
            if (blocks.get(i) != null) {
                line = Loc.get("ui", "combat.button_blocked", "button", line, "reason", blocks.get(i));
            }
            out.add(line);
        }
        return out;
    }

    private static String known(boolean known, float value) {
        return known ? String.valueOf((int) value) : unknown();
    }

    static String labelled(String gameKey, String value) {
        return Loc.get("ui", "combat.labelled", "label", GameText.t(gameKey), "value", value);
    }

    /**
     * A square as coordinates "(x, y)": x from 0 at the left, y from 0 at the
     * bottom (the game counts rows from the top).
     */
    static String position(int x, int y) {
        return Loc.get("ui", "combat.position", "x", x, "y", ShipCombatManager.maxY - y);
    }

    // ---- the active stack's actions (ShipBattleUI.paintStackActions) ----

    /** The path the game would fly the stack along to a cell (ShipBattleUI.getPlayerPath), or null. */
    static FlightPath path(ShipCombatManager mgr, CombatStack st, int x, int y) {
        return mgr.isRepulsorRotP() ? st.pathTo(x, y) : FlightPath.pathTo(st, x, y);
    }

    static boolean canMove(ShipCombatManager mgr, CombatStack st, int x, int y) {
        return mgr.stackAt(x, y) == null && mgr.canTacticallyMoveTo(st, x, y) && path(mgr, st, x, y) != null;
    }

    static boolean canTeleport(ShipCombatManager mgr, CombatStack st, int x, int y) {
        return mgr.stackAt(x, y) == null && mgr.canTeleportTo(st, x, y);
    }

    /** A stack the active one may target: not its own side, not in stasis (paintStackActions). */
    static boolean hostileTarget(CombatStack cur, CombatStack target) {
        return target != null && target != cur && !target.inStasis
                && (target.isMonster() || target.empire() != cur.empire());
    }

    /** The game's Fire All button for that target ("Fire All Weapons" when any weapon can fire). */
    static boolean canFireAll(CombatStack cur, CombatStack target) {
        return hostileTarget(cur, target) && cur.numWeapons() > 0 && !cur.isColony()
                && cur.canFireWeaponAtTarget(target);
    }

    /**
     * Why weapon or device i cannot be used on the target, in the game's own
     * words (the button's hoverLabel), or null when it can.
     */
    static String weaponBlock(CombatStack cur, int i, CombatStack target) {
        boolean special = cur.weapon(i).isSpecial();
        if (!cur.shipComponentValidTarget(i, target)) {
            return GameText.t(special ? "SHIP_COMBAT_ACTION_BAD_TARGET" : "SHIP_COMBAT_ACTION_RANGE");
        }
        if (cur.shipComponentIsOutOfMissiles(i)) {
            return GameText.t("SHIP_COMBAT_ACTION_NO_MISSILES");
        }
        if (cur.shipComponentIsOutOfBombs(i)) {
            return GameText.t("SHIP_COMBAT_ACTION_NO_BOMBS");
        }
        if (cur.shipComponentIsUsed(i)) {
            return GameText.t("SHIP_COMBAT_ACTION_FIRED");
        }
        if (!cur.shipComponentInRange(i, target)) {
            return GameText.t("SHIP_COMBAT_ACTION_RANGE");
        }
        return null;
    }

    static boolean canUseWeapon(CombatStack cur, int i, CombatStack target) {
        return hostileTarget(cur, target) && weaponBlock(cur, i, target) == null;
    }

    /** A weapon's button label: "Laser x2", with its shots when it has more than one. */
    static String weaponLabel(CombatStack cur, int i) {
        if (cur.weapon(i).isSpecial()) {
            return cur.wpnName(i);
        }
        int shots = cur.shotsRemaining(i);
        if (shots < 2) {
            return GameText.t("SHIP_COMBAT_ACTION_WPN_COUNT", cur.wpnName(i), String.valueOf(cur.wpnCount(i)));
        }
        return GameText.t("SHIP_COMBAT_ACTION_WPN_COUNT_SHOTS", cur.wpnName(i), String.valueOf(cur.wpnCount(i)),
                String.valueOf(shots));
    }

    /** Weapons (not devices) the stack can still fire this turn, by name. */
    static List<String> weaponsReady(CombatStack cur) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < cur.numWeapons(); i++) {
            ShipComponent c = cur.weapon(i);
            if (!cur.shipComponentIsUsed(i) && !cur.shipComponentIsOutOfMissiles(i)
                    && !cur.shipComponentIsOutOfBombs(i)) {
                out.add(c.isSpecial() ? cur.wpnName(i) : weaponLabel(cur, i));
            }
        }
        return out;
    }
}
